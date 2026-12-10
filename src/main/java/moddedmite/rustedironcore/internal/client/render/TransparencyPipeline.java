package moddedmite.rustedironcore.internal.client.render;

import moddedmite.rustedironcore.RustedIronCore;
import moddedmite.rustedironcore.api.model.FabulousTransparency;
import moddedmite.rustedironcore.api.model.TransparencyTarget;

import net.minecraft.Minecraft;
import net.minecraft.ResourceLocation;
import net.minecraft.ResourceManager;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.function.Function;

/**
 * Minecraft 1.21.1 transparency post chain: independent targets, depth sorting, premultiplied
 * composition and blit.
 */
public final class TransparencyPipeline {

    private static final EnumMap<TransparencyTarget, TextureTarget> TARGETS =
            new EnumMap<>(TransparencyTarget.class);
    private static final EnumSet<TransparencyTarget> COPIED_DEPTH =
            EnumSet.noneOf(TransparencyTarget.class);
    private static TextureTarget main, output;
    private static int program, blitProgram, vertexArray, vertexBuffer;
    private static int destination, originalRead;
    private static boolean active;
    private static TransparencyTarget stage;
    private static final boolean[] OUTPUT_MASK = new boolean[4];
    private static final ByteBuffer COLOR_MASK = BufferUtils.createByteBuffer(16);
    private static final TransparencyTarget[] TARGET_TYPES = TransparencyTarget.values();
    private static final int[] PREVIOUS_TEXTURES = new int[2 + TARGET_TYPES.length * 2];
    private static final int[] SAMPLER_LOCATIONS = new int[PREVIOUS_TEXTURES.length];

    public static boolean isActive() {
        return active;
    }

    public static void beginFrame() {
        if (!FabulousTransparency.isEnabled()) {
            if (main != null) close();
            return;
        }
        Minecraft client = Minecraft.getMinecraft();
        beginFrame(client.displayWidth, client.displayHeight, TransparencyPipeline::readShader);
    }

    static void beginFrame(int width, int height, Function<String, String> shaders) {
        if (!GLContext.getCapabilities().OpenGL32)
            throw new IllegalStateException("Fabulous transparency requires OpenGL 3.2 / GLSL 150");
        if (active) composite();
        destination = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        originalRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        COLOR_MASK.clear();
        GL11.glGetBoolean(GL11.GL_COLOR_WRITEMASK, COLOR_MASK);
        for (int i = 0; i < 4; i++) OUTPUT_MASK[i] = COLOR_MASK.get(i) != 0;
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        int oldActive = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        int oldTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try {
            if (main == null || main.width != width || main.height != height) {
                closeTargets();
                main = new TextureTarget(width, height);
                output = new TextureTarget(width, height);
                for (TransparencyTarget target : TARGET_TYPES)
                    TARGETS.put(target, new TextureTarget(width, height));
            }
            if (program == 0) createProgram(shaders);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL11.glColorMask(true, true, true, true);
            GL11.glDepthMask(true);
            for (TextureTarget target : TARGETS.values()) target.clear();
            COPIED_DEPTH.clear();
            active = true;
        } finally {
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, oldTexture);
            GL13.glActiveTexture(oldActive);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, originalRead);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, destination);
            GL11.glPopAttrib();
            GL30.glBindFramebuffer(
                    GL30.GL_FRAMEBUFFER, main == null ? destination : main.framebuffer);
        }
    }

    public static void renderTo(TransparencyTarget target, Runnable draw) {
        if (!active) {
            draw.run();
            return;
        }
        TextureTarget buffer = TARGETS.get(target);
        int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int write = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        TransparencyTarget previous = stage;
        GL11.glPushAttrib(GL11.GL_COLOR_BUFFER_BIT);
        try {
            // Clouds/weather have independent depth in LevelRenderer; other targets start with
            // opaque depth.
            if (target != TransparencyTarget.CLOUDS
                    && target != TransparencyTarget.WEATHER
                    && COPIED_DEPTH.add(target)) buffer.copyDepthFrom(main);
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, buffer.framebuffer);
            GL11.glColorMask(true, true, true, true);
            stage = target;
            GL14.glBlendFuncSeparate(
                    GL11.GL_SRC_ALPHA,
                    GL11.GL_ONE_MINUS_SRC_ALPHA,
                    GL11.GL_ONE,
                    GL11.GL_ONE_MINUS_SRC_ALPHA);
            draw.run();
        } finally {
            stage = previous;
            GL11.glPopAttrib();
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, write);
        }
    }

    /**
     * Native RenderType.TRANSLUCENT_TRANSPARENCY keeps accumulated alpha separate from RGB.
     */
    public static void blendFunc(int source, int destinationFactor) {
        if (active
                && stage != null
                && source == GL11.GL_SRC_ALPHA
                && destinationFactor == GL11.GL_ONE_MINUS_SRC_ALPHA)
            GL14.glBlendFuncSeparate(
                    source, destinationFactor, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        else GL11.glBlendFunc(source, destinationFactor);
    }

    public static void composite() {
        if (!active) return;
        active = false;
        int oldProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int oldVertexArray = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int oldBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        int oldActive = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        int oldRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int oldDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int[] textures = PREVIOUS_TEXTURES;
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        try {
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, output.framebuffer);
            GL11.glViewport(0, 0, main.width, main.height);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glColorMask(true, true, true, true);
            GL20.glUseProgram(program);
            bindSampler(0, main.color, textures);
            bindSampler(1, main.depth, textures);
            for (TransparencyTarget target : TARGET_TYPES) {
                TextureTarget buffer = TARGETS.get(target);
                int unit = 2 + target.ordinal() * 2;
                bindSampler(unit, buffer.color, textures);
                bindSampler(unit + 1, buffer.depth, textures);
            }
            GL30.glBindVertexArray(vertexArray);
            GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 6);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, destination);
            GL20.glUseProgram(blitProgram);
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, output.color);
            GL11.glColorMask(OUTPUT_MASK[0], OUTPUT_MASK[1], OUTPUT_MASK[2], OUTPUT_MASK[3]);
            GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 6);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.framebuffer);
            GL30.glBlitFramebuffer(
                    0,
                    0,
                    main.width,
                    main.height,
                    0,
                    0,
                    main.width,
                    main.height,
                    GL11.GL_DEPTH_BUFFER_BIT,
                    GL11.GL_NEAREST);
        } finally {
            for (int unit = 0; unit < textures.length; unit++) {
                GL13.glActiveTexture(GL13.GL_TEXTURE0 + unit);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, textures[unit]);
            }
            GL13.glActiveTexture(oldActive);
            GL20.glUseProgram(oldProgram);
            GL30.glBindVertexArray(oldVertexArray);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, oldBuffer);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, oldRead);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, oldDraw);
            GL11.glPopAttrib();
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, originalRead);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, destination);
        }
    }

    private static void bindSampler(int unit, int texture, int[] previous) {
        GL13.glActiveTexture(GL13.GL_TEXTURE0 + unit);
        previous[unit] = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL20.glUniform1i(SAMPLER_LOCATIONS[unit], unit);
    }

    private static void createProgram(Function<String, String> shaders) {
        int oldProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int oldVertexArray = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int oldBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        int vertex = compile(GL20.GL_VERTEX_SHADER, "screenquad.vsh", shaders), fragment = 0;
        try {
            fragment = compile(GL20.GL_FRAGMENT_SHADER, "transparency.fsh", shaders);
            program = GL20.glCreateProgram();
            GL20.glAttachShader(program, vertex);
            GL20.glAttachShader(program, fragment);
            GL20.glBindAttribLocation(program, 0, "Position");
            GL20.glLinkProgram(program);
            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_FALSE)
                throw new IllegalStateException(GL20.glGetProgramInfoLog(program, 32768));
            GL20.glUseProgram(program);
            SAMPLER_LOCATIONS[0] = GL20.glGetUniformLocation(program, "DiffuseSampler");
            SAMPLER_LOCATIONS[1] = GL20.glGetUniformLocation(program, "DiffuseDepthSampler");
            for (TransparencyTarget target : TARGET_TYPES) {
                int unit = 2 + target.ordinal() * 2;
                SAMPLER_LOCATIONS[unit] =
                        GL20.glGetUniformLocation(program, target.sampler() + "Sampler");
                SAMPLER_LOCATIONS[unit + 1] =
                        GL20.glGetUniformLocation(program, target.sampler() + "DepthSampler");
            }
            FloatBuffer projection = BufferUtils.createFloatBuffer(16);
            projection.put(new float[]{2, 0, 0, 0, 0, 2, 0, 0, 0, 0, 1, 0, -1, -1, 0, 1}).flip();
            GL20.glUniformMatrix4(GL20.glGetUniformLocation(program, "ProjMat"), false, projection);
            GL20.glUniform2f(GL20.glGetUniformLocation(program, "OutSize"), 1, 1);
            int blit = compile(GL20.GL_FRAGMENT_SHADER, "blit.fsh", shaders);
            try {
                blitProgram = GL20.glCreateProgram();
                GL20.glAttachShader(blitProgram, vertex);
                GL20.glAttachShader(blitProgram, blit);
                GL20.glBindAttribLocation(blitProgram, 0, "Position");
                GL20.glLinkProgram(blitProgram);
                if (GL20.glGetProgrami(blitProgram, GL20.GL_LINK_STATUS) == GL11.GL_FALSE)
                    throw new IllegalStateException(GL20.glGetProgramInfoLog(blitProgram, 32768));
                GL20.glUseProgram(blitProgram);
                projection.rewind();
                GL20.glUniformMatrix4(
                        GL20.glGetUniformLocation(blitProgram, "ProjMat"), false, projection);
                GL20.glUniform2f(GL20.glGetUniformLocation(blitProgram, "OutSize"), 1, 1);
                GL20.glUniform1i(GL20.glGetUniformLocation(blitProgram, "DiffuseSampler"), 0);
                GL20.glUniform4f(
                        GL20.glGetUniformLocation(blitProgram, "ColorModulate"), 1, 1, 1, 1);
            } finally {
                GL20.glDeleteShader(blit);
            }
            vertexArray = GL30.glGenVertexArrays();
            vertexBuffer = GL15.glGenBuffers();
            GL30.glBindVertexArray(vertexArray);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vertexBuffer);
            FloatBuffer vertices = BufferUtils.createFloatBuffer(12);
            vertices.put(new float[]{0, 0, 1, 0, 1, 1, 0, 0, 1, 1, 0, 1}).flip();
            GL15.glBufferData(GL15.GL_ARRAY_BUFFER, vertices, GL15.GL_STATIC_DRAW);
            GL20.glEnableVertexAttribArray(0);
            GL20.glVertexAttribPointer(0, 2, GL11.GL_FLOAT, false, 8, 0L);
        } catch (RuntimeException exception) {
            closeProgram();
            throw exception;
        } finally {
            GL20.glDeleteShader(vertex);
            if (fragment != 0) GL20.glDeleteShader(fragment);
            GL20.glUseProgram(oldProgram);
            GL30.glBindVertexArray(oldVertexArray);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, oldBuffer);
        }
    }

    static String readShader(String file) {
        try (var stream =
                     Minecraft.getMinecraft()
                             .getResourceManager()
                             .getResource(
                                     new ResourceLocation(RustedIronCore.RESOURCE_NAMESPACE, "shaders/program/" + file))
                             .getInputStream()) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot load transparency shader " + file, exception);
        }
    }

    private static int compile(int type, String file, Function<String, String> shaders) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, shaders.apply(file));
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            String log = GL20.glGetShaderInfoLog(shader, 32768);
            GL20.glDeleteShader(shader);
            throw new IllegalStateException(file + ": " + log);
        }
        return shader;
    }

    public static void reload(ResourceManager resources) {
        close();
    }

    public static void close() {
        if (active) composite();
        closeTargets();
        closeProgram();
    }

    private static void closeTargets() {
        if (main != null) main.close();
        if (output != null) output.close();
        for (TextureTarget target : TARGETS.values()) target.close();
        TARGETS.clear();
        main = output = null;
    }

    private static void closeProgram() {
        if (program != 0) GL20.glDeleteProgram(program);
        if (blitProgram != 0) GL20.glDeleteProgram(blitProgram);
        if (vertexBuffer != 0) GL15.glDeleteBuffers(vertexBuffer);
        if (vertexArray != 0) GL30.glDeleteVertexArrays(vertexArray);
        program = blitProgram = vertexBuffer = vertexArray = 0;
    }
}

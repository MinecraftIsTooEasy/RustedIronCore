package moddedmite.rustedironcore.internal.client.render;

import moddedmite.rustedironcore.api.model.equipment.EquipmentGlint;
import net.minecraft.Minecraft;
import net.minecraft.ResourceLocation;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GLContext;

import java.nio.FloatBuffer;
import java.util.function.Function;

/**
 * RenderStateShard GLINT_TRANSPARENCY/GLINT_TEXTURING and the native glint shader.
 */
public final class GlintPipeline {

    private static int program;
    private static boolean rendering;

    public static boolean isRendering() {
        return rendering;
    }

    public static void render(boolean entity, Runnable geometry) {
        render(entity, entity ? EquipmentGlint.ARMOR : EquipmentGlint.ITEM, geometry);
    }

    public static void render(boolean entity, EquipmentGlint glint, Runnable geometry) {
        if (glint.strength() == 0 || (glint.color() >>> 24) == 0) return;
        Minecraft client = Minecraft.getMinecraft();
        int active = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL13.glActiveTexture(GL13.GL_TEXTURE2);
        int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try {
            client.getTextureManager()
                    .bindTexture(
                            new ResourceLocation(
                                    glint.texture().getNamespace(), glint.texture().getPath()));
            int texture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            GL13.glActiveTexture(active);
            render(
                    texture,
                    entity ? 0.16F : 8,
                    0.5,
                    glint.strength(),
                    glint.color(),
                    Minecraft.getSystemTime(),
                    TransparencyPipeline::readShader,
                    geometry);
        } finally {
            GL13.glActiveTexture(GL13.GL_TEXTURE2);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, previous);
            GL13.glActiveTexture(active);
        }
    }

    static void render(
            int texture,
            float scale,
            double speed,
            float strength,
            long millis,
            Function<String, String> shaders,
            Runnable geometry) {
        render(texture, scale, speed, strength, 0xFFFFFFFF, millis, shaders, geometry);
    }

    static void render(
            int texture,
            float scale,
            double speed,
            float strength,
            int color,
            long millis,
            Function<String, String> shaders,
            Runnable geometry) {
        if (rendering || OutlinePipeline.isCapturing()) return;
        if (!GLContext.getCapabilities().OpenGL32)
            throw new IllegalStateException("Modern glint rendering requires OpenGL 3.2");
        try (RenderTargetState ignored = new RenderTargetState()) {
            if (program == 0) createProgram(shaders);
            GL20.glUseProgram(program);
            GL13.glActiveTexture(GL13.GL_TEXTURE2);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
            GL20.glUniform1i(GL20.glGetUniformLocation(program, "Sampler0"), 2);
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            float alpha = (color >>> 24) / 255.0F;
            GL20.glUniform4f(GL20.glGetUniformLocation(program, "ColorModulator"),
                    (color >> 16 & 255) / 255.0F, (color >> 8 & 255) / 255.0F, (color & 255) / 255.0F, alpha);
            GL20.glUniform1f(GL20.glGetUniformLocation(program, "GlintAlpha"), strength * alpha);
            boolean fog = GL11.glIsEnabled(GL11.GL_FOG);
            GL20.glUniform1f(
                    GL20.glGetUniformLocation(program, "FogStart"),
                    fog ? GL11.glGetFloat(GL11.GL_FOG_START) : 1E7F);
            GL20.glUniform1f(
                    GL20.glGetUniformLocation(program, "FogEnd"),
                    fog ? GL11.glGetFloat(GL11.GL_FOG_END) : 1E7F + 1);
            long time = (long) (millis * speed * 8);
            float x = time % 110000 / 110000F, y = time % 30000 / 30000F;
            float cos = (float) Math.cos(Math.PI / 18) * scale,
                    sin = (float) Math.sin(Math.PI / 18) * scale;
            FloatBuffer matrix = BufferUtils.createFloatBuffer(16);
            matrix.put(new float[]{cos, sin, 0, 0, -sin, cos, 0, 0, 0, 0, scale, 0, -x, y, 0, 1})
                    .flip();
            GL20.glUniformMatrix4(GL20.glGetUniformLocation(program, "TextureMat"), false, matrix);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthFunc(GL11.GL_EQUAL);
            GL11.glDepthMask(false);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_BLEND);
            GL14.glBlendFuncSeparate(GL11.GL_SRC_COLOR, GL11.GL_ONE, GL11.GL_ZERO, GL11.GL_ONE);
            rendering = true;
            try {
                geometry.run();
            } finally {
                rendering = false;
            }
        }
    }

    private static void createProgram(Function<String, String> shaders) {
        int vertex = PostPass.compile(GL20.GL_VERTEX_SHADER, shaders.apply("glint.vsh")),
                fragment = 0;
        try {
            fragment = PostPass.compile(GL20.GL_FRAGMENT_SHADER, shaders.apply("glint.fsh"));
            program = GL20.glCreateProgram();
            GL20.glAttachShader(program, vertex);
            GL20.glAttachShader(program, fragment);
            GL20.glLinkProgram(program);
            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == 0) {
                String log = GL20.glGetProgramInfoLog(program, 32768);
                close();
                throw new IllegalStateException(log);
            }
        } finally {
            GL20.glDeleteShader(vertex);
            if (fragment != 0) GL20.glDeleteShader(fragment);
        }
    }

    public static void close() {
        if (program != 0) GL20.glDeleteProgram(program);
        program = 0;
    }
}

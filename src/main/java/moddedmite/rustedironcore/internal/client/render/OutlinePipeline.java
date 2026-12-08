package moddedmite.rustedironcore.internal.client.render;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;

import java.nio.IntBuffer;
import java.util.function.Function;

/**
 * Native outline silhouette -> entity_sobel -> horizontal/vertical box blur -> blit.
 */
public final class OutlinePipeline {

    private static TextureTarget silhouette, swap, result;
    private static PostPass sobel, blur, blit;
    private static int captureProgram;
    private static boolean dirty, worldFrame, capturing;
    private static Function<String, String> shaders = TransparencyPipeline::readShader;

    public static void beginFrame() {
        worldFrame = true;
        dirty = false;
    }

    public static void finishFrame() {
        composite();
        worldFrame = false;
    }

    public static void finishModel() {
        if (!worldFrame) composite();
    }

    public static boolean isCapturing() {
        return capturing;
    }

    public static void textured(boolean value) {
        if (capturing)
            GL20.glUniform1i(
                    GL20.glGetUniformLocation(captureProgram, "UseTexture"), value ? 1 : 0);
    }

    static void setShaderSource(Function<String, String> source) {
        shaders = source;
    }

    public static void capture(int rgb, Runnable geometry) {
        if (capturing) return;
        if (!GLContext.getCapabilities().OpenGL32)
            throw new IllegalStateException("Glowing model outlines require OpenGL 3.2");
        IntBuffer viewport = BufferUtils.createIntBuffer(16);
        GL11.glGetInteger(GL11.GL_VIEWPORT, viewport);
        int width = viewport.get(2), height = viewport.get(3);
        try (RenderTargetState ignored = new RenderTargetState()) {
            if (silhouette == null || silhouette.width != width || silhouette.height != height) {
                close();
                silhouette = new TextureTarget(width, height);
                swap = new TextureTarget(width, height);
                result = new TextureTarget(width, height);
                sobel = new PostPass("sobel.vsh", "entity_sobel.fsh", shaders);
                blur = new PostPass("blur.vsh", "entity_outline_box_blur.fsh", shaders);
                blit = new PostPass("screenquad.vsh", "blit.fsh", shaders);
                createCaptureProgram();
            }
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL11.glColorMask(true, true, true, true);
            if (!dirty) {
                GL11.glDepthMask(true);
                silhouette.clear();
            }
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, silhouette.framebuffer);
            GL11.glViewport(0, 0, width, height);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glDisable(GL11.GL_BLEND);
            GL20.glUseProgram(captureProgram);
            GL20.glUniform1i(GL20.glGetUniformLocation(captureProgram, "Sampler0"), 0);
            GL20.glUniform4f(
                    GL20.glGetUniformLocation(captureProgram, "ColorModulator"),
                    (rgb >> 16 & 255) / 255F,
                    (rgb >> 8 & 255) / 255F,
                    (rgb & 255) / 255F,
                    1);
            capturing = true;
            textured(true);
            try {
                geometry.run();
            } finally {
                capturing = false;
            }
            dirty = true;
        }
    }

    private static void createCaptureProgram() {
        int vertex = PostPass.compile(GL20.GL_VERTEX_SHADER, shaders.apply("outline_capture.vsh"));
        int fragment = 0;
        try {
            fragment =
                    PostPass.compile(GL20.GL_FRAGMENT_SHADER, shaders.apply("outline_capture.fsh"));
            captureProgram = GL20.glCreateProgram();
            GL20.glAttachShader(captureProgram, vertex);
            GL20.glAttachShader(captureProgram, fragment);
            GL20.glLinkProgram(captureProgram);
            if (GL20.glGetProgrami(captureProgram, GL20.GL_LINK_STATUS) == 0)
                throw new IllegalStateException(GL20.glGetProgramInfoLog(captureProgram, 32768));
        } finally {
            GL20.glDeleteShader(vertex);
            if (fragment != 0) GL20.glDeleteShader(fragment);
        }
    }

    public static void composite() {
        if (!dirty) return;
        try (RenderTargetState previous = new RenderTargetState()) {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glColorMask(true, true, true, true);
            swap.clear();
            result.clear();
            GL11.glDepthMask(false);
            // entity_outline.json's first pass uses source-alpha blending into its cleared target.
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            sobel.render(
                    silhouette.color, swap.framebuffer, silhouette.width, silhouette.height, 0, 0);
            GL11.glDisable(GL11.GL_BLEND);
            filter(swap.color, GL11.GL_LINEAR);
            blur.render(swap.color, result.framebuffer, silhouette.width, silhouette.height, 1, 0);
            filter(swap.color, GL11.GL_NEAREST);
            filter(result.color, GL11.GL_LINEAR);
            blur.render(result.color, swap.framebuffer, silhouette.width, silhouette.height, 0, 1);
            filter(result.color, GL11.GL_NEAREST);
            blit.render(swap.color, result.framebuffer, silhouette.width, silhouette.height, 0, 0);
            // LevelRenderer.doEntityOutline uses SRC_ALPHA / ONE_MINUS_SRC_ALPHA.
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            blit.render(result.color, previous.draw, silhouette.width, silhouette.height, 0, 0);
        } finally {
            dirty = false;
        }
    }

    private static void filter(int texture, int filter) {
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter);
    }

    public static void close() {
        if (silhouette != null) silhouette.close();
        if (swap != null) swap.close();
        if (result != null) result.close();
        if (sobel != null) sobel.close();
        if (blur != null) blur.close();
        if (blit != null) blit.close();
        if (captureProgram != 0) GL20.glDeleteProgram(captureProgram);
        silhouette = swap = result = null;
        sobel = blur = blit = null;
        captureProgram = 0;
        dirty = false;
    }
}

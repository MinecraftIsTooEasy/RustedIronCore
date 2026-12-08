package moddedmite.rustedironcore.internal.client.render;

import moddedmite.rustedironcore.api.model.TransparencyTarget;
import moddedmite.rustedironcore.api.model.blockbench.ParticleMesh;

import net.minecraft.Tessellator;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GLContext;

import java.nio.DoubleBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Consumes upstream mesh positions/UV/colors; material branches match Wintersky's shader.
 */
public final class BlockbenchParticleRenderer {

    private static int program;

    public static void render(
            List<ParticleMesh> meshes, double cameraX, double cameraY, double cameraZ) {
        if (meshes.isEmpty()) return;
        if (!GLContext.getCapabilities().OpenGL32)
            throw new IllegalStateException("Blockbench particle rendering requires OpenGL 3.2");
        try (RenderTargetState ignored = new RenderTargetState()) {
            if (program == 0) createProgram();
            GL20.glUseProgram(program);
            GL20.glUniform1i(GL20.glGetUniformLocation(program, "map"), 0);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glPushMatrix();
            try {
                GL11.glTranslated(-cameraX, -cameraY, -cameraZ);
                for (ParticleMesh mesh : sorted(meshes)) {
                    if (mesh.material() == 3) {
                        TransparencyPipeline.renderTo(
                                TransparencyTarget.ADDITIVE_PARTICLES, () -> draw(mesh));
                    } else draw(mesh);
                }
            } finally {
                GL11.glPopMatrix();
            }
        }
    }

    private static void draw(ParticleMesh mesh) {
        BlockbenchParticleResources.INSTANCE.bind(mesh.texture());
        GL20.glUniform1i(GL20.glGetUniformLocation(program, "materialType"), mesh.material());
        if (mesh.material() < 2) GL11.glEnable(GL11.GL_CULL_FACE);
        else GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDepthMask(
                mesh.material() < 2 || mesh.material() == 3 && TransparencyPipeline.isActive());
        GL11.glEnable(GL11.GL_BLEND);
        GL14.glBlendFuncSeparate(
                GL11.GL_SRC_ALPHA,
                mesh.material() == 3 ? GL11.GL_ONE : GL11.GL_ONE_MINUS_SRC_ALPHA,
                mesh.material() == 3
                        ? TransparencyPipeline.isActive() ? GL11.GL_ZERO : GL11.GL_SRC_ALPHA
                        : GL11.GL_ONE,
                mesh.material() == 3 ? GL11.GL_ONE : GL11.GL_ONE_MINUS_SRC_ALPHA);
        Tessellator t = Tessellator.instance;
        t.startDrawing(GL11.GL_TRIANGLES);
        double[] vertices = mesh.vertices();
        for (int i = 0; i < vertices.length; i += 9) {
            t.setColorRGBA_F(
                    (float) vertices[i + 5],
                    (float) vertices[i + 6],
                    (float) vertices[i + 7],
                    (float) vertices[i + 8]);
            t.addVertexWithUV(
                    vertices[i],
                    vertices[i + 1],
                    vertices[i + 2],
                    vertices[i + 3],
                    vertices[i + 4]);
        }
        t.draw();
    }

    private static List<ParticleMesh> sorted(List<ParticleMesh> meshes) {
        DoubleBuffer buffer = BufferUtils.createDoubleBuffer(16);
        double[] view = new double[16], projection = new double[16];
        GL11.glGetDouble(GL11.GL_MODELVIEW_MATRIX, buffer);
        buffer.get(view).clear();
        GL11.glGetDouble(GL11.GL_PROJECTION_MATRIX, buffer);
        buffer.get(projection);
        Map<ParticleMesh, Double> depths = new IdentityHashMap<>();
        for (ParticleMesh mesh : meshes) {
            double[] vertices = mesh.vertices();
            double x = 0, y = 0, z = 0;
            for (int i = 0; i < vertices.length; i += 9) {
                x += vertices[i];
                y += vertices[i + 1];
                z += vertices[i + 2];
            }
            int count = vertices.length / 9;
            x /= count;
            y /= count;
            z /= count;
            double vx = view[0] * x + view[4] * y + view[8] * z + view[12];
            double vy = view[1] * x + view[5] * y + view[9] * z + view[13];
            double vz = view[2] * x + view[6] * y + view[10] * z + view[14];
            double clipZ =
                    projection[2] * vx + projection[6] * vy + projection[10] * vz + projection[14];
            double clipW =
                    projection[3] * vx + projection[7] * vy + projection[11] * vz + projection[15];
            depths.put(mesh, clipZ / clipW);
        }
        List<ParticleMesh> sorted = new ArrayList<>(meshes);
        sorted.sort(Comparator.comparingDouble((ParticleMesh mesh) -> depths.get(mesh)).reversed());
        return sorted;
    }

    private static void createProgram() {
        int
                vertex =
                PostPass.compile(
                        GL20.GL_VERTEX_SHADER,
                        TransparencyPipeline.readShader("particle.vsh")),
                fragment = 0;
        try {
            fragment =
                    PostPass.compile(
                            GL20.GL_FRAGMENT_SHADER,
                            TransparencyPipeline.readShader("particle.fsh"));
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

package moddedmite.rustedironcore.internal.client.render;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import java.nio.FloatBuffer;
import java.util.function.Function;

/**
 * PostPass's screen-quad shader, input sampler and size/projection uniforms.
 */
final class PostPass implements AutoCloseable {

    private final int program, vertexArray, vertexBuffer;

    PostPass(String vertex, String fragment, Function<String, String> sources) {
        int vs = compile(GL20.GL_VERTEX_SHADER, sources.apply(vertex));
        int fs = 0;
        try {
            fs = compile(GL20.GL_FRAGMENT_SHADER, sources.apply(fragment));
            program = GL20.glCreateProgram();
            GL20.glAttachShader(program, vs);
            GL20.glAttachShader(program, fs);
            GL20.glBindAttribLocation(program, 0, "Position");
            GL20.glLinkProgram(program);
            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == 0) {
                String error = GL20.glGetProgramInfoLog(program, 32768);
                GL20.glDeleteProgram(program);
                throw new IllegalStateException(error);
            }
        } finally {
            GL20.glDeleteShader(vs);
            if (fs != 0) GL20.glDeleteShader(fs);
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
    }

    static int compile(int type, String source) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == 0) {
            String log = GL20.glGetShaderInfoLog(shader, 32768);
            GL20.glDeleteShader(shader);
            throw new IllegalStateException(log);
        }
        return shader;
    }

    void render(
            int texture,
            int framebuffer,
            int width,
            int height,
            float directionX,
            float directionY) {
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, framebuffer);
        GL11.glViewport(0, 0, width, height);
        GL20.glUseProgram(program);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL20.glUniform1i(GL20.glGetUniformLocation(program, "DiffuseSampler"), 0);
        GL20.glUniform2f(GL20.glGetUniformLocation(program, "InSize"), width, height);
        GL20.glUniform2f(GL20.glGetUniformLocation(program, "OutSize"), 1, 1);
        GL20.glUniform2f(GL20.glGetUniformLocation(program, "BlurDir"), directionX, directionY);
        GL20.glUniform4f(GL20.glGetUniformLocation(program, "ColorModulate"), 1, 1, 1, 1);
        FloatBuffer projection = BufferUtils.createFloatBuffer(16);
        projection.put(new float[]{2, 0, 0, 0, 0, 2, 0, 0, 0, 0, 1, 0, -1, -1, 0, 1}).flip();
        GL20.glUniformMatrix4(GL20.glGetUniformLocation(program, "ProjMat"), false, projection);
        GL30.glBindVertexArray(vertexArray);
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 6);
    }

    @Override
    public void close() {
        GL20.glDeleteProgram(program);
        GL15.glDeleteBuffers(vertexBuffer);
        GL30.glDeleteVertexArrays(vertexArray);
    }
}

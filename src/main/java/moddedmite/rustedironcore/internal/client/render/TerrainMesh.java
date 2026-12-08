package moddedmite.rustedironcore.internal.client.render;

import net.minecraft.OpenGlHelper;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;

import java.nio.IntBuffer;

final class TerrainMesh implements AutoCloseable {

    private int[] vertices;
    private final int indexCount;
    private QuadSortState sortState;
    private int vertexBuffer;
    private int indexBuffer;
    private double sortX = Double.NaN, sortY, sortZ;

    TerrainMesh(int[] vertices) {
        this.vertices = vertices;
        this.indexCount = vertices.length / 32 * 6;
    }

    void draw(boolean sort, boolean resort, double x, double y, double z) {
        int previousVertices = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        int previousIndices = GL11.glGetInteger(GL15.GL_ELEMENT_ARRAY_BUFFER_BINDING);
        GL11.glPushClientAttrib(GL11.GL_CLIENT_VERTEX_ARRAY_BIT);
        try {
            if (this.vertexBuffer == 0) {
                this.vertexBuffer = GL15.glGenBuffers();
                this.indexBuffer = GL15.glGenBuffers();
                GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.vertexBuffer);
                GL15.glBufferData(GL15.GL_ARRAY_BUFFER, buffer(this.vertices), GL15.GL_STATIC_DRAW);
                if (sort) this.sortState = new QuadSortState(this.vertices);
                this.vertices = null;
            }
            double dx = x - this.sortX, dy = y - this.sortY, dz = z - this.sortZ;
            if (Double.isNaN(this.sortX) || sort && resort && dx * dx + dy * dy + dz * dz > 1.0D) {
                IntBuffer indices = RenderUploadBuffer.reserve(this.indexCount);
                if (sort)
                    QuadSorting.writeIndices(
                            this.sortState.sort((float) x, (float) y, (float) z), indices);
                else {
                    for (int vertex = 0; vertex < this.indexCount / 6 * 4; vertex += 4)
                        indices.put(vertex)
                                .put(vertex + 1)
                                .put(vertex + 2)
                                .put(vertex + 2)
                                .put(vertex + 3)
                                .put(vertex);
                }
                indices.flip();
                GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, this.indexBuffer);
                GL15.glBufferData(GL15.GL_ELEMENT_ARRAY_BUFFER, indices, GL15.GL_DYNAMIC_DRAW);
                this.sortX = x;
                this.sortY = y;
                this.sortZ = z;
                if (!resort) this.sortState = null;
            }
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.vertexBuffer);
            GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, this.indexBuffer);
            GL11.glVertexPointer(3, GL11.GL_FLOAT, 32, 0L);
            GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY);
            OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
            GL11.glTexCoordPointer(2, GL11.GL_FLOAT, 32, 12L);
            GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
            OpenGlHelper.setClientActiveTexture(OpenGlHelper.lightmapTexUnit);
            GL11.glTexCoordPointer(2, GL11.GL_SHORT, 32, 28L);
            GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
            OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
            GL11.glColorPointer(4, GL11.GL_UNSIGNED_BYTE, 32, 20L);
            GL11.glEnableClientState(GL11.GL_COLOR_ARRAY);
            GL11.glDrawElements(GL11.GL_TRIANGLES, this.indexCount, GL11.GL_UNSIGNED_INT, 0L);
        } finally {
            GL11.glPopClientAttrib();
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, previousVertices);
            GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, previousIndices);
        }
    }

    private static IntBuffer buffer(int[] data) {
        IntBuffer buffer = RenderUploadBuffer.reserve(data.length);
        buffer.put(data).flip();
        return buffer;
    }

    @Override
    public void close() {
        if (this.vertexBuffer != 0) GL15.glDeleteBuffers(this.vertexBuffer);
        if (this.indexBuffer != 0) GL15.glDeleteBuffers(this.indexBuffer);
        this.vertexBuffer = this.indexBuffer = 0;
        this.vertices = null;
        this.sortState = null;
    }
}

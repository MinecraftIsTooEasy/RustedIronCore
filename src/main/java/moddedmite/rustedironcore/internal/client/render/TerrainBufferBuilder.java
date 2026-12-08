package moddedmite.rustedironcore.internal.client.render;

import net.minecraft.Tessellator;

import java.util.Arrays;

/**
 * MITE's actual 32-byte vertex layout, with growth instead of an implicit GL draw on overflow.
 */
final class TerrainBufferBuilder extends Tessellator {

    @Override
    public void addVertex(double x, double y, double z) {
        ensureCapacity(1);
        int index = this.rawBufferIndex;
        this.rawBuffer[index] = Float.floatToRawIntBits((float) (x + this.xOffset));
        this.rawBuffer[index + 1] = Float.floatToRawIntBits((float) (y + this.yOffset));
        this.rawBuffer[index + 2] = Float.floatToRawIntBits((float) (z + this.zOffset));
        this.rawBuffer[index + 3] = Float.floatToRawIntBits((float) this.textureU);
        this.rawBuffer[index + 4] = Float.floatToRawIntBits((float) this.textureV);
        this.rawBuffer[index + 5] = this.color;
        this.rawBuffer[index + 6] = this.normal;
        this.rawBuffer[index + 7] = this.brightness;
        this.rawBufferIndex += 8;
        this.vertexCount++;
        this.addedVertices++;
    }

    /**
     * RenderBlocks uses MITE's bulk entry points even for native water/glass geometry.
     */
    @Override
    public void add4VerticesWithUV(double[] x, double[] y, double[] z, double[] u, double[] v) {
        ensureCapacity(4);
        this.hasTexture = true;
        for (int vertex = 0; vertex < 4; vertex++) {
            int index = this.rawBufferIndex + vertex * 8;
            putPositionAndUV(index, x[vertex], y[vertex], z[vertex], u[vertex], v[vertex]);
            if (this.hasColor) this.rawBuffer[index + 5] = this.color;
            if (this.hasNormals) this.rawBuffer[index + 6] = this.normal;
            if (this.hasBrightness) this.rawBuffer[index + 7] = this.brightness;
        }
        this.rawBufferIndex += 32;
        this.vertexCount += 4;
        this.addedVertices += 4;
    }

    @Override
    public void add4VerticesWithUVandAO(
            double[] x,
            double[] y,
            double[] z,
            double[] u,
            double[] v,
            float[] red,
            float[] green,
            float[] blue,
            int[] brightness) {
        ensureCapacity(4);
        this.hasTexture = true;
        this.hasBrightness = true;
        if (!this.isColorDisabled) this.hasColor = true;
        for (int vertex = 0; vertex < 4; vertex++) {
            int index = this.rawBufferIndex + vertex * 8;
            putPositionAndUV(index, x[vertex], y[vertex], z[vertex], u[vertex], v[vertex]);
            if (!this.isColorDisabled) {
                int r = (int) (red[vertex] * 255.0F);
                int g = (int) (green[vertex] * 255.0F);
                int b = (int) (blue[vertex] * 255.0F);
                this.rawBuffer[index + 5] =
                        little_endian
                                ? 0xFF000000 | b << 16 | g << 8 | r
                                : r << 24 | g << 16 | b << 8 | 255;
            }
            if (this.hasNormals) this.rawBuffer[index + 6] = this.normal;
            this.rawBuffer[index + 7] = brightness[vertex];
        }
        this.rawBufferIndex += 32;
        this.vertexCount += 4;
        this.addedVertices += 4;
    }

    private void putPositionAndUV(int index, double x, double y, double z, double u, double v) {
        this.rawBuffer[index] = Float.floatToRawIntBits((float) (x + this.xOffset));
        this.rawBuffer[index + 1] = Float.floatToRawIntBits((float) (y + this.yOffset));
        this.rawBuffer[index + 2] = Float.floatToRawIntBits((float) (z + this.zOffset));
        this.rawBuffer[index + 3] = Float.floatToRawIntBits((float) u);
        this.rawBuffer[index + 4] = Float.floatToRawIntBits((float) v);
    }

    private void ensureCapacity(int vertices) {
        int required = this.rawBufferIndex + vertices * 8;
        if (required > this.rawBuffer.length)
            this.rawBuffer =
                    Arrays.copyOf(this.rawBuffer, Math.max(required, this.rawBuffer.length * 2));
    }

    @Override
    public int draw() {
        throw new IllegalStateException(
                "A terrain build buffer must be uploaded through TerrainMesh");
    }
}

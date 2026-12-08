package moddedmite.rustedironcore.internal.client.render;

import moddedmite.rustedironcore.api.model.TerrainRenderLayer;

import java.util.Arrays;

/**
 * SectionBufferBuilderPack: reuse one contiguous, growing buffer per terrain layer.
 */
final class TerrainBufferBuilderPack {

    private final TerrainBufferBuilder buffer = new TerrainBufferBuilder();
    private final int[][] layers = new int[TerrainRenderLayer.values().length][];
    private final int[] sizes = new int[this.layers.length];

    TerrainBufferBuilder begin(TerrainRenderLayer layer, int x, int y, int z) {
        int index = layer.ordinal();
        if (this.layers[index] == null) this.layers[index] = new int[1024];
        this.buffer.rawBuffer = this.layers[index];
        this.buffer.startDrawingQuads();
        this.buffer.rawBufferIndex = this.sizes[index];
        this.buffer.vertexCount = this.buffer.addedVertices = this.sizes[index] / 8;
        this.buffer.setTranslation(-x, -y, -z);
        return this.buffer;
    }

    void end(TerrainRenderLayer layer) {
        int index = layer.ordinal();
        this.layers[index] = this.buffer.rawBuffer;
        this.sizes[index] = this.buffer.rawBufferIndex;
        this.buffer.isDrawing = false;
        this.buffer.reset();
    }

    int[] build(TerrainRenderLayer layer) {
        int index = layer.ordinal();
        return this.sizes[index] == 0 ? null : Arrays.copyOf(this.layers[index], this.sizes[index]);
    }

    void clear() {
        Arrays.fill(this.sizes, 0);
    }
}

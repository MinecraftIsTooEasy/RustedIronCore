package moddedmite.rustedironcore.api.model;

/**
 * Minecraft 1.21.1's five chunk-buffer layers, in LevelRenderer draw order.
 */
public enum TerrainRenderLayer {

    SOLID(true, false, 0.0F),
    CUTOUT_MIPPED(true, false, 0.5F),
    CUTOUT(false, false, 0.1F),
    TRANSLUCENT(true, true, 0.0F),
    TRIPWIRE(true, true, 0.1F);

    private final boolean mipmapped;
    private final boolean translucent;
    private final float alphaCutoff;

    TerrainRenderLayer(boolean mipmapped, boolean translucent, float alphaCutoff) {
        this.mipmapped = mipmapped;
        this.translucent = translucent;
        this.alphaCutoff = alphaCutoff;
    }

    public boolean isMipmapped() {
        return this.mipmapped;
    }

    public boolean isTranslucent() {
        return this.translucent;
    }

    public float getAlphaCutoff() {
        return this.alphaCutoff;
    }
}

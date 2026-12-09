package moddedmite.rustedironcore.api.model.blockbench;

/**
 * Immutable sprite mapping from model UVs to bound-texture UVs, as in a texture atlas.
 * This value is safe to share across render calls and does not own GPU resources.
 *
 * @param uScale multiplier applied to model U
 * @param vScale multiplier applied to model V
 * @param uOffset offset added after scaling U
 * @param vOffset offset added after scaling V
 */
public record BlockbenchUvTransform(double uScale, double vScale, double uOffset, double vOffset) {

    /** Unmodified model UVs. */
    public static final BlockbenchUvTransform IDENTITY = new BlockbenchUvTransform(1, 1, 0, 0);

    /**
     * @param u model U coordinate
     * @return mapped U coordinate
     */
    public double u(double u) {
        return u * this.uScale + this.uOffset;
    }

    /**
     * @param v model V coordinate
     * @return mapped V coordinate
     */
    public double v(double v) {
        return v * this.vScale + this.vOffset;
    }
}

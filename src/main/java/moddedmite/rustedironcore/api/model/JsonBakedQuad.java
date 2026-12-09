package moddedmite.rustedironcore.api.model;

import net.minecraft.Icon;

/** FaceBakery/BakedQuad data adapted to MITE's double-position Tessellator and two texture atlases. */
final class JsonBakedQuad {

    final double[][] vertices;
    final double[] normal;
    final JsonModelDirection facing;
    private final float[] uv;
    private final int uvRotation;
    private Icon sprite;
    private float minU, maxU, minV, maxV;
    private double[][] textureUv;

    JsonBakedQuad(
            double[][] vertices, double[] normal, JsonModelDirection facing,
            float[] uv, int uvRotation) {
        this.vertices = vertices;
        this.normal = normal;
        this.facing = facing;
        this.uv = uv.clone();
        this.uvRotation = uvRotation;
    }

    double[][] textureUv(Icon sprite) {
        // Re-stitching may move an existing sprite object, so identity alone is insufficient.
        if (this.sprite != sprite || this.minU != sprite.getMinU() || this.maxU != sprite.getMaxU()
                || this.minV != sprite.getMinV() || this.maxV != sprite.getMaxV()) {
            this.sprite = sprite;
            this.minU = sprite.getMinU();
            this.maxU = sprite.getMaxU();
            this.minV = sprite.getMinV();
            this.maxV = sprite.getMaxV();
            this.textureUv = JsonBlockModelRenderer.createTextureUv(sprite, this.uv, this.uvRotation);
        }
        return this.textureUv;
    }
}

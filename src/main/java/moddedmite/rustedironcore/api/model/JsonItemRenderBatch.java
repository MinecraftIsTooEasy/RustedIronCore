package moddedmite.rustedironcore.api.model;

import net.minecraft.Tessellator;

/** Keeps atlas and native lightmap-array changes at ordered draw boundaries. */
final class JsonItemRenderBatch implements AutoCloseable {

    private final Tessellator tessellator;
    private final int originalBrightness;
    private final boolean originalHasBrightness;
    private boolean drawing;
    private int atlas;
    private boolean emissive;

    JsonItemRenderBatch(Tessellator tessellator) {
        this.tessellator = tessellator;
        this.originalBrightness = tessellator.brightness;
        this.originalHasBrightness = tessellator.hasBrightness;
    }

    void select(int atlas, boolean emissive) {
        if (this.drawing && (this.atlas != atlas || this.emissive != emissive)) flush();
        if (this.drawing) return;
        JsonBlockModelRenderer.bindTextureAtlas(atlas);
        this.atlas = atlas;
        this.emissive = emissive;
        this.tessellator.startDrawingQuads();
        this.drawing = true;
    }

    private void flush() {
        if (!this.drawing) return;
        try {
            this.tessellator.draw();
        } finally {
            this.drawing = false;
            this.tessellator.brightness = this.originalBrightness;
            this.tessellator.hasBrightness = this.originalHasBrightness;
        }
    }

    @Override
    public void close() {
        flush();
    }
}

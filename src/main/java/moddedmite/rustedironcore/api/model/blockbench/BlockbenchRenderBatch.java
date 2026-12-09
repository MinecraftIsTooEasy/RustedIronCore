package moddedmite.rustedironcore.api.model.blockbench;

import moddedmite.rustedironcore.internal.client.texture.TextureSamplingState;

import net.minecraft.Tessellator;

import org.lwjgl.opengl.GL11;

import java.util.List;
import java.util.function.IntUnaryOperator;

/** Consecutive primitives only: texture, topology and lighting boundaries retain their original order. */
final class BlockbenchRenderBatch implements AutoCloseable {

    private final Tessellator tessellator;
    private final BlockbenchTextureResolver textures;
    private final IntUnaryOperator tint;
    private final int color;
    private final int originalBrightness;
    private final boolean originalHasBrightness;
    private final boolean originalLighting;
    private BlockbenchTexture texture;
    private int mode;
    private boolean shade;
    private boolean drawing;

    BlockbenchRenderBatch(
            Tessellator tessellator, BlockbenchTextureResolver textures,
            IntUnaryOperator tint, int color) {
        this.tessellator = tessellator;
        this.textures = textures;
        this.tint = tint;
        this.color = color;
        this.originalBrightness = tessellator.brightness;
        this.originalHasBrightness = tessellator.hasBrightness;
        this.originalLighting = GL11.glIsEnabled(GL11.GL_LIGHTING);
    }

    void append(BlockbenchPrimitive primitive, BlockbenchTexture texture, int packedLight) {
        int mode = primitive.vertices().size() == 3 ? GL11.GL_TRIANGLES : GL11.GL_QUADS;
        if (this.drawing && (this.texture != texture || this.mode != mode || this.shade != primitive.shade()))
            flush();
        if (!this.drawing) {
            this.texture = texture;
            this.mode = mode;
            this.shade = primitive.shade();
            this.textures.bind(texture);
            TextureSamplingState.apply();
            if (!this.shade) GL11.glDisable(GL11.GL_LIGHTING);
            this.tessellator.startDrawing(mode);
            this.drawing = true;
        }
        int faceColor = primitive.tintIndex() < 0 ? 0xFFFFFF : this.tint.applyAsInt(primitive.tintIndex());
        this.tessellator.setColorRGBA(
                (faceColor >> 16 & 255) * (this.color >> 16 & 255) / 255,
                (faceColor >> 8 & 255) * (this.color >> 8 & 255) / 255,
                (faceColor & 255) * (this.color & 255) / 255,
                this.color >>> 24);
        int emission = primitive.lightEmission() << 4;
        this.tessellator.setBrightness(
                Math.max(packedLight & 65535, emission)
                        | (Math.max(packedLight >>> 16 & 65535, emission) << 16));
        List<BlockbenchVector> normals = primitive.normals();
        for (int i = 0; i < primitive.vertices().size(); i++) {
            BlockbenchVector normal = normals.get(i);
            this.tessellator.setNormal((float) normal.x(), (float) normal.y(), (float) normal.z());
            BlockbenchVector position = primitive.vertices().get(i);
            BlockbenchVector uv = this.textures.mapUv(texture, primitive.uv().get(i));
            this.tessellator.addVertexWithUV(position.x(), position.y(), position.z(), uv.x(), uv.y());
        }
    }

    void flush() {
        if (!this.drawing) return;
        try {
            this.tessellator.draw();
        } finally {
            this.drawing = false;
            this.tessellator.brightness = this.originalBrightness;
            this.tessellator.hasBrightness = this.originalHasBrightness;
            if (this.originalLighting) GL11.glEnable(GL11.GL_LIGHTING);
        }
    }

    @Override
    public void close() {
        flush();
    }
}

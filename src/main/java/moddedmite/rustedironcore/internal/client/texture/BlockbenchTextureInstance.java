package moddedmite.rustedironcore.internal.client.texture;

import moddedmite.rustedironcore.api.model.blockbench.BlockbenchTextureAnimation;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchVector;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchUvTransform;

import net.minecraft.DynamicTexture;

import org.lwjgl.opengl.GL11;

import java.util.List;

/**
 * A frame-sized dynamic texture; each mip level interpolates its own source frames.
 */
public final class BlockbenchTextureInstance implements AutoCloseable {

    private final BlockbenchTextureAnimation animation;
    private final DynamicTexture texture;
    private final SpriteMipmaps mipmaps;
    private int lastFrame = -1;
    private int lastNextFrame = -1;
    private double lastWeight = Double.NaN;

    public BlockbenchTextureInstance(BlockbenchTextureAnimation animation) {
        this.animation = animation;
        texture = new DynamicTexture(animation.width(), animation.height());
        AtlasMipmaps.allocate(
                texture.getGlTextureId(), animation.width(), animation.height(), List.of());
        mipmaps = animation.createMipmaps(AtlasMipmaps.getBoundLevels());
    }

    public void bind(double seconds) {
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture.getGlTextureId());
        int frame = animation.pixelFrameIndex(seconds);
        int nextFrame = animation.nextPixelFrameIndex(seconds);
        double weight = animation.frameCount() > 1 ? animation.weight(seconds) : 1;
        if (frame == lastFrame && nextFrame == lastNextFrame && weight == lastWeight) return;
        if (weight == 1 || frame == nextFrame) {
            AtlasMipmaps.uploadSpriteFrame(
                    mipmaps.frame(frame),
                    animation.width(),
                    animation.height(),
                    0,
                    0,
                    false,
                    false);
        } else {
            AtlasMipmaps.uploadInterpolatedFrame(
                    mipmaps.interpolate(frame, nextFrame, weight),
                    animation.width(),
                    animation.height(),
                    0,
                    0);
        }
        lastFrame = frame;
        lastNextFrame = nextFrame;
        lastWeight = weight;
    }

    public BlockbenchVector mapUv(BlockbenchVector uv, double seconds) {
        return animation.mapUv(uv, seconds);
    }

    public BlockbenchUvTransform uvTransform(double seconds) {
        return animation.uvTransform(seconds);
    }

    @Override
    public void close() {
        AtlasMipmaps.remove(texture.getGlTextureId());
        GL11.glDeleteTextures(texture.getGlTextureId());
    }
}

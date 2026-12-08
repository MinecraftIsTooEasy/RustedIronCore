package moddedmite.rustedironcore.internal.client.texture;

import java.util.List;

/**
 * SpriteContents.byMipLevel and InterpolationData, owned by one immutable sprite generation.
 */
public final class SpriteMipmaps {

    private final List<int[]> frames;
    private final int width, height, levels;
    private final int[][][] mipmaps;
    private int[][] activeFrame;

    public SpriteMipmaps(List<int[]> frames, int width, int height, int levels) {
        this.frames = frames;
        this.width = width;
        this.height = height;
        this.levels = levels;
        this.mipmaps = new int[frames.size()][][];
    }

    public int levels() {
        return this.levels;
    }

    /**
     * Borrowed immutable frame pixels; level zero shares the sprite's original array.
     */
    public int[][] frame(int index) {
        if (this.mipmaps[index] == null)
            this.mipmaps[index] =
                    MipmapGenerator.generateMipLevels(
                            this.frames.get(index), this.width, this.height, this.levels);
        return this.mipmaps[index];
    }

    /**
     * Borrowed output, valid until the next interpolation on this sprite.
     */
    public int[][] interpolate(int current, int next, double weight) {
        int[][] first = frame(current), second = frame(next);
        if (this.activeFrame == null) {
            this.activeFrame = new int[this.levels + 1][];
            for (int level = 0; level <= this.levels; level++)
                this.activeFrame[level] = new int[first[level].length];
        }
        MipmapGenerator.interpolate(first, second, this.activeFrame, weight);
        return this.activeFrame;
    }
}

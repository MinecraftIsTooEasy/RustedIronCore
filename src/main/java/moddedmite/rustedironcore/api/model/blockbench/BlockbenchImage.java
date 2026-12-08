package moddedmite.rustedironcore.api.model.blockbench;

/**
 * Original ARGB image used by texture-derived geometry; animation frames share one silhouette.
 */
public record BlockbenchImage(int width, int height, int[] pixels) {

    public BlockbenchImage {
        if (width <= 0 || height <= 0 || pixels.length != width * height)
            throw new IllegalArgumentException("Invalid model image dimensions");
        pixels = pixels.clone();
    }

    @Override
    public int[] pixels() {
        return pixels.clone();
    }

    public int alpha(int x, int y) {
        return pixels[y * width + x] >>> 24;
    }
}

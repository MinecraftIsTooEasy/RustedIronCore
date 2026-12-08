package moddedmite.rustedironcore.internal.client.texture;

/**
 * Minecraft 1.21.1 MipmapGenerator, operating on MITE's ARGB pixel arrays.
 */
public final class MipmapGenerator {

    private static final float[] POW22 = new float[256];

    static {
        for (int i = 0; i < 256; i++) POW22[i] = (float) Math.pow((float) i / 255.0F, 2.2D);
    }

    public static int[][] generateMipLevels(int[] pixels, int width, int height, int levels) {
        if (width <= 0
                || height <= 0
                || pixels.length < width * height
                || levels < 0
                || levels
                > Math.min(
                Integer.numberOfTrailingZeros(width),
                Integer.numberOfTrailingZeros(height))) {
            throw new IllegalArgumentException("Invalid mipmap image dimensions/level count");
        }
        int[][] images = new int[levels + 1][];
        images[0] = pixels;
        boolean transparent = false;
        for (int pixel : pixels)
            if (pixel >>> 24 == 0) {
                transparent = true;
                break;
            }
        for (int level = 1; level <= levels; level++) {
            int previousWidth = width >> (level - 1);
            int w = width >> level, h = height >> level;
            int[] previous = images[level - 1];
            int[] image = images[level] = new int[w * h];
            for (int y = 0; y < h; y++)
                for (int x = 0; x < w; x++) {
                    int index = y * 2 * previousWidth + x * 2;
                    image[y * w + x] =
                            alphaBlend(
                                    previous[index],
                                    previous[index + 1],
                                    previous[index + previousWidth],
                                    previous[index + previousWidth + 1],
                                    transparent);
                }
        }
        return images;
    }

    /**
     * SpriteContents.InterpolationData blends each existing mip level, not a newly generated chain
     * of already-interpolated level-zero pixels.
     */
    public static int[][] interpolate(
            int[] current, int[] next, int width, int height, int levels, double currentWeight) {
        int[][] a = generateMipLevels(current, width, height, levels),
                b = generateMipLevels(next, width, height, levels);
        int[][] result = new int[levels + 1][];
        for (int level = 0; level <= levels; level++) {
            result[level] = new int[a[level].length];
        }
        interpolate(a, b, result, currentWeight);
        return result;
    }

    public static void interpolate(int[][] a, int[][] b, int[][] result, double currentWeight) {
        for (int level = 0; level < result.length; level++) {
            for (int i = 0; i < result[level].length; i++) {
                int first = a[level][i], second = b[level][i], mixed = first & 0xFF000000;
                for (int shift = 0; shift <= 16; shift += 8) {
                    int channel =
                            (int)
                                    (currentWeight * (first >> shift & 255)
                                            + (1 - currentWeight) * (second >> shift & 255));
                    mixed |= channel << shift;
                }
                result[level][i] = mixed;
            }
        }
    }

    private static int alphaBlend(int a, int b, int c, int d, boolean transparent) {
        int output = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            float sum = 0;
            if (!transparent || a >>> 24 != 0) sum += POW22[a >> shift & 255];
            if (!transparent || b >>> 24 != 0) sum += POW22[b >> shift & 255];
            if (!transparent || c >>> 24 != 0) sum += POW22[c >> shift & 255];
            if (!transparent || d >>> 24 != 0) sum += POW22[d >> shift & 255];
            // The opaque branch in vanilla rounds through float before conversion.
            double value =
                    transparent
                            ? Math.pow(sum / 4.0F, 1.0D / 2.2D)
                            : (float) Math.pow(sum * 0.25D, 1.0D / 2.2D);
            int channel = (int) (value * 255.0D);
            if (transparent && shift == 24 && channel < 96) channel = 0;
            output |= channel << shift;
        }
        return output;
    }
}

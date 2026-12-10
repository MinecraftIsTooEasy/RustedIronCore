package moddedmite.rustedironcore.api.model.blockbench;

import moddedmite.rustedironcore.api.math.Vector3;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import moddedmite.rustedironcore.internal.client.texture.SpriteMipmaps;

import java.util.ArrayList;
import java.util.List;

/**
 * TextureAnimator frame order and MCMeta frame-duration/interpolation contracts.
 */
public final class BlockbenchTextureAnimation {

    private final int width, height;
    private final int[][] frames;
    private final int[] order;
    private final double[] durations;
    private final boolean interpolate;
    private final double period;
    private final int frameCount;
    private final boolean sheet;

    public BlockbenchTextureAnimation(
            BlockbenchModel model, BlockbenchTexture texture, int width, int height, int[] pixels) {
        this(model, texture, width, height, pixels, null);
    }

    public BlockbenchTextureAnimation(
            BlockbenchModel model,
            BlockbenchTexture texture,
            int width,
            int height,
            int[] pixels,
            JsonObject metadata) {
        if (metadata != null) {
            int frameWidth =
                    metadata.has("width")
                            ? metadata.get("width").getAsInt()
                            : metadata.has("height") ? width : Math.min(width, height);
            int frameHeight =
                    metadata.has("height")
                            ? metadata.get("height").getAsInt()
                            : metadata.has("width") ? height : Math.min(width, height);
            if (frameWidth <= 0
                    || frameHeight <= 0
                    || width % frameWidth != 0
                    || height % frameHeight != 0)
                throw new IllegalArgumentException(
                        "Invalid MCMeta frame dimensions: " + texture.name());
            this.width = frameWidth;
            this.height = frameHeight;
            sheet = false;
            int columns = width / frameWidth;
            frameCount = columns * (height / frameHeight);
            frames = new int[frameCount][frameWidth * frameHeight];
            for (int frame = 0; frame < frameCount; frame++)
                for (int y = 0; y < frameHeight; y++)
                    System.arraycopy(
                            pixels,
                            (frame / columns * frameHeight + y) * width
                                    + frame % columns * frameWidth,
                            frames[frame],
                            y * frameWidth,
                            frameWidth);
            int defaultTime = metadata.has("frametime") ? metadata.get("frametime").getAsInt() : 1;
            if (defaultTime < 1)
                throw new IllegalArgumentException("Non-positive MCMeta frametime");
            List<Integer> indices = new ArrayList<>();
            List<Double> times = new ArrayList<>();
            if (metadata.has("frames"))
                for (JsonElement value : metadata.getAsJsonArray("frames")) {
                    int index =
                            value.isJsonObject()
                                    ? value.getAsJsonObject().get("index").getAsInt()
                                    : value.getAsInt();
                    int ticks =
                            value.isJsonObject() && value.getAsJsonObject().has("time")
                                    ? value.getAsJsonObject().get("time").getAsInt()
                                    : defaultTime;
                    if (index < 0 || index >= frameCount || ticks <= 0)
                        throw new IllegalArgumentException("Invalid MCMeta animation frame");
                    indices.add(index);
                    times.add(ticks / 20.0);
                }
            if (indices.isEmpty())
                for (int i = 0; i < frameCount; i++) {
                    indices.add(i);
                    times.add(defaultTime / 20.0);
                }
            order = indices.stream().mapToInt(Integer::intValue).toArray();
            durations = times.stream().mapToDouble(Double::doubleValue).toArray();
            period = times.stream().mapToDouble(Double::doubleValue).sum();
            interpolate = metadata.has("interpolate") && metadata.get("interpolate").getAsBoolean();
            return;
        }
        this.width = width;
        BlockbenchModelFormat format =
                BlockbenchModelFormats.resolve(model.modelFormat(), model.data());
        int count =
                format.animatedTextures()
                        ? Math.max(
                        1,
                        (int)
                                Math.ceil(
                                        (double) texture.uvWidth()
                                        * height
                                        / (texture.uvHeight() * width)
                                        - 0.05))
                        : 1;
        sheet = !format.textureMcmeta() && count > 1;
        frameCount = count;
        if (!sheet && height % count != 0)
            throw new IllegalArgumentException(
                    "Animated texture frames must divide the image height: " + texture.name());
        this.height = sheet ? height : height / count;
        frames = new int[sheet ? 1 : count][width * this.height];
        for (int i = 0; i < frames.length; i++)
            System.arraycopy(pixels, i * width * this.height, frames[i], 0, frames[i].length);
        JsonObject data =
                model.data().getAsJsonArray("textures").get(texture.index()).getAsJsonObject();
        double duration =
                format.textureMcmeta()
                        ? Math.max(
                        16.66,
                        50
                        * (data.has("frame_time")
                           ? data.get("frame_time").getAsDouble()
                           : 1))
                          / 1000
                        : 1 / Math.max(1, data.has("fps") ? data.get("fps").getAsDouble() : 7);
        List<Integer> indices = new ArrayList<>();
        List<Double> times = new ArrayList<>();
        String type = BlockbenchModelLoader.string(data, "frame_order_type", "loop");
        if (type.equals("custom")
                && !BlockbenchModelLoader.string(data, "frame_order", "").isBlank()) {
            for (String entry : data.get("frame_order").getAsString().strip().split("\\s+")) {
                String[] parts = entry.split(":");
                indices.add(Math.floorMod(Integer.parseInt(parts[0]), count));
                double time =
                        format.textureMcmeta() && parts.length > 1
                                ? Integer.parseInt(parts[1]) / 20.0
                                : duration;
                if (!(time > 0))
                    throw new IllegalArgumentException("Non-positive texture frame duration");
                times.add(time);
            }
        } else {
            for (int i = 0; i < count; i++)
                indices.add(type.equals("backwards") ? count - 1 - i : i);
            if (type.equals("back_and_forth")) for (int i = count - 2; i > 0; i--) indices.add(i);
            for (int ignored : indices) times.add(duration);
        }
        order = indices.stream().mapToInt(Integer::intValue).toArray();
        durations = times.stream().mapToDouble(Double::doubleValue).toArray();
        period = times.stream().mapToDouble(Double::doubleValue).sum();
        interpolate =
                format.textureMcmeta()
                        && data.has("frame_interpolate")
                        && data.get("frame_interpolate").getAsBoolean();
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public int frameCount() {
        return frameCount;
    }

    public int frameIndex(double seconds) {
        return order[sequenceIndex(seconds)];
    }

    public int[] pixels(double seconds) {
        return frames[sheet ? 0 : frameIndex(seconds)].clone();
    }

    public int[] nextPixels(double seconds) {
        return frames[sheet ? 0 : order[(sequenceIndex(seconds) + 1) % order.length]].clone();
    }

    public int nextFrameIndex(double seconds) {
        return order[(sequenceIndex(seconds) + 1) % order.length];
    }

    /**
     * Shares immutable source pixels with the renderer instead of cloning them for every bind.
     */
    public SpriteMipmaps createMipmaps(int levels) {
        return new SpriteMipmaps(List.of(frames), this.width, this.height, levels);
    }

    public int pixelFrameIndex(double seconds) {
        return sheet ? 0 : frameIndex(seconds);
    }

    public int nextPixelFrameIndex(double seconds) {
        return sheet ? 0 : nextFrameIndex(seconds);
    }

    /**
     * Blockbench's floating display_height is preserved as a UV range on the original sheet.
     */
    public Vector3 mapUv(Vector3 uv, double seconds) {
        return sheet
                ? new Vector3(uv.x(), (uv.y() + frameIndex(seconds)) / frameCount, uv.z())
                : uv;
    }

    /**
     * Supplies the current sheet-frame mapping for packed vertex emission. Pixel-upload animations
     * retain identity UVs; fractional Blockbench sheets select their original vertical frame.
     *
     * @param seconds animation time in seconds
     * @return immutable affine mapping for this frame; never null
     */
    public BlockbenchUvTransform uvTransform(double seconds) {
        return sheet
                ? new BlockbenchUvTransform(1, 1.0 / frameCount, 0, (double) frameIndex(seconds) / frameCount)
                : BlockbenchUvTransform.IDENTITY;
    }

    public double weight(double seconds) {
        if (!interpolate) return 1;
        double time = Math.max(0, seconds) % period;
        int index = sequenceIndex(seconds);
        for (int i = 0; i < index; i++) time -= durations[i];
        return 1 - time / durations[index];
    }

    private int sequenceIndex(double seconds) {
        if (!Double.isFinite(seconds)) throw new IllegalArgumentException("Invalid texture time");
        double time = Math.max(0, seconds) % period;
        for (int i = 0; i < durations.length - 1; i++) {
            if (time < durations[i]) return i;
            time -= durations[i];
        }
        return durations.length - 1;
    }
}

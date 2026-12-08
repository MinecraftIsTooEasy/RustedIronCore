package moddedmite.rustedironcore.api.model.blockbench;

import com.google.gson.JsonObject;

public record BlockbenchTexture(
        int index,
        String uuid,
        String name,
        String namespace,
        String folder,
        String source,
        int uvWidth,
        int uvHeight) {

    static BlockbenchTexture read(
            int index, JsonObject texture, int width, int height, boolean perTextureUvSize) {
        int w =
                perTextureUvSize && texture.has("uv_width")
                        ? texture.get("uv_width").getAsInt()
                        : width;
        int h =
                perTextureUvSize && texture.has("uv_height")
                        ? texture.get("uv_height").getAsInt()
                        : height;
        if (w <= 0 || h <= 0)
            throw new IllegalArgumentException("Invalid Blockbench texture UV size");
        return new BlockbenchTexture(
                index,
                BlockbenchModelLoader.string(texture, "uuid", Integer.toString(index)),
                BlockbenchModelLoader.string(texture, "name", "texture"),
                BlockbenchModelLoader.string(texture, "namespace", "minecraft"),
                BlockbenchModelLoader.string(texture, "folder", ""),
                BlockbenchModelLoader.string(texture, "source", ""),
                w,
                h);
    }
}

package moddedmite.rustedironcore.api.model.blockbench;

import com.google.gson.JsonObject;
import huix.glacier.util.Identifier;

import java.util.Objects;

/**
 * Immutable authored texture slot or runtime resource binding. Resource replacement preserves
 * the original slot index so the model's UV/animation definitions remain authoritative.
 * @param index original model texture index
 * @param uuid authored texture identity
 * @param name authored PNG name
 * @param namespace authored resource namespace
 * @param folder authored folder below textures/
 * @param source embedded data URI, authored source hint, or an explicit runtime resource binding
 * @param uvWidth authored UV width in pixels
 * @param uvHeight authored UV height in pixels
 */
public record BlockbenchTexture(
        int index,
        String uuid,
        String name,
        String namespace,
        String folder,
        String source,
        int uvWidth,
        int uvHeight) {

    /**
     * Resolves an external texture path; no disk access or resource lookup is performed.
     * Authored textures use namespace/folder/name below textures/; runtime replacements may use
     * any complete resource-pack path, including optifine/random/entity/.
     * @return complete namespaced PNG resource, or null for an embedded data image
     */
    public Identifier resource() {
        if (this.source.startsWith("data:image/")) return null;
        if (this.source.startsWith("resource:")) return new Identifier(this.source.substring("resource:".length()));
        String file = this.name.endsWith(".png") ? this.name : this.name + ".png";
        return new Identifier(this.namespace, "textures/" + (this.folder.isEmpty() ? "" : this.folder + "/") + file);
    }

    /**
     * Creates an independent external binding while preserving this slot's UV and animation data.
     * Resource caches distinguish replacement paths and release them with the owning model.
     * @param resource complete namespaced resource path including .png; non-null
     * @return immutable texture binding; never null
     */
    public BlockbenchTexture withResource(Identifier resource) {
        return new BlockbenchTexture(this.index, this.uuid, this.name, this.namespace, this.folder,
                "resource:" + Objects.requireNonNull(resource), this.uvWidth, this.uvHeight);
    }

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

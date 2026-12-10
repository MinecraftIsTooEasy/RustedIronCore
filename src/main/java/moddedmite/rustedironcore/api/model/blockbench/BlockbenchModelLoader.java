package moddedmite.rustedironcore.api.model.blockbench;

import moddedmite.rustedironcore.api.math.Vector3;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads Blockbench's project codec, independently of the vanilla block/item model loader.
 */
public final class BlockbenchModelLoader {

    /**
     * Parses a 4.x/5.x project without closing the caller-owned reader or accessing OpenGL.
     */
    public static BlockbenchModel read(Reader reader) {
        return read(new JsonParser().parse(reader).getAsJsonObject());
    }

    /**
     * Parses a defensive copy of a project. Referenced images are resolved separately.
     *
     * @throws IllegalArgumentException if codec version, node identity or project data is invalid
     */
    public static BlockbenchModel read(JsonObject input) {
        JsonObject root = copy(input);
        JsonObject meta = root.getAsJsonObject("meta");
        if (meta == null)
            throw new IllegalArgumentException("Blockbench project has no meta object");
        String version = string(meta, "format_version", string(meta, "format", ""));
        String format = string(meta, "model_format", "free");
        int major;
        try {
            major = Integer.parseInt(version.split("\\.")[0]);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid bbmodel format_version: " + version, ex);
        }
        if (major < 4 || major > 5)
            throw new IllegalArgumentException(
                    "Supported bbmodel codec versions: 4.x and 5.x; got " + version);
        Map<String, JsonObject> raw = new LinkedHashMap<>();
        Map<String, String> types = new HashMap<>(), parents = new HashMap<>();
        for (JsonElement e : array(root, "elements")) {
            JsonObject node = e.getAsJsonObject();
            if (!node.has("box_uv") && meta.has("box_uv")) node.add("box_uv", meta.get("box_uv"));
            String id = requiredId(node);
            if (raw.putIfAbsent(id, node) != null)
                throw new IllegalArgumentException("Duplicate node UUID: " + id);
            types.put(id, string(node, "type", "cube"));
        }
        for (JsonElement e : array(root, "groups")) {
            JsonObject node = e.getAsJsonObject();
            String id = requiredId(node);
            if (raw.putIfAbsent(id, node) != null)
                throw new IllegalArgumentException("Duplicate node UUID: " + id);
            types.put(id, "group");
        }
        hierarchy(array(root, "outliner"), null, raw, types, parents, major < 5);
        Map<String, BlockbenchNode> nodes = new LinkedHashMap<>();
        for (var entry : raw.entrySet())
            nodes.put(
                    entry.getKey(),
                    new BlockbenchNode(
                            entry.getKey(),
                            parents.get(entry.getKey()),
                            types.get(entry.getKey()),
                            entry.getValue()));
        JsonObject resolution =
                root.has("resolution") ? root.getAsJsonObject("resolution") : new JsonObject();
        int width = resolution.has("width") ? resolution.get("width").getAsInt() : 16;
        int height = resolution.has("height") ? resolution.get("height").getAsInt() : 16;
        BlockbenchModelFormat capabilities = BlockbenchModelFormats.resolve(format, root);
        List<BlockbenchTexture> textures = new ArrayList<>();
        for (JsonElement t : array(root, "textures"))
            textures.add(
                    BlockbenchTexture.read(
                            textures.size(),
                            t.getAsJsonObject(),
                            width,
                            height,
                            capabilities.perTextureUvSize()));
        Map<String, BlockbenchAnimation> animations = new LinkedHashMap<>();
        for (JsonElement a : array(root, "animations")) {
            BlockbenchAnimation animation =
                    BlockbenchAnimation.read(a.getAsJsonObject(), major < 5);
            if (animations.putIfAbsent(animation.name(), animation) != null)
                throw new IllegalArgumentException("Duplicate animation name: " + animation.name());
        }
        return new BlockbenchModel(version, format, nodes, textures, animations, root);
    }

    private static void hierarchy(
            JsonArray entries,
            String parent,
            Map<String, JsonObject> raw,
            Map<String, String> types,
            Map<String, String> parents,
            boolean embeddedGroups) {
        for (JsonElement e : entries) {
            String id;
            JsonObject entry = null;
            if (e.isJsonPrimitive()) id = e.getAsString();
            else {
                entry = e.getAsJsonObject();
                id = requiredId(entry);
                if (!raw.containsKey(id) && embeddedGroups) {
                    raw.put(id, entry);
                    types.put(id, "group");
                }
            }
            if (!raw.containsKey(id))
                throw new IllegalArgumentException("Unknown outliner UUID: " + id);
            if (parents.containsKey(id))
                throw new IllegalArgumentException("Duplicate/cyclic outliner UUID: " + id);
            parents.put(id, parent);
            if (entry != null)
                hierarchy(array(entry, "children"), id, raw, types, parents, embeddedGroups);
        }
    }

    static String requiredId(JsonObject object) {
        String id = string(object, "uuid", "");
        if (id.isEmpty()) throw new IllegalArgumentException("Blockbench node has no UUID");
        return id;
    }

    /**
     * Structural copy compatible with the Gson version bundled with MITE.
     */
    public static JsonObject copy(JsonObject source) {
        JsonObject result = new JsonObject();
        for (var entry : source.entrySet())
            result.add(entry.getKey(), copyElement(entry.getValue()));
        return result;
    }

    private static JsonElement copyElement(JsonElement element) {
        if (element.isJsonObject()) return copy(element.getAsJsonObject());
        if (element.isJsonArray()) {
            JsonArray result = new JsonArray();
            for (JsonElement child : element.getAsJsonArray()) result.add(copyElement(child));
            return result;
        }
        return element;
    }

    static JsonArray array(JsonObject o, String field) {
        return o.has(field) ? o.getAsJsonArray(field) : new JsonArray();
    }

    static String string(JsonObject o, String field, String fallback) {
        return o.has(field) && !o.get(field).isJsonNull() ? o.get(field).getAsString() : fallback;
    }

    static Vector3 vector(JsonObject o, String field, Vector3 fallback) {
        if (!o.has(field)) return fallback;
        JsonArray v = o.getAsJsonArray(field);
        if (v.size() != 3) throw new IllegalArgumentException("Expected 3 components for " + field);
        return new Vector3(
                v.get(0).getAsDouble(), v.get(1).getAsDouble(), v.get(2).getAsDouble());
    }
}

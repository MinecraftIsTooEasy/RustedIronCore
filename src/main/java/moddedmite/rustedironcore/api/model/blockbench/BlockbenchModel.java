package moddedmite.rustedironcore.api.model.blockbench;

import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Shared project definition with immutable collection views and cached bind geometry.
 * Create separate players/rigs for independent clocks and effects; do not use a model as mutable
 * entity state.
 */
public final class BlockbenchModel {

    private final String formatVersion, modelFormat;
    private final Map<String, BlockbenchNode> nodes;
    private final List<BlockbenchTexture> textures;
    private final Map<String, BlockbenchAnimation> animations;
    private final JsonObject source;
    private final List<BlockbenchNode> hierarchy;
    private final Map<String, List<String>> children;
    private BlockbenchPose bindPose;
    private final Map<String, CachedGeometry> geometry = new HashMap<>();

    synchronized List<? extends BlockbenchPrimitive> cachedGeometry(
            String node, Object source, Supplier<List<? extends BlockbenchPrimitive>> bake) {
        CachedGeometry cached = geometry.get(node);
        if (cached == null || cached.source != source) {
            cached = new CachedGeometry(source, List.copyOf(bake.get()));
            geometry.put(node, cached);
        }
        return cached.primitives;
    }

    private record CachedGeometry(Object source, List<? extends BlockbenchPrimitive> primitives) {
    }

    BlockbenchModel(
            String version,
            String format,
            Map<String, BlockbenchNode> nodes,
            List<BlockbenchTexture> textures,
            Map<String, BlockbenchAnimation> animations,
            JsonObject source) {
        this.formatVersion = version;
        this.modelFormat = format;
        this.nodes = Collections.unmodifiableMap(new LinkedHashMap<>(nodes));
        this.textures = List.copyOf(textures);
        this.animations = Map.copyOf(animations);
        this.source = BlockbenchModelLoader.copy(source);
        List<BlockbenchNode> hierarchy = new ArrayList<>();
        Set<String> added = new HashSet<>();
        Map<String, List<String>> children = new HashMap<>();
        for (BlockbenchNode node : this.nodes.values()) {
            addHierarchy(node, added, hierarchy);
            if (node.parent() != null)
                children.computeIfAbsent(node.parent(), ignored -> new ArrayList<>()).add(node.id());
        }
        this.hierarchy = List.copyOf(hierarchy);
        children.replaceAll((parent, nodesBelow) -> List.copyOf(nodesBelow));
        this.children = Map.copyOf(children);
    }

    private void addHierarchy(BlockbenchNode node, Set<String> added, List<BlockbenchNode> hierarchy) {
        if (added.contains(node.id())) return;
        if (node.parent() != null) addHierarchy(this.nodes.get(node.parent()), added, hierarchy);
        added.add(node.id());
        hierarchy.add(node);
    }

    List<BlockbenchNode> hierarchy() {
        return this.hierarchy;
    }

    List<String> children(String nodeId) {
        return this.children.getOrDefault(nodeId, List.of());
    }

    public String formatVersion() {
        return formatVersion;
    }

    public String modelFormat() {
        return modelFormat;
    }

    /**
     * Returns nodes keyed by project UUID, including non-rendered groups and locators.
     */
    public Map<String, BlockbenchNode> nodes() {
        return nodes;
    }

    public List<BlockbenchTexture> textures() {
        return textures;
    }

    /**
     * Returns animation clips keyed by their project animation names.
     */
    public Map<String, BlockbenchAnimation> animations() {
        return animations;
    }

    /**
     * Returns a defensive copy; edits to it do not alter this model.
     */
    public JsonObject data() {
        return BlockbenchModelLoader.copy(source);
    }

    /**
     * Returns the cached unanimated pose in Blockbench pixel coordinates.
     */
    public synchronized BlockbenchPose bindPose() {
        if (bindPose == null)
            bindPose =
                    BlockbenchPose.evaluate(this, null, 0, BlockbenchExpressionEvaluator.NUMBERS);
        return bindPose;
    }
}

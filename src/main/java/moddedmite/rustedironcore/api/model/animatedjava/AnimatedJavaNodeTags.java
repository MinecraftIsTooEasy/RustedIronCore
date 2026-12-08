package moddedmite.rustedironcore.api.model.animatedjava;

import com.google.gson.JsonObject;

import moddedmite.rustedironcore.api.model.blockbench.BlockbenchModel;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/**
 * Upstream getNodeTags for runtime locator/interaction entities, including ancestor selectors.
 */
public final class AnimatedJavaNodeTags {

    public static Set<String> forNode(
            BlockbenchModel model, BlockbenchNode node, JsonObject settings) {
        String name = storageName(node.name()),
                kind = node.isInteraction() ? "interaction" : "locator";
        String project =
                settings.has("blueprint_id")
                        ? settings.get("blueprint_id")
                        .getAsString()
                        .replace(':', '.')
                        .replace('/', '.')
                        : null;
        Set<String> tags =
                new TreeSet<>(
                        List.of(
                                "aj.global.entity",
                                "aj.global.node",
                                "aj.global.node." + name,
                                "aj.global." + kind));
        if (project != null)
            tags.addAll(
                    List.of(
                            project + ".entity",
                            project + ".node",
                            project + ".node." + name,
                            project + "." + kind,
                            project + "." + kind + "." + name));
        if (settings.has("custom_rig_entity_tags"))
            for (String tag : settings.get("custom_rig_entity_tags").getAsString().split(","))
                if (!tag.isBlank()) tags.add(tag.strip());
        List<String> ancestors = new ArrayList<>();
        for (BlockbenchNode parent = model.nodes().get(node.parent());
             parent != null;
             parent = model.nodes().get(parent.parent()))
            ancestors.add(storageName(parent.name()));
        if (ancestors.isEmpty()) {
            tags.add("aj.global.root.child");
            tags.add("aj.global.root.child." + kind);
        } else {
            String first = ancestors.get(0);
            tags.add("aj.global.bone." + first + ".child");
            tags.add("aj.global.bone." + first + ".child." + kind);
            if (project != null) {
                tags.add(project + ".bone." + first + ".child");
                tags.add(project + ".bone." + first + ".child." + kind);
            }
        }
        for (String ancestor : ancestors)
            for (String prefix :
                    project == null ? List.of("aj.global") : List.of("aj.global", project)) {
                // Preserve upstream's published spelling, which existing selectors already use.
                tags.add(prefix + ".bone." + ancestor + ".decendant");
                tags.add(prefix + ".bone." + ancestor + ".decendant." + kind);
                tags.add(prefix + ".bone." + ancestor + ".tree");
            }
        return Set.copyOf(tags);
    }

    private static String storageName(String name) {
        return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]+", "_");
    }
}

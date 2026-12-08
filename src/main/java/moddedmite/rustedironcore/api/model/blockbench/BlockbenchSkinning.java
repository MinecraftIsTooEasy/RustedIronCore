package moddedmite.rustedironcore.api.model.blockbench;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Armature.calculateVertexDeformation: inverse bind matrices and normalized four-bone skinning.
 */
public final class BlockbenchSkinning {

    public static Map<String, BlockbenchVector> deform(
            BlockbenchModel model,
            BlockbenchPose pose,
            BlockbenchNode mesh,
            Map<String, BlockbenchVector> vertices) {
        Map<String, BlockbenchMatrix> transforms = transforms(model, pose, mesh, vertices.keySet());
        Map<String, BlockbenchVector> result = new LinkedHashMap<>();
        for (var entry : vertices.entrySet())
            result.put(
                    entry.getKey(),
                    transforms
                            .getOrDefault(entry.getKey(), BlockbenchMatrix.IDENTITY)
                            .transform(entry.getValue()));
        return result;
    }

    static Map<String, BlockbenchMatrix> transforms(
            BlockbenchModel model,
            BlockbenchPose pose,
            BlockbenchNode mesh,
            Collection<String> vertices) {
        BlockbenchNode armature = model.nodes().get(mesh.parent());
        if (armature == null || !armature.type().equals("armature")) return Map.of();
        BlockbenchPose bindPose = model.bindPose();
        BlockbenchMatrix inverseArmature = pose.objectMatrix(armature).inverse();
        BlockbenchMatrix bindMatrix = inverseArmature.multiply(pose.objectMatrix(mesh));
        BlockbenchMatrix inverseBind = bindMatrix.inverse();
        BlockbenchMatrix restArmature = bindPose.objectMatrix(armature).inverse();
        List<BlockbenchNode> bones = new ArrayList<>();
        collect(model, armature.id(), bones);
        Map<String, BlockbenchMatrix> matrices = new HashMap<>();
        for (BlockbenchNode bone : bones)
            matrices.put(
                    bone.id(),
                    inverseArmature
                            .multiply(pose.objectMatrix(bone))
                            .multiply(
                                    restArmature.multiply(bindPose.objectMatrix(bone)).inverse()));
        Map<String, BlockbenchMatrix> result = new LinkedHashMap<>();
        for (String vertex : vertices) {
            Map<String, Double> weights = new HashMap<>();
            List<BlockbenchNode> affecting = new ArrayList<>();
            for (BlockbenchNode bone : bones) {
                var data = bone.source();
                if (!data.has("vertex_weights")) continue;
                var all = data.getAsJsonObject("vertex_weights");
                String key = mesh.id().substring(0, Math.min(6, mesh.id().length())) + ":" + vertex;
                double weight =
                        all.has(key)
                                ? all.get(key).getAsDouble()
                                : all.has(vertex) ? all.get(vertex).getAsDouble() : 0;
                if (weight != 0) {
                    weights.put(bone.id(), weight);
                    affecting.add(bone);
                }
            }
            // Preserve upstream's order, including its ascending sort when more than four bones
            // affect a vertex.
            if (affecting.size() > 4)
                affecting.sort(Comparator.comparingDouble(bone -> weights.get(bone.id())));
            affecting = affecting.subList(0, Math.min(4, affecting.size()));
            double total =
                    affecting.stream().mapToDouble(bone -> Math.abs(weights.get(bone.id()))).sum();
            if (total == 0) {
                continue;
            }
            double[] weighted = new double[16];
            for (BlockbenchNode bone : affecting) {
                double[] matrix = matrices.get(bone.id()).values();
                for (int i = 0; i < 16; i++)
                    weighted[i] += matrix[i] * weights.get(bone.id()) / total;
            }
            result.put(
                    vertex,
                    inverseBind.multiply(BlockbenchMatrix.of(weighted)).multiply(bindMatrix));
        }
        return result;
    }

    private static void collect(BlockbenchModel model, String parent, List<BlockbenchNode> result) {
        for (BlockbenchNode node : model.nodes().values())
            if (parent.equals(node.parent()) && node.type().equals("armature_bone")) {
                result.add(node);
                collect(model, node.id(), result);
            }
    }
}

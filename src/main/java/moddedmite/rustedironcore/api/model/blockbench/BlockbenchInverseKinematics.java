package moddedmite.rustedironcore.api.model.blockbench;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Blockbench NullObjectAnimator and fabrik.ts, in Blockbench pixel coordinates.
 */
public final class BlockbenchInverseKinematics {

    static void apply(BlockbenchPoseBuilder pose, List<BlockbenchAnimationSample> layers) {
        List<BlockbenchNode> remaining =
                pose.hierarchy().stream()
                        .filter(
                                node ->
                                        node.type().equals("null_object")
                                                && node.source().has("ik_target"))
                        .filter(
                                node ->
                                        layers.stream()
                                                .anyMatch(
                                                        layer ->
                                                                layer.weight() != 0
                                                                        && pose.model
                                                                        .animations()
                                                                        .get(
                                                                                layer
                                                                                        .animation())
                                                                        .hasTrack(
                                                                                node.id())))
                        .collect(Collectors.toCollection(ArrayList::new));
        while (!remaining.isEmpty()) {
            BlockbenchNode next =
                    remaining.stream()
                            .filter(
                                    a ->
                                            remaining.stream()
                                                    .noneMatch(b -> dependsOn(pose.model, a, b)))
                            .findFirst()
                            .orElse(remaining.get(0));
            solve(pose, next);
            remaining.remove(next);
        }
    }

    private static boolean dependsOn(BlockbenchModel model, BlockbenchNode a, BlockbenchNode b) {
        if (a == b) return false;
        List<BlockbenchNode> chain = chain(model, b), aChain = chain(model, a);
        if (chain.isEmpty()) return false;
        List<BlockbenchNode> anchors = new ArrayList<>();
        anchors.add(a);
        BlockbenchNode pole =
                model.nodes().get(BlockbenchModelLoader.string(a.source(), "ik_pole", ""));
        if (pole != null) anchors.add(pole);
        if (!aChain.isEmpty()) anchors.add(aChain.get(0));
        return anchors.stream()
                .anyMatch(
                        anchor -> chain.stream().anyMatch(bone -> isChildOf(model, anchor, bone)));
    }

    private static boolean isChildOf(
            BlockbenchModel model, BlockbenchNode node, BlockbenchNode ancestor) {
        while (node.parent() != null) {
            node = model.nodes().get(node.parent());
            if (node == ancestor) return true;
        }
        return false;
    }

    private static List<BlockbenchNode> chain(BlockbenchModel model, BlockbenchNode controller) {
        BlockbenchNode target =
                model.nodes()
                        .get(BlockbenchModelLoader.string(controller.source(), "ik_target", ""));
        String sourceId = BlockbenchModelLoader.string(controller.source(), "ik_source", "");
        boolean explicit = !sourceId.isEmpty();
        BlockbenchNode source = model.nodes().get(explicit ? sourceId : controller.parent());
        if (target == null || source != null && !isChildOf(model, target, source)) return List.of();
        if (source == null && (explicit || controller.parent() != null)) return List.of();
        List<BlockbenchNode> reversed = new ArrayList<>();
        for (BlockbenchNode node = target;
             node != source;
             node = node.parent() == null ? null : model.nodes().get(node.parent())) {
            if (node == null) return List.of();
            reversed.add(node);
        }
        if (explicit) reversed.add(source);
        Collections.reverse(reversed);
        return reversed;
    }

    private static void solve(BlockbenchPoseBuilder pose, BlockbenchNode controller) {
        List<BlockbenchNode> chain = chain(pose.model, controller);
        if (chain.isEmpty()) return;
        BlockbenchNode target = chain.get(chain.size() - 1);
        BlockbenchVector destination = pose.position(controller);
        boolean lock =
                controller.source().has("lock_ik_target_rotation")
                        && controller.source().get("lock_ik_target_rotation").getAsBoolean()
                        && (target.type().equals("group") || target.type().equals("armature_bone"));
        BlockbenchQuaternion targetRotation = pose.matrix(target.id()).rotation();
        for (BlockbenchNode bone : chain)
            pose.setRotation(bone, BlockbenchQuaternion.fromEuler(bone.rotation()));
        List<BlockbenchNode> bones = new ArrayList<>();
        for (int i = 0; i < chain.size(); i++) {
            if (i == chain.size() - 1
                    || pose.position(chain.get(i))
                    .subtract(pose.position(chain.get(i + 1)))
                    .length()
                    > 1E-4) bones.add(chain.get(i));
        }
        if (bones.size() < 2) return;
        List<BlockbenchVector> positions = new ArrayList<>(), references = new ArrayList<>();
        for (int i = 0; i < bones.size(); i++) {
            BlockbenchNode bone = bones.get(i);
            positions.add(pose.position(bone));
            if (i < bones.size() - 1)
                references.add(
                        pose.parentMatrix(bone)
                                .inverseTransform(pose.position(bones.get(i + 1)))
                                .subtract(bone.origin().add(pose.transform(bone.id()).position()))
                                .normalize());
        }
        BlockbenchNode pole =
                pose.model
                        .nodes()
                        .get(BlockbenchModelLoader.string(controller.source(), "ik_pole", ""));
        fabrik(
                positions,
                destination,
                pole == null
                        ? null
                        : pose.position(pole).add(new BlockbenchVector(0.0017, 0, 0.0017)));
        for (int i = 0; i < bones.size() - 1; i++) {
            BlockbenchNode bone = bones.get(i);
            BlockbenchVector end =
                    pose.parentMatrix(bone)
                            .inverseTransform(positions.get(i + 1))
                            .subtract(bone.origin().add(pose.transform(bone.id()).position()))
                            .normalize();
            pose.setRotation(
                    bone,
                    BlockbenchQuaternion.fromUnitVectors(references.get(i), end)
                            .multiply(pose.transform(bone.id()).rotation()));
        }
        if (lock)
            pose.setRotation(
                    target,
                    pose.parentMatrix(target).rotation().inverse().multiply(targetRotation));
    }

    /**
     * Mutates the joint list, preserving segment lengths and upstream tolerance/iteration limits.
     */
    public static void fabrik(
            List<BlockbenchVector> bones, BlockbenchVector target, BlockbenchVector pole) {
        int n = bones.size();
        if (n < 2) return;
        BlockbenchVector base = bones.get(0);
        double[] lengths = new double[n - 1];
        double total = 0;
        for (int i = 0; i < n - 1; i++)
            total += lengths[i] = bones.get(i).subtract(bones.get(i + 1)).length();
        double distance = base.subtract(target).length();
        if (distance > total) {
            for (int i = 0; i < n - 1; i++)
                bones.set(
                        i + 1,
                        bones.get(i)
                                .lerp(target, lengths[i] / bones.get(i).subtract(target).length()));
        } else {
            if (pole != null && n > 2) preBend(bones, target, pole, lengths, total);
            for (int iteration = 0;
                 iteration < 100 && target.subtract(bones.get(n - 1)).length() > 0.001;
                 iteration++) {
                bones.set(n - 1, target);
                for (int i = n - 2; i >= 0; i--)
                    bones.set(i, interpolateLength(bones.get(i + 1), bones.get(i), lengths[i]));
                bones.set(0, base);
                for (int i = 0; i < n - 1; i++)
                    bones.set(i + 1, interpolateLength(bones.get(i), bones.get(i + 1), lengths[i]));
            }
        }
        if (pole == null || n <= 2 || distance >= total) return;
        BlockbenchVector axis = bones.get(n - 1).subtract(base).normalize();
        if (axis.dot(axis) < 1E-6) return;
        BlockbenchVector current =
                perpendicular(bones.get((n - 1) / 2).subtract(base), axis).normalize();
        BlockbenchVector wanted = perpendicular(pole.subtract(base), axis).normalize();
        if (current.dot(current) > 1E-4 && wanted.dot(wanted) > 1E-4) {
            BlockbenchQuaternion rotation = BlockbenchQuaternion.fromUnitVectors(current, wanted);
            for (int i = 1; i < n - 1; i++)
                bones.set(i, base.add(rotation.transform(bones.get(i).subtract(base))));
        }
    }

    private static BlockbenchVector interpolateLength(
            BlockbenchVector a, BlockbenchVector b, double length) {
        double distance = a.subtract(b).length();
        return a.lerp(b, length / (distance == 0 ? 0.0001 : distance));
    }

    private static BlockbenchVector perpendicular(BlockbenchVector vector, BlockbenchVector axis) {
        return vector.subtract(axis.multiply(vector.dot(axis)));
    }

    private static void preBend(
            List<BlockbenchVector> bones,
            BlockbenchVector target,
            BlockbenchVector pole,
            double[] lengths,
            double total) {
        BlockbenchVector root = bones.get(0), axis = target.subtract(root).normalize();
        if (axis.dot(axis) < 0.5) return;
        double max = 0;
        for (int i = 1; i < bones.size() - 1; i++)
            max = Math.max(max, perpendicular(bones.get(i).subtract(root), axis).length());
        if (max > total * 0.05) return;
        BlockbenchVector bend = perpendicular(pole.subtract(root), axis);
        if (bend.dot(bend) < 1E-8) return;
        bend = bend.normalize();
        for (int i = 1; i < bones.size() - 1; i++)
            bones.set(
                    i,
                    bones.get(i).add(bend.multiply(Math.min(lengths[i - 1], lengths[i]) * 0.25)));
    }
}

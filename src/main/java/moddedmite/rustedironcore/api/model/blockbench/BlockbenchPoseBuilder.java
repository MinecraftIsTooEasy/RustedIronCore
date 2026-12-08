package moddedmite.rustedironcore.api.model.blockbench;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class BlockbenchPoseBuilder {

    final BlockbenchModel model;
    private final Map<String, BlockbenchTransform> transforms = new HashMap<>();
    private final Map<String, BlockbenchMatrix> matrices = new HashMap<>();
    private final List<BlockbenchNode> hierarchy = new ArrayList<>();

    BlockbenchPoseBuilder(BlockbenchModel model) {
        this.model = model;
        for (BlockbenchNode node : model.nodes().values()) {
            transforms.put(
                    node.id(),
                    new BlockbenchTransform(
                            BlockbenchVector.ZERO,
                            BlockbenchQuaternion.fromEuler(node.rotation()),
                            node.restScale(),
                            false));
            addHierarchy(node);
        }
    }

    private void addHierarchy(BlockbenchNode node) {
        if (hierarchy.contains(node)) return;
        if (node.parent() != null) addHierarchy(model.nodes().get(node.parent()));
        hierarchy.add(node);
    }

    List<BlockbenchNode> hierarchy() {
        return hierarchy;
    }

    BlockbenchTransform transform(String id) {
        return transforms.get(id);
    }

    void set(String id, BlockbenchTransform transform) {
        transforms.put(id, transform);
        matrices.clear();
    }

    void setRotation(BlockbenchNode node, BlockbenchQuaternion rotation) {
        BlockbenchTransform old = transform(node.id());
        set(node.id(), new BlockbenchTransform(old.position(), rotation, old.scale(), false));
    }

    BlockbenchMatrix parentMatrix(BlockbenchNode node) {
        if (node.parent() == null) return BlockbenchMatrix.IDENTITY;
        BlockbenchNode parent = model.nodes().get(node.parent());
        return node.type().equals("armature_bone") || node.type().equals("armature")
                ? objectMatrix(parent)
                : matrix(node.parent());
    }

    BlockbenchMatrix objectMatrix(BlockbenchNode node) {
        return matrix(node.id())
                .multiply(
                        BlockbenchMatrix.transform(
                                BlockbenchVector.ZERO,
                                node.origin(),
                                BlockbenchQuaternion.IDENTITY,
                                BlockbenchVector.ONE));
    }

    BlockbenchMatrix matrix(String id) {
        BlockbenchMatrix matrix = matrices.get(id);
        if (matrix != null) return matrix;
        BlockbenchNode node = model.nodes().get(id);
        BlockbenchTransform t = transforms.get(id);
        BlockbenchMatrix parent = parentMatrix(node);
        BlockbenchQuaternion rotation =
                node.isInteraction()
                        ? BlockbenchQuaternion.fromEuler(parent.rotation().toEuler().multiply(-1))
                        : t.rotation();
        matrix =
                parent.multiply(
                        BlockbenchMatrix.transform(
                                node.origin(), t.position(), rotation, t.scale()));
        matrices.put(id, matrix);
        return matrix;
    }

    BlockbenchVector position(BlockbenchNode node) {
        return matrix(node.id()).transform(node.origin());
    }

    BlockbenchPose build() {
        Map<String, Boolean> visible = new HashMap<>();
        for (BlockbenchNode node : hierarchy) {
            matrix(node.id());
            visible.put(
                    node.id(),
                    node.visible() && (node.parent() == null || visible.get(node.parent())));
        }
        return new BlockbenchPose(matrices, visible);
    }
}

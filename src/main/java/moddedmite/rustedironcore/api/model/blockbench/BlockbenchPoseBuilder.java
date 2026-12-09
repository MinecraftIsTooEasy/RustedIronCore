package moddedmite.rustedironcore.api.model.blockbench;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class BlockbenchPoseBuilder {

    final BlockbenchModel model;
    private final Map<String, BlockbenchTransform> transforms = new HashMap<>();
    private final Map<String, BlockbenchMatrix> matrices = new HashMap<>();
    private final Map<String, BlockbenchMatrix> localMatrices = new HashMap<>();

    BlockbenchPoseBuilder(BlockbenchModel model) {
        this.model = model;
        for (BlockbenchNode node : model.nodes().values()) {
            transforms.put(node.id(), node.restTransform());
        }
    }

    List<BlockbenchNode> hierarchy() {
        return this.model.hierarchy();
    }

    BlockbenchTransform transform(String id) {
        return transforms.get(id);
    }

    void set(String id, BlockbenchTransform transform) {
        if (transform.equals(this.transforms.get(id))) return;
        transforms.put(id, transform);
        invalidate(id);
    }

    private void invalidate(String id) {
        if (this.matrices.remove(id) == null) return;
        for (String child : this.model.children(id)) invalidate(child);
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
        BlockbenchMatrix local = BlockbenchMatrix.transform(
                node.origin(), t.position(), rotation, t.scale());
        matrix = parent.multiply(local);
        if (node.parent() != null && (node.type().equals("armature") || node.type().equals("armature_bone")))
            local = BlockbenchMatrix.transform(BlockbenchVector.ZERO,
                    this.model.nodes().get(node.parent()).origin(),
                    BlockbenchQuaternion.IDENTITY, BlockbenchVector.ONE).multiply(local);
        this.localMatrices.put(id, local);
        matrices.put(id, matrix);
        return matrix;
    }

    BlockbenchVector position(BlockbenchNode node) {
        return matrix(node.id()).transform(node.origin());
    }

    BlockbenchPose build() {
        Map<String, Boolean> visible = new HashMap<>();
        for (BlockbenchNode node : hierarchy()) {
            matrix(node.id());
            visible.put(
                    node.id(),
                    node.visible() && (node.parent() == null || visible.get(node.parent())));
        }
        return new BlockbenchPose(matrices, visible, this.localMatrices);
    }
}

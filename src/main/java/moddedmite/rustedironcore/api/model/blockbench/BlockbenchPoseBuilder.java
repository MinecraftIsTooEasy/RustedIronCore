package moddedmite.rustedironcore.api.model.blockbench;

import moddedmite.rustedironcore.api.math.Matrix4;
import moddedmite.rustedironcore.api.math.Quaternion;
import moddedmite.rustedironcore.api.math.Vector3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class BlockbenchPoseBuilder {

    final BlockbenchModel model;
    private final Map<String, BlockbenchTransform> transforms = new HashMap<>();
    private final Map<String, Matrix4> matrices = new HashMap<>();
    private final Map<String, Matrix4> localMatrices = new HashMap<>();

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

    void setRotation(BlockbenchNode node, Quaternion rotation) {
        BlockbenchTransform old = transform(node.id());
        set(node.id(), new BlockbenchTransform(old.position(), rotation, old.scale(), false));
    }

    Matrix4 parentMatrix(BlockbenchNode node) {
        if (node.parent() == null) return Matrix4.IDENTITY;
        BlockbenchNode parent = model.nodes().get(node.parent());
        return node.type().equals("armature_bone") || node.type().equals("armature")
                ? objectMatrix(parent)
                : matrix(node.parent());
    }

    Matrix4 objectMatrix(BlockbenchNode node) {
        return matrix(node.id())
                .multiply(
                        Matrix4.transform(
                                Vector3.ZERO,
                                node.origin(),
                                Quaternion.IDENTITY,
                                Vector3.ONE));
    }

    Matrix4 matrix(String id) {
        Matrix4 matrix = matrices.get(id);
        if (matrix != null) return matrix;
        BlockbenchNode node = model.nodes().get(id);
        BlockbenchTransform t = transforms.get(id);
        Matrix4 parent = parentMatrix(node);
        Quaternion rotation =
                node.isInteraction()
                        ? Quaternion.fromEuler(parent.rotation().toEuler().multiply(-1))
                        : t.rotation();
        Matrix4 local = Matrix4.transform(
                node.origin(), t.position(), rotation, t.scale());
        matrix = parent.multiply(local);
        if (node.parent() != null && (node.type().equals("armature") || node.type().equals("armature_bone")))
            local = Matrix4.transform(Vector3.ZERO,
                    this.model.nodes().get(node.parent()).origin(),
                    Quaternion.IDENTITY, Vector3.ONE).multiply(local);
        this.localMatrices.put(id, local);
        matrices.put(id, matrix);
        return matrix;
    }

    Vector3 position(BlockbenchNode node) {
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

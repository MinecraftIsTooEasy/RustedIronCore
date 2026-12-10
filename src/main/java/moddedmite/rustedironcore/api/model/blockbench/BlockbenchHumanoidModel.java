package moddedmite.rustedironcore.api.model.blockbench;

import moddedmite.rustedironcore.api.math.Matrix4;
import moddedmite.rustedironcore.api.math.Quaternion;
import moddedmite.rustedironcore.api.math.Vector3;

import moddedmite.rustedironcore.api.model.equipment.EquipmentSlot;
import moddedmite.rustedironcore.api.model.equipment.HumanoidPart;
import moddedmite.rustedironcore.api.model.equipment.HumanoidPose;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.ModelBiped;

import java.util.HashMap;
import java.util.Map;

/**
 * Binds a BB Java humanoid rig to the actual native model parts (copyPropertiesTo semantics).
 * Only render-thread sampling reads native mutable models. Nested bound joints copy independent
 * native part poses; unbound descendants inherit the nearest bound joint and their own animation.
 */
@Environment(EnvType.CLIENT)
public final class BlockbenchHumanoidModel {

    private static final Vector3 FLIP = new Vector3(-1, -1, 1);
    private static final Matrix4 BASIS = Matrix4.transform(
            Vector3.ZERO, new Vector3(0, 24, 0), Quaternion.IDENTITY, FLIP);
    private static final Matrix4 AXES = Matrix4.transform(
            Vector3.ZERO, Vector3.ZERO, Quaternion.IDENTITY, FLIP);
    private static final Matrix4 INVERSE_BASIS = BASIS.inverse();

    private final BlockbenchModel model;
    private final Map<String, HumanoidPart> bindings = new HashMap<>();
    private final Map<String, HumanoidPart> owners = new HashMap<>();

    /**
     * Validates the explicit joint mappings without issuing GL calls.
     * @param model shared loaded model; non-null
     * @param bindings explicit UUID/unique-name to humanoid part mappings; non-empty
     * @throws IllegalArgumentException for missing/ambiguous bones or unbound rendered geometry
     */
    public BlockbenchHumanoidModel(BlockbenchModel model, Map<String, HumanoidPart> bindings) {
        this.model = model;
        if (bindings.isEmpty()) throw new IllegalArgumentException("Wearable geometry requires explicit bone bindings");
        bindings.forEach((name, part) -> {
            BlockbenchNode node = model.nodes().get(name);
            if (node == null) {
                for (BlockbenchNode candidate : model.nodes().values()) {
                    if (!candidate.name().equals(name)) continue;
                    if (node != null) throw new IllegalArgumentException("Ambiguous equipment bone: " + name);
                    node = candidate;
                }
            }
            if (node == null) throw new IllegalArgumentException("Unknown equipment bone: " + name);
            if (this.bindings.put(node.id(), part) != null)
                throw new IllegalArgumentException("Duplicate equipment bone: " + name);
        });
        for (BlockbenchNode node : model.hierarchy()) {
            HumanoidPart owner = this.bindings.get(node.id());
            if (owner == null) owner = this.owners.get(node.parent());
            if (owner != null) this.owners.put(node.id(), owner);
            else if (!switch (node.type()) {
                case "group", "armature", "armature_bone", "locator", "null_object", "bounding_box" -> true;
                default -> node.isInteraction();
            }) throw new IllegalArgumentException("Equipment geometry has no bound joint: " + node.name());
        }
    }

    /**
     * Copies native pivots/ZYX rotations/offsets and age scaling, preserving authored local animation.
     * Walk, swing, sneak, bow, riding and other-mod pose changes come from the parent model itself.
     * @param animation evaluated pose belonging to this resource; non-null
     * @param parent already animated native parent model; non-null
     * @param slot selected armor piece, or null for a body attachment
     * @return independent immutable pose with slot visibility; never null
     */
    public BlockbenchPose pose(BlockbenchPose animation, ModelBiped parent, EquipmentSlot slot) {
        return pose(animation, HumanoidPose.fromModel(parent), slot);
    }

    /**
     * Attaches local animation to a final captured pose, preserving its root and external matrices.
     * No GL calls, animation advancement or extra age scaling are performed.
     * @param animation local animation for this resource; non-null
     * @param parent complete final joint snapshot in native pixels; non-null
     * @param slot armor mask, or null for all attachment parts
     * @return independent immutable equipped pose; never null
     */
    public BlockbenchPose pose(BlockbenchPose animation, HumanoidPose parent, EquipmentSlot slot) {
        Map<String, Matrix4> matrices = new HashMap<>();
        Map<String, Matrix4> localMatrices = new HashMap<>();
        Map<String, Boolean> visibility = new HashMap<>();
        for (BlockbenchNode node : this.model.hierarchy()) {
            Matrix4 local = animation.localMatrix(node.id());
            HumanoidPart binding = this.bindings.get(node.id());
            Matrix4 matrix;
            if (binding != null) {
                matrix = INVERSE_BASIS.multiply(parent.parts().get(binding)).multiply(AXES)
                        .multiply(Matrix4.transform(Vector3.ZERO, node.origin().multiply(-1),
                                Quaternion.IDENTITY, Vector3.ONE)).multiply(local);
            } else matrix = (node.parent() == null ? Matrix4.IDENTITY : matrices.get(node.parent())).multiply(local);
            matrices.put(node.id(), matrix);
            localMatrices.put(node.id(), local);
            HumanoidPart owner = this.owners.get(node.id());
            visibility.put(node.id(), animation.isVisible(node.id())
                    && (owner == null || owner.isVisible(slot)));
        }
        return new BlockbenchPose(matrices, visibility, localMatrices);
    }

    /**
     * Computes native ModelPart.translateAndRotate in pixels, including MITE offset fields and
     * AgeableListModel head/body transforms. Uses current joints, never recomputes animation.
     * @param model sampled native parent
     * @param part humanoid joint
     * @return model-space matrix in native pixel coordinates; never null
     */
    public static Matrix4 partMatrix(ModelBiped model, HumanoidPart part) {
        return HumanoidPose.partMatrix(model, part);
    }
}

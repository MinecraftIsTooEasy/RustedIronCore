package moddedmite.rustedironcore.api.model.blockbench;

import moddedmite.rustedironcore.api.model.equipment.EquipmentSlot;
import moddedmite.rustedironcore.api.model.equipment.HumanoidPart;
import moddedmite.rustedironcore.api.model.equipment.HumanoidPose;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.ModelBiped;
import net.minecraft.ModelRenderer;

import java.util.HashMap;
import java.util.Map;

/**
 * Binds a BB Java humanoid rig to the actual native model parts (copyPropertiesTo semantics).
 * Only render-thread sampling reads native mutable models. Nested bound joints copy independent
 * native part poses; unbound descendants inherit the nearest bound joint and their own animation.
 */
@Environment(EnvType.CLIENT)
public final class BlockbenchHumanoidModel {

    private static final BlockbenchVector FLIP = new BlockbenchVector(-1, -1, 1);
    private static final BlockbenchMatrix BASIS = BlockbenchMatrix.transform(
            BlockbenchVector.ZERO, new BlockbenchVector(0, 24, 0), BlockbenchQuaternion.IDENTITY, FLIP);
    private static final BlockbenchMatrix AXES = BlockbenchMatrix.transform(
            BlockbenchVector.ZERO, BlockbenchVector.ZERO, BlockbenchQuaternion.IDENTITY, FLIP);
    private static final BlockbenchMatrix INVERSE_BASIS = BASIS.inverse();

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
        Map<String, BlockbenchMatrix> matrices = new HashMap<>();
        Map<String, BlockbenchMatrix> localMatrices = new HashMap<>();
        Map<String, Boolean> visibility = new HashMap<>();
        for (BlockbenchNode node : this.model.hierarchy()) {
            BlockbenchMatrix local = animation.localMatrix(node.id());
            HumanoidPart binding = this.bindings.get(node.id());
            BlockbenchMatrix matrix;
            if (binding != null) {
                matrix = INVERSE_BASIS.multiply(parent.parts().get(binding)).multiply(AXES)
                        .multiply(BlockbenchMatrix.transform(BlockbenchVector.ZERO, node.origin().multiply(-1),
                                BlockbenchQuaternion.IDENTITY, BlockbenchVector.ONE)).multiply(local);
            } else matrix = (node.parent() == null ? BlockbenchMatrix.IDENTITY : matrices.get(node.parent())).multiply(local);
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
    public static BlockbenchMatrix partMatrix(ModelBiped model, HumanoidPart part) {
        ModelRenderer joint = part.getPart(model);
        BlockbenchMatrix matrix = BlockbenchMatrix.transform(
                BlockbenchVector.ZERO,
                new BlockbenchVector(joint.rotationPointX + joint.offsetX * 16,
                        joint.rotationPointY + joint.offsetY * 16, joint.rotationPointZ + joint.offsetZ * 16),
                BlockbenchQuaternion.fromEuler(new BlockbenchVector(
                        Math.toDegrees(joint.rotateAngleX), Math.toDegrees(joint.rotateAngleY),
                        Math.toDegrees(joint.rotateAngleZ))), BlockbenchVector.ONE);
        if (!model.isChild) return matrix;
        boolean head = part == HumanoidPart.HEAD;
        double scale = head ? 0.75 : 0.5;
        return BlockbenchMatrix.transform(BlockbenchVector.ZERO, BlockbenchVector.ZERO,
                        BlockbenchQuaternion.IDENTITY, new BlockbenchVector(scale, scale, scale))
                .multiply(BlockbenchMatrix.transform(BlockbenchVector.ZERO,
                        new BlockbenchVector(0, head ? 16 : 24, 0),
                        BlockbenchQuaternion.IDENTITY, BlockbenchVector.ONE)).multiply(matrix);
    }
}

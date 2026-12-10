package moddedmite.rustedironcore.api.model.equipment;

import moddedmite.rustedironcore.api.math.Matrix4;
import moddedmite.rustedironcore.api.math.Quaternion;
import moddedmite.rustedironcore.api.math.Vector3;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.ModelBiped;
import net.minecraft.ModelRenderer;

import java.util.EnumMap;
import java.util.Map;

/**
 * Immutable final humanoid joint transforms, including root, age scaling and external animation.
 * Matrices map joint-local native pixels to native model-space pixels (X right, Y down).
 * Each contribution is already included once; do not append another child or animation transform.
 * Snapshots contain no entity/model references and may be read without a GL context.
 * Matrices use the format-independent {@link Matrix4} math type; native pose calculation does not
 * load model files or depend on the Blockbench adapter.
 *
 * @param parts complete map of the seven humanoid parts; copied, non-null
 */
@Environment(EnvType.CLIENT)
public record HumanoidPose(Map<HumanoidPart, Matrix4> parts) {

    /**
     * Copies a complete joint snapshot without GL calls.
     * @param parts all seven final joint matrices; keys/values must be non-null
     * @throws IllegalArgumentException if any humanoid part is missing
     * @throws NullPointerException if the map or any key/value is null
     */
    public HumanoidPose {
        parts = Map.copyOf(parts);
        for (HumanoidPart part : HumanoidPart.values())
            if (!parts.containsKey(part)) throw new IllegalArgumentException("Missing humanoid joint: " + part);
    }

    /**
     * Reads the native field poses on the render thread, including native child transforms.
     * Temporary external rendering matrices require the live capture API instead.
     * @param model animated parent; non-null
     * @return independent native snapshot; never null
     * @throws NullPointerException if model is null
     */
    public static HumanoidPose fromModel(ModelBiped model) {
        Map<HumanoidPart, Matrix4> parts = new EnumMap<>(HumanoidPart.class);
        for (HumanoidPart part : HumanoidPart.values())
            parts.put(part, partMatrix(model, part));
        return new HumanoidPose(parts);
    }

    /**
     * Computes one native ModelPart.translateAndRotate matrix, including MITE offsets and native
     * child transforms. Reads current fields on the render thread without GL calls or model-file
     * loading; temporary external draw matrices require {@link EquipmentPoseCapture} instead.
     * @param model animated native parent; non-null
     * @param part native humanoid joint; non-null
     * @return independent matrix in native model-space pixels; never null
     * @throws NullPointerException if model or part is null
     */
    public static Matrix4 partMatrix(ModelBiped model, HumanoidPart part) {
        ModelRenderer joint = part.getPart(model);
        Matrix4 matrix = Matrix4.transform(
                Vector3.ZERO,
                new Vector3(joint.rotationPointX + joint.offsetX * 16,
                        joint.rotationPointY + joint.offsetY * 16, joint.rotationPointZ + joint.offsetZ * 16),
                Quaternion.fromEuler(new Vector3(
                        Math.toDegrees(joint.rotateAngleX), Math.toDegrees(joint.rotateAngleY),
                        Math.toDegrees(joint.rotateAngleZ))), Vector3.ONE);
        if (!model.isChild) return matrix;
        boolean head = part == HumanoidPart.HEAD;
        double scale = head ? 0.75 : 0.5;
        return Matrix4.transform(Vector3.ZERO, Vector3.ZERO,
                        Quaternion.IDENTITY, new Vector3(scale, scale, scale))
                .multiply(Matrix4.transform(Vector3.ZERO,
                        new Vector3(0, head ? 16 : 24, 0),
                        Quaternion.IDENTITY, Vector3.ONE)).multiply(matrix);
    }
}

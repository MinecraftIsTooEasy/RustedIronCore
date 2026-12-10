package moddedmite.rustedironcore.internal.client.render;

import moddedmite.rustedironcore.api.math.Matrix4;

import moddedmite.rustedironcore.api.model.equipment.HumanoidPart;
import moddedmite.rustedironcore.api.model.equipment.HumanoidPose;

import net.minecraft.ModelBiped;
import net.minecraft.ModelRenderer;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.DoubleBuffer;
import java.util.EnumMap;
import java.util.Map;

/** Render-scoped matrix capture; never retains entities or frame data across draws. */
public final class HumanoidPoseCapture implements AutoCloseable {

    private static HumanoidPoseCapture current;
    private final HumanoidPoseCapture previous;
    private final ModelBiped model;
    private final Matrix4 inverseRoot;
    private final DoubleBuffer buffer = BufferUtils.createDoubleBuffer(16);
    private final Map<HumanoidPart, Matrix4> parts = new EnumMap<>(HumanoidPart.class);

    public HumanoidPoseCapture(ModelBiped model) {
        this.model = model;
        this.previous = current;
        Matrix4 inverse;
        try {
            inverse = matrix().inverse();
        } catch (IllegalStateException singularRoot) {
            // A fully collapsed outer model has no relative transform; its equipment is collapsed too.
            inverse = null;
        }
        this.inverseRoot = inverse;
        current = this;
    }

    public static void record(ModelRenderer joint) {
        if (current != null) record(current.model, joint);
    }

    public static void record(ModelBiped model, ModelRenderer joint) {
        HumanoidPoseCapture capture = current;
        if (capture == null || capture.inverseRoot == null) return;
        for (HumanoidPart part : HumanoidPart.values()) {
            if (part.getPart(model) != joint || capture.parts.containsKey(part)) continue;
            double[] values = capture.inverseRoot.multiply(capture.matrix()).values();
            // Conjugate by pixels-to-blocks: S(16) * M * S(1/16).
            values[12] *= 16;
            values[13] *= 16;
            values[14] *= 16;
            capture.parts.put(part, Matrix4.of(values));
        }
    }

    public HumanoidPose pose() {
        Map<HumanoidPart, Matrix4> complete = new EnumMap<>(HumanoidPart.class);
        complete.putAll(HumanoidPose.fromModel(this.model).parts());
        complete.putAll(this.parts);
        return new HumanoidPose(complete);
    }

    private Matrix4 matrix() {
        this.buffer.clear();
        GL11.glGetDouble(GL11.GL_MODELVIEW_MATRIX, this.buffer);
        double[] values = new double[16];
        this.buffer.get(values);
        return Matrix4.of(values);
    }

    @Override
    public void close() {
        current = this.previous;
    }
}

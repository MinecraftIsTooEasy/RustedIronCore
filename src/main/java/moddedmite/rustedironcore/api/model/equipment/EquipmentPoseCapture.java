package moddedmite.rustedironcore.api.model.equipment;

import moddedmite.rustedironcore.internal.client.render.HumanoidPoseCapture;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.ModelBiped;
import net.minecraft.ModelRenderer;

/** Extension point for renderers that replace native humanoid part drawing. */
@Environment(EnvType.CLIENT)
public final class EquipmentPoseCapture {

    /**
     * Records a joint belonging to the current main humanoid model at its geometry boundary.
     * Use the two-argument overload when a replacement model supplies different joint objects.
     * Render thread and current model-view matrix required; calls outside capture do nothing.
     * @param joint actual current model part; non-null, unrelated parts are ignored
     */
    public static void recordPart(ModelRenderer joint) {
        HumanoidPoseCapture.record(joint);
    }

    /**
     * Records the current model-view matrix at the joint-local geometry boundary. Call after all
     * root, child, joint and external transforms, before drawing joint-local pixel geometry.
     * Only the current main-model render scope is sampled; calls elsewhere do nothing. Native
     * ModelRenderer rendering is captured automatically. Must run on the client render thread
     * with the actual model-view matrix selected; this method does not draw or change GL state.
     *
     * @param model actual humanoid supplying this joint; non-null
     * @param joint one of that model's seven humanoid parts; other parts are ignored
     */
    public static void recordPart(ModelBiped model, ModelRenderer joint) {
        HumanoidPoseCapture.record(model, joint);
    }
}

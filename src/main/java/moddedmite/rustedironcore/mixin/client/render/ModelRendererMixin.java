package moddedmite.rustedironcore.mixin.client.render;

import moddedmite.rustedironcore.internal.client.render.HumanoidPoseCapture;

import net.minecraft.ModelRenderer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Samples native and externally wrapped joints at their actual geometry boundary. */
@Mixin(ModelRenderer.class)
public abstract class ModelRendererMixin {

    @Inject(method = {"render", "renderWithRotation"}, at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glCallList(I)V"))
    private void captureEquipmentJoint(float scale, CallbackInfo ci) {
        HumanoidPoseCapture.record((ModelRenderer) (Object) this);
    }
}

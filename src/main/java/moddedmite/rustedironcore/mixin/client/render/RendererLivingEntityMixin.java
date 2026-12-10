package moddedmite.rustedironcore.mixin.client.render;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import moddedmite.rustedironcore.internal.client.render.EquipmentModelPipeline;
import moddedmite.rustedironcore.internal.client.render.HumanoidPoseCapture;
import moddedmite.rustedironcore.api.model.equipment.HumanoidPose;

import net.minecraft.Entity;
import net.minecraft.EntityLivingBase;
import net.minecraft.ModelBase;
import net.minecraft.ModelBiped;
import net.minecraft.RendererLivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Calls the layer once after native pose evaluation, inside the same model-space transform. */
@Mixin(RendererLivingEntity.class)
public abstract class RendererLivingEntityMixin {

    @Shadow
    protected ModelBase mainModel;

    @Unique
    private HumanoidPose ric$equipmentPose;

    @Inject(method = "doRenderLiving(Lnet/minecraft/EntityLivingBase;DDDFF)V", at = @At("HEAD"))
    private void clearEquipmentPose(EntityLivingBase entity, double x, double y, double z, float yaw, float partialTick, CallbackInfo ci) {
        this.ric$equipmentPose = null;
    }

    @WrapOperation(method = {"renderModel", "renderModelGlowing"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/ModelBase;render(Lnet/minecraft/Entity;FFFFFF)V"))
    private void captureEquipmentPose(ModelBase model, Entity entity, float limb, float amount, float age, float yaw, float pitch, float scale, Operation<Void> original) {
        if (!(model instanceof ModelBiped humanoid) || !(entity instanceof EntityLivingBase living)
                || !EquipmentModelPipeline.hasEquipment(living)) {
            original.call(model, entity, limb, amount, age, yaw, pitch, scale);
            return;
        }
        try (HumanoidPoseCapture capture = new HumanoidPoseCapture(humanoid)) {
            original.call(model, entity, limb, amount, age, yaw, pitch, scale);
            this.ric$equipmentPose = capture.pose();
        }
    }

    @WrapOperation(method = "doRenderLiving(Lnet/minecraft/EntityLivingBase;DDDFF)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/RendererLivingEntity;renderEquippedItems(Lnet/minecraft/EntityLivingBase;F)V"))
    private void renderEquipmentLayers(RendererLivingEntity renderer, EntityLivingBase entity, float partialTick, Operation<Void> original) {
        EquipmentModelPipeline.render(entity, this.mainModel, partialTick, this.ric$equipmentPose);
        original.call(renderer, entity, partialTick);
    }
}

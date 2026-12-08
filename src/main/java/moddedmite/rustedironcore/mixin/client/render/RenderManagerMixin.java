package moddedmite.rustedironcore.mixin.client.render;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import moddedmite.rustedironcore.api.model.TransparencyTarget;
import moddedmite.rustedironcore.internal.client.render.TransparencyPipeline;
import moddedmite.rustedironcore.internal.client.render.InteractionRenderer;
import moddedmite.rustedironcore.api.entity.Interaction;
import moddedmite.rustedironcore.mixin.accessor.RenderManagerAccessor;
import net.minecraft.Entity;
import net.minecraft.EntityItem;
import net.minecraft.Render;
import net.minecraft.RenderManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderManager.class)
public abstract class RenderManagerMixin {

    @Inject(method = "<init>", at = @At("RETURN"))
    private void registerInteractionRenderer(CallbackInfo ci) {
        InteractionRenderer renderer = new InteractionRenderer();
        renderer.setRenderManager((RenderManager) (Object) this);
        ((RenderManagerAccessor) this).ric$getEntityRenderMap().put(Interaction.class, renderer);
    }

    @WrapOperation(method = "renderEntityWithPosYaw(Lnet/minecraft/Entity;DDDFF)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/Render;doRender(Lnet/minecraft/Entity;DDDFF)V"))
    private void routeItemEntity(Render renderer, Entity entity, double x, double y, double z,
                                 float yaw, float partialTick, Operation<Void> original) {
        if (entity instanceof EntityItem)
            TransparencyPipeline.renderTo(TransparencyTarget.ITEM_ENTITY,
                    () -> original.call(renderer, entity, x, y, z, yaw, partialTick));
        else original.call(renderer, entity, x, y, z, yaw, partialTick);
    }
}

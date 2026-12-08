package moddedmite.rustedironcore.mixin.client.render;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import moddedmite.rustedironcore.internal.client.render.TransparencyPipeline;
import net.minecraft.EffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EffectRenderer.class)
public abstract class EffectRendererMixin {

    @WrapOperation(method = "renderParticles(Lnet/minecraft/Entity;F)V", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glBlendFunc(II)V", remap = false))
    private void accumulateParticleAlpha(int source, int destination, Operation<Void> original) {
        TransparencyPipeline.blendFunc(source, destination);
    }
}

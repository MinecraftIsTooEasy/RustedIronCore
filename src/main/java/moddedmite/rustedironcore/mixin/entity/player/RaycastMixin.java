package moddedmite.rustedironcore.mixin.entity.player;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import moddedmite.rustedironcore.api.entity.Interaction;
import net.minecraft.Entity;
import net.minecraft.EntityFireball;
import net.minecraft.EntityFishHook;
import net.minecraft.IProjectile;
import net.minecraft.Raycast;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Raycast.class)
public abstract class RaycastMixin {

    @WrapOperation(method = "performVsEntities()Lnet/minecraft/Raycast;", at = @At(value = "INVOKE", target = "Lnet/minecraft/Entity;cannotRaycastCollideWith(Lnet/minecraft/Entity;)Z"))
    private boolean skipProjectileInteraction(Entity originator, Entity target, Operation<Boolean> original) {
        return target instanceof Interaction && (originator instanceof IProjectile || originator instanceof EntityFireball
                || originator instanceof EntityFishHook) || original.call(originator, target);
    }
}

package moddedmite.rustedironcore.mixin.block.entity;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import moddedmite.rustedironcore.api.entity.Interaction;
import net.minecraft.Entity;
import net.minecraft.TileEntityPiston;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(TileEntityPiston.class)
public abstract class TileEntityPistonMixin {

    @WrapOperation(method = "updatePushedObjects(FF)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/Entity;moveEntity(DDD)V"))
    private void ignoreInteraction(Entity entity, double x, double y, double z, Operation<Void> original) {
        if (!(entity instanceof Interaction)) original.call(entity, x, y, z);
    }
}

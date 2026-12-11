package moddedmite.rustedironcore.mixin.fluid;

import moddedmite.rustedironcore.api.fluid.Fluids;
import moddedmite.rustedironcore.api.fluid.RegisteredFluid;
import net.minecraft.BlockFluid;
import net.minecraft.Material;
import net.minecraft.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockFluid.class)
abstract class BlockFluidMixin {
    @Inject(method = "tickRate", at = @At("HEAD"), cancellable = true)
    private void useRegisteredTickRate(World world, CallbackInfoReturnable<Integer> callback) {
        RegisteredFluid fluid = Fluids.find(((BlockFluid) (Object) this).blockMaterial);
        if (fluid != null) {
            callback.setReturnValue(fluid.tickRate());
        }
    }
}

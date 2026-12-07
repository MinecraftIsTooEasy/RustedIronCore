package moddedmite.rustedironcore.mixin.plant;

import moddedmite.rustedironcore.api.event.Handlers;
import net.minecraft.Block;
import net.minecraft.BlockPlant;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockPlant.class)
public abstract class BlockPlantMixin {

    @Inject(method = "isLegalOn", at = @At("RETURN"), cancellable = true)
    private void checkPlantSupport(int metadata, Block below, int belowMetadata, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(Handlers.Plant.canSustainPlant((Block) (Object) this,
                metadata, below, belowMetadata, cir.getReturnValueZ()));
    }

}

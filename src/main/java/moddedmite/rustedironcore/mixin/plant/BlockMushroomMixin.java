package moddedmite.rustedironcore.mixin.plant;

import moddedmite.rustedironcore.api.event.Handlers;
import moddedmite.rustedironcore.api.plant.SoilDefinition;
import net.minecraft.Block;
import net.minecraft.BlockMushroom;
import net.minecraft.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockMushroom.class)
public abstract class BlockMushroomMixin {

    @Inject(method = "isLegalOn", at = @At("RETURN"), cancellable = true)
    private void checkMushroomSupport(int metadata, Block below, int belowMetadata, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(Handlers.Plant.canSustainPlant((Block) (Object) this,
                metadata, below, belowMetadata, cir.getReturnValueZ()));
    }

    @Inject(method = "isLegalAt", at = @At("HEAD"), cancellable = true)
    private void checkMushroomHabitat(World world, int x, int y, int z, int metadata, CallbackInfoReturnable<Boolean> cir) {
        Block below = world.getBlock(x, y - 1, z);
        int belowMetadata = world.getBlockMetadata(x, y - 1, z);
        SoilDefinition soil = Handlers.Plant.getSoil(below);
        if (soil != null && soil.supportsMushroomsInDaylight(belowMetadata)) {
            cir.setReturnValue(Handlers.Plant.canSustainPlant((Block) (Object) this,
                    metadata, below, belowMetadata, false));
        }
    }
}

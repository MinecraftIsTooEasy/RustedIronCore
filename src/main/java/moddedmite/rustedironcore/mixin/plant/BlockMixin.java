package moddedmite.rustedironcore.mixin.plant;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import moddedmite.rustedironcore.api.event.Handlers;
import net.minecraft.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Block.class)
public abstract class BlockMixin {

    @ModifyExpressionValue(method = "canBePlacedOnBlock(ILnet/minecraft/Block;ID)Z", at = @At(value = "FIELD", target = "Lnet/minecraft/Block;tilledField:Lnet/minecraft/Block;"))
    private Block recognizeFarmlandSupport(Block original, int metadata, Block below, int belowMetadata, double height) {
        // Extend only the native farmland comparison, not the entire placement result.
        // isLegalOn still receives the real soil block and checks plant-specific support.
        return Handlers.Plant.isFarmland(below, belowMetadata) ? below : original;
    }
}

package moddedmite.rustedironcore.mixin.plant;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import moddedmite.rustedironcore.api.event.Handlers;
import net.minecraft.Block;
import net.minecraft.ItemHoe;
import net.minecraft.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemHoe.class)
public abstract class ItemHoeMixin {

    @WrapOperation(method = "tryTillSoil", at = @At(value = "INVOKE", target = "Lnet/minecraft/World;getBlock(III)Lnet/minecraft/Block;"))
    private static Block recognizeTillableSoil(World world, int x, int y, int z, Operation<Block> original) {
        Block block = original.call(world, x, y, z);
        return Handlers.Plant.getTilledBlock(world, x, y, z) != null ? Block.dirt : block;
    }

    @WrapOperation(method = "tryTillSoil", at = @At(value = "INVOKE", target = "Lnet/minecraft/World;setBlock(IIII)Z"))
    private static boolean tillRegisteredSoil(World world, int x, int y, int z, int id, Operation<Boolean> original) {
        Block tilled = Handlers.Plant.getTilledBlock(world, x, y, z);
        return original.call(world, x, y, z, id == Block.tilledField.blockID && tilled != null ? tilled.blockID : id);
    }
}

package moddedmite.rustedironcore.mixin.plant;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import moddedmite.rustedironcore.internal.plant.NativeSoilHooks;
import net.minecraft.BlockFarmland;
import net.minecraft.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockFarmland.class)
public abstract class BlockFarmlandMixin {

    @WrapOperation(method = "fertilize", at = @At(value = "INVOKE", target = "Lnet/minecraft/World;getBlockId(III)I"))
    private static int recognizeFarmland(World world, int x, int y, int z, Operation<Integer> original) {
        return NativeSoilHooks.farmlandId(world, x, y, z, original.call(world, x, y, z));
    }

    @WrapOperation(method = {"water", "fertilize", "setFertilized(Lnet/minecraft/World;IIIZ)V"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/World;getBlockMetadata(III)I"))
    private static int readFarmlandState(World world, int x, int y, int z, Operation<Integer> original) {
        return NativeSoilHooks.readMetadata(world, x, y, z, original.call(world, x, y, z));
    }

    @WrapOperation(method = {"water", "fertilize", "setFertilized(Lnet/minecraft/World;IIIZ)V"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/World;setBlockMetadataWithNotify(IIIII)Z"))
    private static boolean writeFarmlandState(World world, int x, int y, int z, int metadata, int flags, Operation<Boolean> original) {
        return original.call(world, x, y, z, NativeSoilHooks.writeMetadata(world, x, y, z, metadata), flags);
    }
}

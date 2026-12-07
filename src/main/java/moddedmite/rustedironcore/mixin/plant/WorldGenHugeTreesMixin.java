package moddedmite.rustedironcore.mixin.plant;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import moddedmite.rustedironcore.internal.plant.NativeSoilHooks;
import net.minecraft.World;
import net.minecraft.WorldGenHugeTrees;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(WorldGenHugeTrees.class)
public abstract class WorldGenHugeTreesMixin {

    @WrapOperation(method = "generate", at = @At(value = "INVOKE", target = "Lnet/minecraft/World;getBlockId(III)I"))
    private int recognizeTreeSoil(World world, int x, int y, int z, Operation<Integer> original) {
        return NativeSoilHooks.treeSoilId(world, x, y, z, original.call(world, x, y, z));
    }

    @WrapOperation(method = "generate", at = @At(value = "INVOKE", target = "Lnet/minecraft/World;setBlock(IIIIII)Z"))
    private boolean preserveTreeSoil(World world, int x, int y, int z, int id, int metadata, int flags, Operation<Boolean> original) {
        return !NativeSoilHooks.preserveTreeSoil(world, x, y, z, id)
                && original.call(world, x, y, z, id, metadata, flags);
    }

}

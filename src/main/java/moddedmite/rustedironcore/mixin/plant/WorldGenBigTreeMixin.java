package moddedmite.rustedironcore.mixin.plant;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import moddedmite.rustedironcore.internal.plant.NativeSoilHooks;
import net.minecraft.World;
import net.minecraft.WorldGenBigTree;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(WorldGenBigTree.class)
public abstract class WorldGenBigTreeMixin {

    @WrapOperation(method = "validTreeLocation", at = @At(value = "INVOKE", target = "Lnet/minecraft/World;getBlockId(III)I"))
    private int recognizeTreeSoil(World world, int x, int y, int z, Operation<Integer> original) {
        return NativeSoilHooks.treeSoilId(world, x, y, z, original.call(world, x, y, z));
    }

}

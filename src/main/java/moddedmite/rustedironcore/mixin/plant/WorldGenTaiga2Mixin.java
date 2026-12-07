package moddedmite.rustedironcore.mixin.plant;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import moddedmite.rustedironcore.internal.plant.NativeSoilHooks;
import net.minecraft.World;
import net.minecraft.WorldGenTaiga2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(WorldGenTaiga2.class)
public abstract class WorldGenTaiga2Mixin {

    @WrapOperation(method = "generate", at = @At(value = "INVOKE", target = "Lnet/minecraft/World;getBlockId(III)I"))
    private int recognizeTreeSoil(World world, int x, int y, int z, Operation<Integer> original) {
        return NativeSoilHooks.treeSoilId(world, x, y, z, original.call(world, x, y, z));
    }

}

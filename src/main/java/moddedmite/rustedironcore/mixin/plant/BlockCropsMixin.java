package moddedmite.rustedironcore.mixin.plant;

import moddedmite.rustedironcore.api.event.Handlers;
import net.minecraft.Block;
import net.minecraft.BlockCrops;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import moddedmite.rustedironcore.internal.plant.NativeSoilHooks;
import net.minecraft.World;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(BlockCrops.class)
public abstract class BlockCropsMixin {

    @Inject(method = "isLegalOn", at = @At("RETURN"), cancellable = true)
    private void checkPlantSupport(int metadata, Block below, int belowMetadata, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(Handlers.Plant.canSustainPlant((Block) (Object) this,
                metadata, below, belowMetadata, cir.getReturnValueZ()));
    }

    @WrapOperation(method = {"getGrowthRate", "updateTick"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/World;getBlockId(III)I"))
    private int recognizeFarmland(World world, int x, int y, int z, Operation<Integer> original) {
        int id = original.call(world, x, y, z);
        return NativeSoilHooks.farmlandId(world, x, y, z, id);
    }

    @WrapOperation(method = {"getGrowthRate", "updateTick"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/World;getBlockMetadata(III)I"))
    private int readFarmlandState(World world, int x, int y, int z, Operation<Integer> original) {
        return NativeSoilHooks.readMetadata(world, x, y, z, original.call(world, x, y, z));
    }

    @WrapOperation(method = "updateTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/World;setBlockMetadataWithNotify(IIIII)Z"))
    private boolean writeFarmlandState(World world, int x, int y, int z, int metadata, int flags, Operation<Boolean> original) {
        return original.call(world, x, y, z, NativeSoilHooks.writeMetadata(world, x, y, z, metadata), flags);
    }

    @ModifyConstant(method = "getGrowthRate", constant = @Constant(floatValue = 1.0F, ordinal = 0))
    private float modifyBaseGrowth(float original, World world, int x, int y, int z) {
        return Handlers.Plant.modifyBaseGrowth((Block) (Object) this, world, x, y, z, original);
    }

}

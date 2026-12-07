package moddedmite.rustedironcore.mixin.plant;

import moddedmite.rustedironcore.api.event.Handlers;
import net.minecraft.Block;
import net.minecraft.BlockStem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import moddedmite.rustedironcore.api.plant.SoilDefinition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import moddedmite.rustedironcore.internal.plant.NativeSoilHooks;
import net.minecraft.World;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(BlockStem.class)
public abstract class BlockStemMixin {

    @Inject(method = "isLegalOn", at = @At("RETURN"), cancellable = true)
    private void checkPlantSupport(int metadata, Block below, int belowMetadata, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(Handlers.Plant.canSustainPlant((Block) (Object) this,
                metadata, below, belowMetadata, cir.getReturnValueZ()));
    }

    @WrapOperation(method = {"getGrowthRate", "updateTick"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/World;getBlockId(III)I"))
    private int recognizeFarmland(World world, int x, int y, int z, Operation<Integer> original) {
        int id = original.call(world, x, y, z);
        // Native melon/pumpkin fruit placement also accepts registered tree/plains soil.
        SoilDefinition soil = Handlers.Plant.getSoil(Block.getBlock(id));
        if (soil == null) return id;
        int metadata = world.getBlockMetadata(x, y, z);
        if (soil.isFarmland(metadata)) return Block.tilledField.blockID;
        return soil.supportsPlainsPlants(metadata) ? Block.dirt.blockID : id;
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

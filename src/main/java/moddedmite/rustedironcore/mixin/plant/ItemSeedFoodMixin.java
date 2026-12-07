package moddedmite.rustedironcore.mixin.plant;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import moddedmite.rustedironcore.api.event.Handlers;
import moddedmite.rustedironcore.internal.plant.NativeSoilHooks;
import net.minecraft.Block;
import net.minecraft.ItemSeedFood;
import net.minecraft.RaycastCollision;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.sugar.Local;

@Mixin(ItemSeedFood.class)
public abstract class ItemSeedFoodMixin {

    @Shadow private int soilId;
    @Shadow private int cropId;

    @ModifyExpressionValue(method = "onItemRightClick", at = @At(value = "INVOKE", target = "Lnet/minecraft/RaycastCollision;getBlockHitID()I"))
    private int checkPlantingSoil(int id, @Local RaycastCollision hit) {
        Block plant = Block.getBlock(this.cropId);
        boolean allowed = Handlers.Plant.canSustainPlant(plant, 0, Block.getBlock(id),
                hit.world.getBlockMetadata(hit.block_hit_x, hit.block_hit_y, hit.block_hit_z), id == this.soilId);
        return allowed ? this.soilId : -1;
    }

    @ModifyExpressionValue(method = "onItemRightClick", at = @At(value = "INVOKE", target = "Lnet/minecraft/RaycastCollision;getBlockHit()Lnet/minecraft/Block;"))
    private Block preservePlantingInteraction(Block block, @Local RaycastCollision hit) {
        return NativeSoilHooks.farmlandView(block,
                hit.world.getBlockMetadata(hit.block_hit_x, hit.block_hit_y, hit.block_hit_z));
    }
}

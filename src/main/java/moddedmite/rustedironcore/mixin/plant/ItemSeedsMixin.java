package moddedmite.rustedironcore.mixin.plant;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import moddedmite.rustedironcore.api.event.Handlers;
import moddedmite.rustedironcore.internal.plant.NativeSoilHooks;
import net.minecraft.Block;
import net.minecraft.ItemSeeds;
import net.minecraft.RaycastCollision;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.sugar.Local;

@Mixin(ItemSeeds.class)
public abstract class ItemSeedsMixin {

    @Shadow private int soilBlockID;
    @Shadow private int blockType;

    @ModifyExpressionValue(method = "onItemRightClick", at = @At(value = "INVOKE", target = "Lnet/minecraft/RaycastCollision;getBlockHitID()I"))
    private int checkPlantingSoil(int id, @Local RaycastCollision hit) {
        Block plant = Block.getBlock(this.blockType);
        boolean allowed = Handlers.Plant.canSustainPlant(plant, 0, Block.getBlock(id),
                hit.world.getBlockMetadata(hit.block_hit_x, hit.block_hit_y, hit.block_hit_z), id == this.soilBlockID);
        return allowed ? this.soilBlockID : -1;
    }

    @ModifyExpressionValue(method = "onItemRightClick", at = @At(value = "INVOKE", target = "Lnet/minecraft/RaycastCollision;getBlockHit()Lnet/minecraft/Block;"))
    private Block preservePlantingInteraction(Block block, @Local RaycastCollision hit) {
        return NativeSoilHooks.farmlandView(block,
                hit.world.getBlockMetadata(hit.block_hit_x, hit.block_hit_y, hit.block_hit_z));
    }
}

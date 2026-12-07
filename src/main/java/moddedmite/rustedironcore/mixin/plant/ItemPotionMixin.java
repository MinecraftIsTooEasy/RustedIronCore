package moddedmite.rustedironcore.mixin.plant;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import moddedmite.rustedironcore.internal.plant.NativeSoilHooks;
import net.minecraft.Block;
import net.minecraft.ItemPotion;
import net.minecraft.RaycastCollision;
import net.minecraft.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemPotion.class)
public abstract class ItemPotionMixin {

    @WrapOperation(method = "onItemRightClick", at = @At(value = "INVOKE", target = "Lnet/minecraft/World;getBlock(III)Lnet/minecraft/Block;"))
    private Block recognizeFarmland(World world, int x, int y, int z, Operation<Block> original) {
        return NativeSoilHooks.farmlandView(original.call(world, x, y, z), world.getBlockMetadata(x, y, z));
    }

    @WrapOperation(method = "onItemRightClick", at = @At(value = "INVOKE", target = "Lnet/minecraft/RaycastCollision;getBlockHit()Lnet/minecraft/Block;"))
    private Block recognizeFarmlandHit(RaycastCollision hit, Operation<Block> original) {
        return NativeSoilHooks.farmlandView(original.call(hit),
                hit.world.getBlockMetadata(hit.block_hit_x, hit.block_hit_y, hit.block_hit_z));
    }

}

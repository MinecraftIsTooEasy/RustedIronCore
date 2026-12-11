package moddedmite.rustedironcore.mixin.item;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import huix.glacier.api.extension.material.IBucketMaterial;
import moddedmite.rustedironcore.api.advancement.CriteriaTriggers;
import moddedmite.rustedironcore.api.fluid.Fluids;
import moddedmite.rustedironcore.api.fluid.RegisteredFluid;
import moddedmite.rustedironcore.api.util.VesselUtil;
import moddedmite.rustedironcore.property.MaterialProperties;
import net.minecraft.Block;
import net.minecraft.EntityPlayer;
import net.minecraft.ItemBucket;
import net.minecraft.ItemStack;
import net.minecraft.ItemVessel;
import net.minecraft.Material;
import net.minecraft.RaycastCollision;
import net.minecraft.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemBucket.class)
public abstract class ItemBucketMixin extends ItemVessel {

    public ItemBucketMixin(int id, Material vessel_material, Material contents_material, int standard_volume, int max_stack_size_empty, int max_stack_size_full, String texture) {
        super(id, vessel_material, contents_material, standard_volume, max_stack_size_empty, max_stack_size_full, texture);
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void register(int id, Material material, Material contents, CallbackInfo ci) {
        VesselUtil.registerBucket(material, contents, (ItemBucket) (Object) this);
    }

    @Inject(method = "getBlockForContents", at = @At("HEAD"), cancellable = true)
    private void getRegisteredFluidBlock(CallbackInfoReturnable<Block> callback) {
        RegisteredFluid fluid = Fluids.find(getContents());
        if (fluid != null) {
            callback.setReturnValue(fluid.flowing());
        }
    }

    @Inject(method = "onItemRightClick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/EntityPlayer;inCreativeMode()Z", ordinal = 0), cancellable = true)
    private void collectRegisteredFluid(EntityPlayer player, float partialTick, boolean control,
                                        CallbackInfoReturnable<Boolean> callback, @Local RaycastCollision hit,
                                        @Local(index = 5) int x, @Local(index = 6) int y, @Local(index = 7) int z,
                                        @Local Material contents) {
        RegisteredFluid fluid = Fluids.find(contents);
        if (fluid == null) {
            return;
        }

        ItemVessel filled = getPeerForContents(contents);
        if (filled == null || hit.world.getBlockMetadata(x, y, z) != 0 || !player.canMineAndEditBlock(x, y, z)) {
            callback.setReturnValue(false);
            return;
        }

        if (!hit.world.isRemote) {
            if (!hit.world.setBlockToAir(x, y, z)) {
                callback.setReturnValue(false);
                return;
            }
            ItemStack result = new ItemStack(filled);
            if (!player.inCreativeMode()) {
                player.convertOneOfHeldItem(result);
            }
            if (player instanceof ServerPlayer serverPlayer) {
                CriteriaTriggers.filledBucket(serverPlayer, result);
            }
        }
        callback.setReturnValue(true);
    }

    @ModifyExpressionValue(method = "onItemRightClick", at = @At(value = "INVOKE", target = "Lnet/minecraft/ItemBucket;getPeerForContents(Lnet/minecraft/Material;)Lnet/minecraft/ItemVessel;"))
    private ItemVessel fixNPE(ItemVessel original) {
        if (original == null) return this;
        return original;
    }// if null, won't convert anything

    @Inject(method = "getPeer", at = @At("HEAD"), cancellable = true)
    private static void makeSafe(Material vessel_material, Material contents, CallbackInfoReturnable<ItemVessel> cir) {
        VesselUtil.getBucket(vessel_material, contents).ifPresent(cir::setReturnValue);
    }

    @Inject(method = "getChanceOfMeltingWhenFilledWithLava", at = @At("HEAD"), cancellable = true)
    private void modifyChance(CallbackInfoReturnable<Float> cir) {
        Material vesselMaterial = this.getVesselMaterial();
        if (vesselMaterial instanceof IBucketMaterial iBucketMaterial) {
            cir.setReturnValue(iBucketMaterial.getMeltingChance());
            return;
        }
        MaterialProperties.BucketMeltingChance.getOptional(vesselMaterial).ifPresent(cir::setReturnValue);
    }
}

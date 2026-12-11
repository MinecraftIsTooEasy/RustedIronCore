package moddedmite.rustedironcore.mixin.client.render;

import moddedmite.rustedironcore.api.fluid.Fluids;
import moddedmite.rustedironcore.api.fluid.RegisteredFluid;
import net.minecraft.BlockFluid;
import net.minecraft.IBlockAccess;
import net.minecraft.Icon;
import net.minecraft.IconRegister;
import net.minecraft.Material;
import net.minecraft.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockFluid.class)
abstract class BlockFluidMixin {
    @Shadow private Icon[] theIcon;

    @Shadow
    private Vec3 getFlowVector(IBlockAccess world, int x, int y, int z) {
        throw new AssertionError();
    }

    @Inject(method = "registerIcons", at = @At("HEAD"), cancellable = true)
    private void registerFluidIcons(IconRegister registry, CallbackInfo callback) {
        RegisteredFluid fluid = Fluids.find(((BlockFluid) (Object) this).blockMaterial);
        if (fluid != null) {
            theIcon = new Icon[]{registry.registerIcon(fluid.stillTexture().toString()),
                    registry.registerIcon(fluid.flowingTexture().toString())};
            callback.cancel();
        }
    }

    @Inject(method = "getFlowDirection", at = @At("HEAD"), cancellable = true)
    private static void getRegisteredFlowDirection(IBlockAccess world, int x, int y, int z, Material material,
                                                   CallbackInfoReturnable<Double> callback) {
        RegisteredFluid fluid = Fluids.find(material);
        if (fluid != null) {
            Vec3 flow = ((BlockFluidMixin) (Object) fluid.flowing()).getFlowVector(world, x, y, z);
            callback.setReturnValue(flow.xCoord == 0 && flow.zCoord == 0
                    ? -1000.0 : Math.atan2(flow.zCoord, flow.xCoord) - Math.PI / 2);
        }
    }
}

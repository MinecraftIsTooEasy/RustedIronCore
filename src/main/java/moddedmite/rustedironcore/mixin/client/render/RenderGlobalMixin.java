package moddedmite.rustedironcore.mixin.client.render;

import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import moddedmite.rustedironcore.internal.client.render.TransparencyPipeline;
import moddedmite.rustedironcore.internal.client.render.OutlinePipeline;
import moddedmite.rustedironcore.internal.client.render.BlockbenchBlockEntityBatch;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

import net.minecraft.AxisAlignedBB;
import net.minecraft.Block;
import net.minecraft.EntityPlayer;
import net.minecraft.RaycastCollision;
import net.minecraft.RenderGlobal;
import net.minecraft.WorldClient;
import net.minecraft.WorldRenderer;
import net.minecraft.TileEntity;
import net.minecraft.TileEntityRenderer;
import moddedmite.rustedironcore.internal.client.render.TerrainRenderAccess;
import moddedmite.rustedironcore.internal.client.render.TerrainSectionAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderGlobal.class)
public abstract class RenderGlobalMixin implements TerrainRenderAccess {

    @Shadow
    private WorldRenderer[] sortedWorldRenderers;
    @Shadow
    private boolean occlusionEnabled;

    @WrapOperation(method = "renderEntities(Lnet/minecraft/Vec3;Lnet/minecraft/ICamera;F)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/TileEntityRenderer;renderTileEntity(Lnet/minecraft/TileEntity;F)V"))
    private void shareBlockEntityBuffer(TileEntityRenderer renderer, TileEntity tile, float partialTick, Operation<Void> original) {
        BlockbenchBlockEntityBatch.beforeRenderer(renderer.getSpecialRendererForEntity(tile));
        boolean completed = false;
        try {
            original.call(renderer, tile, partialTick);
            completed = true;
        } finally {
            BlockbenchBlockEntityBatch.afterRenderer();
            if (!completed) BlockbenchBlockEntityBatch.flush();
        }
    }

    @Inject(method = "renderEntities(Lnet/minecraft/Vec3;Lnet/minecraft/ICamera;F)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/EntityRenderer;disableLightmap(D)V"))
    private void finishBlockEntityBuffer(CallbackInfo ci) {
        BlockbenchBlockEntityBatch.flush();
    }

    @Override
    public WorldRenderer[] ric$getSortedSections() {
        return this.sortedWorldRenderers;
    }

    @Override
    public boolean ric$isOcclusionEnabled() {
        return this.occlusionEnabled;
    }

    @Inject(method = {"setWorldAndLoadRenderers", "deleteAllDisplayLists"}, at = @At("HEAD"))
    private void releaseTerrainBuffers(CallbackInfo ci) {
        TransparencyPipeline.close();
        OutlinePipeline.close();
        if (this.sortedWorldRenderers != null) for (WorldRenderer renderer : this.sortedWorldRenderers) {
            ((TerrainSectionAccess) (Object) renderer).ric$getTerrainSection().close();
        }
    }

    @WrapOperation(method = {"renderClouds(F)V", "renderCloudsFancy(F)V", "renderCloudSide(FIDDZZ)V"}, at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glBlendFunc(II)V", remap = false))
    private void accumulateCloudAlpha(int source, int destination, Operation<Void> original) {
        // renderCloudSide is recorded in MITE's reusable cloud display lists.
        if (source == GL11.GL_SRC_ALPHA && destination == GL11.GL_ONE_MINUS_SRC_ALPHA)
            GL14.glBlendFuncSeparate(source, destination, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        else original.call(source, destination);
    }

    @Shadow
    private WorldClient theWorld;

    @Invoker("drawOutlinedBoundingBox")
    protected abstract void rusted_iron_core$drawOutlinedBoundingBox(AxisAlignedBB bounds);

    @Redirect(method = "drawSelectionBox", at = @At(value = "INVOKE", target = "Lnet/minecraft/RenderGlobal;drawOutlinedBoundingBox(Lnet/minecraft/AxisAlignedBB;)V"))
    private void drawSelectionBounds(RenderGlobal instance, AxisAlignedBB par1AxisAlignedBB, EntityPlayer par1EntityPlayer, RaycastCollision rc, int par3, float par4) {
        Block block = rc.getBlockHit();
        Object collisionBounds = block.getCollisionBounds(this.theWorld, rc.block_hit_x, rc.block_hit_y, rc.block_hit_z, null);
        if (!(collisionBounds instanceof AxisAlignedBB[] bounds)) {
            this.rusted_iron_core$drawOutlinedBoundingBox(par1AxisAlignedBB);
            return;
        }

        double cameraX = par1EntityPlayer.lastTickPosX + (par1EntityPlayer.posX - par1EntityPlayer.lastTickPosX) * par4;
        double cameraY = par1EntityPlayer.lastTickPosY + (par1EntityPlayer.posY - par1EntityPlayer.lastTickPosY) * par4;
        double cameraZ = par1EntityPlayer.lastTickPosZ + (par1EntityPlayer.posZ - par1EntityPlayer.lastTickPosZ) * par4;
        double epsilon = 0.002D;
        for (AxisAlignedBB bound : bounds) {
            if (bound == null) continue;
            this.rusted_iron_core$drawOutlinedBoundingBox(bound.expand(epsilon, epsilon, epsilon).getOffsetBoundingBox(rc.block_hit_x - cameraX, rc.block_hit_y - cameraY, rc.block_hit_z - cameraZ));
        }
    }
}

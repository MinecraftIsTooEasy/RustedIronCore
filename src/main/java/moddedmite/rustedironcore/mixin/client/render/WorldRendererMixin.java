package moddedmite.rustedironcore.mixin.client.render;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import moddedmite.rustedironcore.api.model.JsonBlockModelManager;
import moddedmite.rustedironcore.internal.client.render.TerrainSection;
import moddedmite.rustedironcore.internal.client.render.TerrainSectionAccess;
import net.minecraft.Block;
import net.minecraft.RenderBlocks;
import net.minecraft.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldRenderer.class)
public abstract class WorldRendererMixin implements TerrainSectionAccess {

    @Shadow
    private int posX;
    @Shadow
    private int posY;
    @Shadow
    private int posZ;
    @Shadow
    public boolean needsUpdate;
    @Unique
    private final TerrainSection ric$terrainSection = new TerrainSection();
    @Unique
    private boolean ric$buildingTerrain;

    @Override
    public TerrainSection ric$getTerrainSection() {
        return this.ric$terrainSection;
    }

    @Inject(method = "updateRenderer", at = @At("HEAD"))
    private void beginTerrainBuild(CallbackInfo ci) {
        this.ric$buildingTerrain = this.needsUpdate;
        if (this.ric$buildingTerrain) this.ric$terrainSection.begin(this.posX, this.posY, this.posZ);
    }

    @Inject(method = "updateRenderer", at = @At("RETURN"))
    private void finishTerrainBuild(CallbackInfo ci) {
        if (this.ric$buildingTerrain) this.ric$terrainSection.finish();
        this.ric$buildingTerrain = false;
    }

    @Inject(method = "setDontDraw", at = @At("HEAD"))
    private void releaseTerrainBuffers(CallbackInfo ci) {
        // setDontDraw can be called from the target constructor before initializers.
        if (this.ric$terrainSection != null) this.ric$terrainSection.close();
    }

    // R196 LVT: renderer=12, y=17, z=18, x=19. JSON geometry is built
    // once in pass zero, then uploaded/drawn in its own five native layers.
    @WrapOperation(method = "updateRenderer", at = @At(value = "INVOKE", target = "Lnet/minecraft/Block;getRenderBlockPass()I"))
    private int selectJsonBuildPass(Block block, Operation<Integer> original, @Local(index = 12) RenderBlocks renderer, @Local(index = 17) int y, @Local(index = 18) int z, @Local(index = 19) int x, @Share("ric$jsonRenderPassMask") LocalIntRef renderPassMask) {
        int nativePass = original.call(block);
        int metadata = renderer.blockAccess.getBlockMetadata(x, y, z);
        int mask = JsonBlockModelManager.INSTANCE.getTerrainRenderPassMask(block, renderer.blockAccess, x, y, z, metadata, nativePass);
        renderPassMask.set(mask);
        return mask == 0 ? nativePass : 0;
    }

    @WrapOperation(method = "updateRenderer", at = @At(value = "INVOKE", target = "Lnet/minecraft/RenderBlocks;renderBlockByRenderType(Lnet/minecraft/Block;III)Z"))
    private boolean buildJsonTerrain(RenderBlocks renderer, Block block, int x, int y, int z, Operation<Boolean> original, @Local(index = 13) int pass, @Share("ric$jsonRenderPassMask") LocalIntRef renderPassMask) {
        if (renderPassMask.get() == 0) return pass == 1
                ? this.ric$terrainSection.addNative(() -> original.call(renderer, block, x, y, z))
                : original.call(renderer, block, x, y, z);
        this.ric$terrainSection.add(renderer, block, x, y, z);
        // Preserve native frustum/occlusion participation even when its list is empty.
        return true;
    }
}

package moddedmite.rustedironcore.mixin.client.render;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import moddedmite.rustedironcore.api.block.Bed;
import moddedmite.rustedironcore.api.model.JsonModelDisplayContext;
import moddedmite.rustedironcore.api.model.JsonModelRenderContext;
import moddedmite.rustedironcore.internal.client.hud.ClientHud;
import net.minecraft.Block;
import net.minecraft.EntityRenderer;
import net.minecraft.ItemRenderer;
import net.minecraft.WorldClient;
import net.minecraft.WorldProvider;
import net.minecraft.EntityLivingBase;
import net.minecraft.Minecraft;
import net.minecraft.RenderGlobal;
import net.minecraft.EffectRenderer;
import net.minecraft.Entity;
import org.lwjgl.opengl.GL11;
import moddedmite.rustedironcore.api.model.TransparencyTarget;
import moddedmite.rustedironcore.internal.client.render.TransparencyPipeline;
import moddedmite.rustedironcore.internal.client.render.OutlinePipeline;
import moddedmite.rustedironcore.internal.client.render.ClientAnimationEffects;
import moddedmite.rustedironcore.internal.client.render.ClientMolangQueries;
import moddedmite.rustedironcore.internal.client.render.TerrainRenderPipeline;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {

    @Inject(method = "renderWorld(FJ)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/ActiveRenderInfo;updateRenderInfo(Lnet/minecraft/EntityPlayer;Z)V", shift = At.Shift.AFTER))
    private void captureAnimationCamera(float partialTick, long deadline, CallbackInfo ci) {
        ClientMolangQueries.update(partialTick);
    }

    @WrapOperation(method = "renderWorld(FJ)V", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glClear(I)V", remap = false))
    private void manageTransparencyFrame(int mask, Operation<Void> original) {
        if ((mask & GL11.GL_COLOR_BUFFER_BIT) != 0) {
            TransparencyPipeline.beginFrame();
            OutlinePipeline.beginFrame();
        } else {
            TransparencyPipeline.composite();
            OutlinePipeline.finishFrame();
        }
        original.call(mask);
    }

    @Inject(method = "renderWorld(FJ)V", at = @At("RETURN"))
    private void finishTransparencyFrame(float partialTick, long deadline, CallbackInfo ci) {
        TransparencyPipeline.composite();
        OutlinePipeline.finishFrame();
    }

    @WrapOperation(method = "renderWorld(FJ)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/EffectRenderer;renderParticles(Lnet/minecraft/Entity;F)V"))
    private void routeParticles(EffectRenderer renderer, Entity camera, float partialTick, Operation<Void> original) {
        TransparencyPipeline.renderTo(TransparencyTarget.PARTICLES, () -> {
            original.call(renderer, camera, partialTick);
            ClientAnimationEffects.render(camera, partialTick);
        });
    }

    @WrapOperation(method = "renderWorld(FJ)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/EffectRenderer;renderLitParticles(Lnet/minecraft/Entity;F)V"))
    private void routeLitParticles(EffectRenderer renderer, Entity camera, float partialTick, Operation<Void> original) {
        TransparencyPipeline.renderTo(TransparencyTarget.PARTICLES, () -> original.call(renderer, camera, partialTick));
    }

    @WrapOperation(method = "renderWorld(FJ)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/EntityRenderer;renderRainSnow(F)V"))
    private void routeWeather(EntityRenderer renderer, float partialTick, Operation<Void> original) {
        TransparencyPipeline.renderTo(TransparencyTarget.WEATHER, () -> original.call(renderer, partialTick));
    }

    @WrapOperation(method = "renderCloudsCheck(Lnet/minecraft/RenderGlobal;F)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/RenderGlobal;renderClouds(F)V"))
    private void routeClouds(RenderGlobal renderer, float partialTick, Operation<Void> original) {
        TransparencyPipeline.renderTo(TransparencyTarget.CLOUDS, () -> original.call(renderer, partialTick));
    }

    @WrapOperation(method = "renderRainSnow(F)V", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glBlendFunc(II)V", remap = false))
    private void accumulateWeatherAlpha(int source, int destination, Operation<Void> original) {
        TransparencyPipeline.blendFunc(source, destination);
    }

    @WrapOperation(method = "renderWorld(FJ)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/RenderGlobal;sortAndRender(Lnet/minecraft/EntityLivingBase;ID)I"))
    private int renderModelLayers(RenderGlobal renderer, EntityLivingBase camera, int pass, double partialTick, Operation<Integer> original) {
        int result = original.call(renderer, camera, pass, partialTick);
        if (pass == 0) TerrainRenderPipeline.renderOpaque(renderer, camera, partialTick);
        else if (!Minecraft.getMinecraft().gameSettings.isFancyGraphicsEnabled()) {
            TerrainRenderPipeline.renderTranslucent(renderer, camera, partialTick);
        } else if (TerrainRenderPipeline.hasGeometry(renderer)) {
            result = Math.max(1, result);
        }
        return result;
    }

    @WrapOperation(method = "renderWorld(FJ)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/RenderGlobal;renderAllRenderLists(ID)V"))
    private void renderModelTransparency(RenderGlobal renderer, int pass, double partialTick, Operation<Void> original) {
        original.call(renderer, pass, partialTick);
        if (pass == 1)
            TerrainRenderPipeline.renderTranslucent(renderer, Minecraft.getMinecraft().renderViewEntity, partialTick);
    }

    @WrapOperation(method = "orientCamera(F)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/WorldClient;getBlockId(III)I"))
    private int recognizeCameraBed(WorldClient world, int x, int y, int z, Operation<Integer> original) {
        int id = original.call(world, x, y, z);
        return Block.blocksList[id] instanceof Bed bed && bed.isBed(world, x, y, z) ? Block.bed.blockID : id;
    }

    @WrapOperation(method = "orientCamera(F)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/WorldClient;getBlockMetadata(III)I"))
    private int resolveCameraBedDirection(WorldClient world, int x, int y, int z, Operation<Integer> original) {
        int metadata = original.call(world, x, y, z);
        Bed bed = Bed.getBed(world, x, y, z);
        return bed == null ? metadata : (metadata & ~3) | bed.getBedDirection(world, x, y, z);
    }

    @Inject(method = "updateCameraAndRender(F)V", at = @At("HEAD"))
    private void beginModelFrame(float partialTick, CallbackInfo ci) {
        JsonModelRenderContext.beginFrame(partialTick);
    }

    @ModifyExpressionValue(method = "updateRenderer", at = @At(value = "FIELD", target = "Lnet/minecraft/BossStatus;field_82825_d:Z", opcode = Opcodes.GETSTATIC))
    private boolean darkenForBossBars(boolean legacyDarkening) {
        return legacyDarkening || ClientHud.getBosses().shouldDarkenScreen();
    }

    @WrapOperation(method = "setupFog", at = @At(value = "INVOKE", target = "Lnet/minecraft/WorldProvider;doesXZShowFog(III)Z"))
    private boolean fogForBossBars(WorldProvider provider, int x, int y, int z, Operation<Boolean> original) {
        return original.call(provider, x, y, z) || ClientHud.getBosses().shouldCreateWorldFog();
    }

    @WrapOperation(method = "renderHand(FI)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/ItemRenderer;renderItemInFirstPerson(F)V"))
    private void renderWithFirstPersonContext(ItemRenderer renderer, float partialTicks, Operation<Void> original) {
        JsonModelRenderContext.push(JsonModelDisplayContext.FIRST_PERSON_RIGHT_HAND);
        try {
            original.call(renderer, partialTicks);
        } finally {
            JsonModelRenderContext.pop();
        }
    }
}

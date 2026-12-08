package moddedmite.rustedironcore.mixin.client.render;

import moddedmite.rustedironcore.internal.client.texture.AtlasMipmaps;
import moddedmite.rustedironcore.internal.client.texture.InterpolatedAnimationMetadata;
import moddedmite.rustedironcore.internal.client.texture.SpriteMipmaps;

import net.minecraft.AnimationMetadataSection;
import net.minecraft.Resource;
import net.minecraft.TextureAtlasSprite;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(TextureAtlasSprite.class)
public abstract class TextureAtlasSpriteMixin {

    @Shadow
    protected List<int[]> framesTextureData;
    @Shadow
    private AnimationMetadataSection animationMetadata;
    @Shadow
    protected int originX;
    @Shadow
    protected int originY;
    @Shadow
    protected int width;
    @Shadow
    protected int height;
    @Shadow
    protected int frameCounter;
    @Shadow
    protected int tickCounter;

    @Unique
    private boolean rustedIronCore$interpolateFrames;
    @Unique
    private SpriteMipmaps rustedIronCore$mipmaps;

    @Inject(method = {"setFramesTextureData(Ljava/util/List;)V", "clearFramesTextureData()V"}, at = @At("HEAD"))
    private void discardSpriteMipmaps(CallbackInfo ci) {
        this.rustedIronCore$mipmaps = null;
    }

    @Unique
    private SpriteMipmaps rustedIronCore$getMipmaps() {
        int levels = AtlasMipmaps.getBoundLevels();
        if (this.rustedIronCore$mipmaps == null || this.rustedIronCore$mipmaps.levels() != levels)
            this.rustedIronCore$mipmaps =
                    new SpriteMipmaps(this.framesTextureData, this.width, this.height, levels);
        return this.rustedIronCore$mipmaps;
    }

    @Redirect(method = "updateAnimation", at = @At(value = "INVOKE", target = "Lnet/minecraft/TextureUtil;uploadTextureSub([IIIIIZZ)V"))
    private void uploadCachedMipmaps(
            int[] pixels, int width, int height, int x, int y, boolean blur, boolean clamp) {
        int frame = this.animationMetadata.getFrameIndex(this.frameCounter);
        AtlasMipmaps.uploadSpriteFrame(
                this.rustedIronCore$getMipmaps().frame(frame), width, height, x, y, blur, clamp);
    }

    @Inject(method = "loadSprite", at = @At("RETURN"))
    private void retainInterpolateMetadata(Resource resource, CallbackInfo ci) {
        AnimationMetadataSection sourceMetadata =
                (AnimationMetadataSection) resource.getMetadata("animation");
        this.rustedIronCore$interpolateFrames =
                sourceMetadata != null
                        && ((InterpolatedAnimationMetadata) sourceMetadata)
                        .rustedIronCore$interpolateFrames();
    }

    @Inject(method = "updateAnimation", at = @At("TAIL"))
    private void uploadInterpolatedFrame(CallbackInfo ci) {
        if (!this.rustedIronCore$interpolateFrames
                || this.animationMetadata == null
                || this.tickCounter <= 0) {
            return;
        }

        int frameTime = this.animationMetadata.getFrameTimeSingle(this.frameCounter);
        if (this.tickCounter >= frameTime) {
            return;
        }

        int frameCount = this.animationMetadata.getFrameCount();
        if (frameCount <= 1) {
            return;
        }

        int currentIndex = this.animationMetadata.getFrameIndex(this.frameCounter);
        int nextIndex = this.animationMetadata.getFrameIndex((this.frameCounter + 1) % frameCount);
        if (currentIndex == nextIndex
                || currentIndex < 0
                || nextIndex < 0
                || currentIndex >= this.framesTextureData.size()
                || nextIndex >= this.framesTextureData.size()) {
            return;
        }

        int[] currentFrame = this.framesTextureData.get(currentIndex);
        int[] nextFrame = this.framesTextureData.get(nextIndex);
        int pixelCount = this.width * this.height;
        if (currentFrame == null
                || nextFrame == null
                || currentFrame.length < pixelCount
                || nextFrame.length < pixelCount) {
            return;
        }
        double currentWeight = 1.0D - (double) this.tickCounter / (double) frameTime;
        int[][] images =
                this.rustedIronCore$getMipmaps()
                        .interpolate(currentIndex, nextIndex, currentWeight);
        AtlasMipmaps.uploadInterpolatedFrame(
                images, this.width, this.height, this.originX, this.originY);
    }
}

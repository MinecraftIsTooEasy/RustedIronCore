package moddedmite.rustedironcore.mixin.client.render;

import moddedmite.rustedironcore.internal.client.texture.AtlasMipmaps;
import net.minecraft.TextureUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TextureUtil.class)
public abstract class TextureUtilMixin {

    @Inject(method = "uploadTextureSub([IIIIIZZ)V", at = @At("RETURN"))
    private static void uploadAtlasMipLevels(int[] pixels, int width, int height, int x, int y, boolean blur, boolean clamp, CallbackInfo ci) {
        AtlasMipmaps.uploadFrame(pixels, width, height, x, y);
    }
}

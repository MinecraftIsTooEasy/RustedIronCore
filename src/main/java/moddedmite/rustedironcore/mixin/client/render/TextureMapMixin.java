package moddedmite.rustedironcore.mixin.client.render;

import moddedmite.rustedironcore.api.event.Handlers;
import moddedmite.rustedironcore.api.model.JsonBlockModelManager;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchModels;
import moddedmite.rustedironcore.api.resource.LegacyTextureResources;
import net.minecraft.Resource;
import net.minecraft.ResourceLocation;
import net.minecraft.ResourceManager;
import net.minecraft.TextureMap;
import net.minecraft.TextureAtlasSprite;
import moddedmite.rustedironcore.internal.client.texture.AtlasMipmaps;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.IOException;
import java.util.Map;

@Mixin(TextureMap.class)
public abstract class TextureMapMixin {

    @Shadow
    @Final
    private Map<String, TextureAtlasSprite> mapRegisteredSprites;

    @Redirect(method = "loadTextureAtlas", at = @At(value = "INVOKE", target = "Lnet/minecraft/TextureUtil;allocateTexture(III)V"))
    private void allocateAtlasMipLevels(int texture, int width, int height) {
        AtlasMipmaps.allocate(texture, width, height, this.mapRegisteredSprites.values());
    }

    @Inject(method = "registerIcons", at = @At("RETURN"))
    private void registerJsonModelTextures(CallbackInfo ci) {
        JsonBlockModelManager.INSTANCE.invalidateResourceCaches();
        Handlers.JsonModel.onJsonModelRegister();
        BlockbenchModels.INSTANCE.prepareTextureAtlas();
        JsonBlockModelManager.INSTANCE.registerTextureAtlasSprites((TextureMap) (Object) this);
    }

    @Redirect(method = "loadTextureAtlas", at = @At(value = "INVOKE", target = "Lnet/minecraft/ResourceManager;getResource(Lnet/minecraft/ResourceLocation;)Lnet/minecraft/Resource;"))
    private Resource loadModernAtlasTexture(ResourceManager manager, ResourceLocation legacyLocation)
            throws IOException {
        return LegacyTextureResources.getResource(manager, legacyLocation);
    }
}

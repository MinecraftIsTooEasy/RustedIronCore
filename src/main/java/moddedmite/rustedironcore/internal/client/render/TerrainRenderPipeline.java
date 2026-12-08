package moddedmite.rustedironcore.internal.client.render;

import moddedmite.rustedironcore.api.model.TerrainRenderLayer;
import moddedmite.rustedironcore.api.model.TransparencyTarget;
import moddedmite.rustedironcore.internal.client.texture.AtlasMipmaps;

import net.minecraft.EntityLivingBase;
import net.minecraft.Minecraft;
import net.minecraft.OpenGlHelper;
import net.minecraft.RenderGlobal;
import net.minecraft.TextureMap;
import net.minecraft.WorldRenderer;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

/**
 * LevelRenderer's Fast/Fancy layer path. Weather/translucent FBOs are only used by Fabulous in
 * 1.21.1.
 */
public final class TerrainRenderPipeline {

    public static void renderOpaque(
            RenderGlobal renderer, EntityLivingBase camera, double partialTick) {
        render(renderer, camera, partialTick, TerrainRenderLayer.SOLID);
        render(renderer, camera, partialTick, TerrainRenderLayer.CUTOUT_MIPPED);
        render(renderer, camera, partialTick, TerrainRenderLayer.CUTOUT);
    }

    public static void renderTranslucent(
            RenderGlobal renderer, EntityLivingBase camera, double partialTick) {
        TransparencyPipeline.renderTo(
                TransparencyTarget.TRANSLUCENT,
                () -> render(renderer, camera, partialTick, TerrainRenderLayer.TRANSLUCENT));
        // In 1.21.1 TRIPWIRE uses WEATHER_TARGET and forward section traversal.
        TransparencyPipeline.renderTo(
                TransparencyTarget.WEATHER,
                () -> render(renderer, camera, partialTick, TerrainRenderLayer.TRIPWIRE));
    }

    public static boolean hasGeometry(RenderGlobal renderer) {
        WorldRenderer[] sections =
                ((TerrainRenderAccess) (Object) renderer).ric$getSortedSections();
        if (sections == null) return false;
        for (WorldRenderer section : sections) {
            if (section.isInFrustum
                    && !((TerrainSectionAccess) (Object) section).ric$getTerrainSection().isEmpty())
                return true;
        }
        return false;
    }

    private static void render(
            RenderGlobal renderer,
            EntityLivingBase camera,
            double partialTick,
            TerrainRenderLayer layer) {
        TerrainRenderAccess access = (TerrainRenderAccess) (Object) renderer;
        WorldRenderer[] sections = access.ric$getSortedSections();
        if (sections == null) return;
        double x = camera.lastTickPosX + (camera.posX - camera.lastTickPosX) * partialTick;
        double y = camera.lastTickPosY + (camera.posY - camera.lastTickPosY) * partialTick;
        double z = camera.lastTickPosZ + (camera.posZ - camera.lastTickPosZ) * partialTick;
        Minecraft minecraft = Minecraft.getMinecraft();
        GL11.glPushAttrib(
                GL11.GL_ENABLE_BIT
                        | GL11.GL_COLOR_BUFFER_BIT
                        | GL11.GL_DEPTH_BUFFER_BIT
                        | GL11.GL_TEXTURE_BIT
                        | GL11.GL_LIGHTING_BIT
                        | GL11.GL_CURRENT_BIT);
        minecraft.entityRenderer.enableLightmap(partialTick);
        try {
            OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
            minecraft.getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
            int oldMin = GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER);
            int oldMag = GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER);
            try {
                AtlasMipmaps.setFilter(layer.isMipmapped());
                GL11.glDisable(GL11.GL_LIGHTING);
                GL11.glEnable(GL11.GL_CULL_FACE);
                GL11.glEnable(GL11.GL_DEPTH_TEST);
                GL11.glDepthFunc(GL11.GL_LEQUAL);
                GL11.glDepthMask(true);
                GL11.glShadeModel(
                        Minecraft.isAmbientOcclusionEnabled() ? GL11.GL_SMOOTH : GL11.GL_FLAT);
                if (layer.getAlphaCutoff() == 0) GL11.glDisable(GL11.GL_ALPHA_TEST);
                else {
                    GL11.glEnable(GL11.GL_ALPHA_TEST);
                    GL11.glAlphaFunc(GL11.GL_GEQUAL, layer.getAlphaCutoff());
                }
                if (layer.isTranslucent()) {
                    GL11.glEnable(GL11.GL_BLEND);
                    GL14.glBlendFuncSeparate(
                            GL11.GL_SRC_ALPHA,
                            GL11.GL_ONE_MINUS_SRC_ALPHA,
                            GL11.GL_ONE,
                            GL11.GL_ONE_MINUS_SRC_ALPHA);
                } else GL11.glDisable(GL11.GL_BLEND);
                boolean reverse = layer == TerrainRenderLayer.TRANSLUCENT;
                for (int i = 0; i < sections.length; i++) {
                    WorldRenderer section = sections[reverse ? sections.length - 1 - i : i];
                    if (section.isInitialized
                            && section.isInFrustum
                            && (!access.ric$isOcclusionEnabled() || section.isVisible)) {
                        ((TerrainSectionAccess) (Object) section)
                                .ric$getTerrainSection()
                                .draw(layer, x, y, z);
                    }
                }
            } finally {
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, oldMin);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, oldMag);
            }
        } finally {
            minecraft.entityRenderer.disableLightmap(partialTick);
            GL11.glPopAttrib();
        }
    }
}

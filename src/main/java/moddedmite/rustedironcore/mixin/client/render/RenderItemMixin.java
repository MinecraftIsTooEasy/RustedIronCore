package moddedmite.rustedironcore.mixin.client.render;

import moddedmite.rustedironcore.api.energy.RustedEnergy;
import moddedmite.rustedironcore.api.energy.RustedEnergyItem;
import moddedmite.rustedironcore.api.energy.RustedEnergyStorage;
import moddedmite.rustedironcore.api.model.JsonModelDisplayContext;
import moddedmite.rustedironcore.api.model.JsonBlockModelManager;
import moddedmite.rustedironcore.api.model.JsonItemEntityRenderer;
import net.minecraft.Block;
import net.minecraft.EntityItem;
import net.minecraft.FontRenderer;
import net.minecraft.ItemStack;
import net.minecraft.RenderItem;
import net.minecraft.Tessellator;
import net.minecraft.TextureManager;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderItem.class)
public abstract class RenderItemMixin {

    @Shadow
    public float zLevel;

    @Unique
    private boolean ric$jsonGuiRendered;

    @Shadow
    private void renderQuad(Tessellator par1Tessellator, int par2, int par3, int par4, int par5, int par6) {
    }

    @Inject(method = "renderItemIntoGUI", at = @At("HEAD"), cancellable = true)
    private void renderJsonItemIntoGui(FontRenderer par1FontRenderer, TextureManager par2TextureManager, ItemStack par3ItemStack, int par4, int par5, CallbackInfo ci) {
        ric$jsonGuiRendered = false;
        if (par3ItemStack == null) {
            return;
        }

        if (JsonBlockModelManager.INSTANCE.renderItemIntoGui(par3ItemStack, par4, par5, this.zLevel)) {
            ric$jsonGuiRendered = true;
            ci.cancel();
        }
    }

    @Redirect(method = "renderItemAndEffectIntoGUI", at = @At(value = "INVOKE", target = "Lnet/minecraft/ItemStack;hasEffect()Z"))
    private boolean renderNativeGlint(ItemStack stack) {
        return !ric$jsonGuiRendered && stack.hasEffect();
    }

    @Inject(method = "doRenderItem", at = @At("HEAD"), cancellable = true)
    private void renderJsonDroppedItem(EntityItem par1EntityItem, double par2, double par4, double par6, float par8, float par9, CallbackInfo ci) {
        if (!RenderItem.renderInFrame) {
            if (JsonItemEntityRenderer.render(par1EntityItem, par2, par4, par6, par9)) {
                ci.cancel();
            }
            return;
        }

        ItemStack stack = par1EntityItem.getEntityItem();
        if (stack == null) {
            return;
        }

        GL11.glPushMatrix();
        GL11.glTranslatef((float) par2, (float) par4 + 0.15F, (float) par6);
        GL11.glRotatef(((par1EntityItem.age + par9) / 20.0F + par1EntityItem.hoverStart) * 57.295776F, 0.0F, 1.0F, 0.0F);

        if (stack.isBlock()) {
            Block block = Block.blocksList[stack.itemID];
            if (block == null) {
                GL11.glPopMatrix();
                return;
            }
            boolean rendered = JsonBlockModelManager.INSTANCE.renderBlockAsItem(stack, block, 1.0F, JsonModelDisplayContext.GROUND, null);
            GL11.glPopMatrix();
            if (rendered) {
                ci.cancel();
            }
            return;
        }

        GL11.glScalef(0.5F, 0.5F, 0.5F);
        boolean rendered = JsonBlockModelManager.INSTANCE.renderItem(stack, stack.getIconIndex(), JsonModelDisplayContext.GROUND);
        GL11.glPopMatrix();

        if (rendered) {
            ci.cancel();
        }
    }

    @Inject(method = "renderItemOverlayIntoGUI(Lnet/minecraft/FontRenderer;Lnet/minecraft/TextureManager;Lnet/minecraft/ItemStack;IILjava/lang/String;)V", at = @At("TAIL"))
    private void renderRustedEnergyBar(FontRenderer fontRenderer, TextureManager textureManager, ItemStack stack, int x, int y, String countOverride, CallbackInfo ci) {
        if (stack == null) {
            return;
        }
        RustedEnergyStorage storage = RustedEnergy.find(stack);
        if (storage == null) {
            return;
        }
        int max = storage.getMaxEnergyStored();
        if (max <= 0) {
            return;
        }

        int barColor = RustedEnergy.DEFAULT_BAR_COLOR;
        int bgColor = RustedEnergy.DEFAULT_BAR_BACKGROUND_COLOR;
        if (stack.getItem() instanceof RustedEnergyItem energyItem) {
            if (!energyItem.showEnergyBar(stack)) {
                return;
            }
            barColor = energyItem.getEnergyBarColor(stack);
            bgColor = energyItem.getEnergyBarBackgroundColor(stack);
        }

        int stored = Math.max(0, Math.min(storage.getEnergyStored(), max));
        int width = Math.max(0, Math.min(13, (int) Math.round(13.0D * stored / (double) max)));
        if (stored > 0 && width == 0) {
            width = 1;
        }
        int barY = y + (stack.isItemDamaged() ? 11 : 13);

        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        Tessellator tessellator = Tessellator.instance;
        this.renderQuad(tessellator, x + 2, barY, 13, 2, 0x000000);
        this.renderQuad(tessellator, x + 2, barY, 12, 1, bgColor & 0xFFFFFF);
        if (width > 0) {
            this.renderQuad(tessellator, x + 2, barY, width, 1, barColor & 0xFFFFFF);
        }
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_LIGHTING);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
    }
}

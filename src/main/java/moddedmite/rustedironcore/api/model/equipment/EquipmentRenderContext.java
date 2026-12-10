package moddedmite.rustedironcore.api.model.equipment;

import moddedmite.rustedironcore.api.model.JsonModelDisplayContext;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.EntityLivingBase;
import net.minecraft.ItemStack;
import net.minecraft.ModelBiped;

/**
 * One client render-thread sample. Do not retain the mutable entity, stack or parent model as a
 * shared animation state; create independent players/controllers per wearer when required.
 *
 * @param entity wearer/holder, or null for inventory/dropped item contexts
 * @param stack actual item stack; non-null
 * @param parentModel already animated native humanoid, or null in item contexts
 * @param slot native armor slot, or null for item rendering and addon-owned attachment slots
 * @param displayContext item view, or NONE for worn equipment
 * @param partialTick current frame interpolation, in ticks
 * @param packedLight native sky/block light
 */
@Environment(EnvType.CLIENT)
public record EquipmentRenderContext(
        EntityLivingBase entity, ItemStack stack, ModelBiped parentModel, EquipmentSlot slot,
        JsonModelDisplayContext displayContext, float partialTick, int packedLight) {

    /**
     * @return interpolated wearer lifetime in seconds, or zero without a holder
     */
    public double ageSeconds() {
        return this.entity == null ? 0 : (this.entity.ticksExisted + this.partialTick) / 20.0;
    }
}

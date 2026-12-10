package moddedmite.rustedironcore.api.model.equipment;

import net.minecraft.EntityLivingBase;
import net.minecraft.ItemStack;

/** Reads addon-owned backpack/accessory/offhand state; inventory ownership and sync stay in the addon. */
@FunctionalInterface
public interface EquipmentStackProvider {

    /**
     * Called on the client render thread to select capture and rendering; queries can repeat
     * within a frame and must not mutate gameplay state or advance animation.
     * @param entity wearer; non-null
     * @return current stack, or null when the addon slot is empty/not applicable
     */
    ItemStack getItem(EntityLivingBase entity);
}

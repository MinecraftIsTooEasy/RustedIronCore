package moddedmite.rustedironcore.api.energy;

import net.minecraft.ItemStack;

/**
 * Convenience interface for {@link net.minecraft.Item} implementations that hold RustedEnergy (RE).
 */
public interface RustedEnergyItem {

    /**
     * Returns the {@link RustedEnergyStorage} backing {@code stack}, or {@code null} if unavailable.
     */
    RustedEnergyStorage getEnergyStorage(ItemStack stack);

    /**
     * Whether RustedEnergyCore should automatically append an energy line to this item's tooltip.
     */
    default boolean showEnergyTooltip(ItemStack stack) {
        return true;
    }

    /**
     * Whether RustedEnergyCore should render a charge bar overlay for this item in GUIs.
     */
    default boolean showEnergyBar(ItemStack stack) {
        RustedEnergyStorage storage = this.getEnergyStorage(stack);
        return storage != null && storage.getMaxEnergyStored() > 0;
    }

    /**
     * Foreground RGB color of the GUI energy bar.
     */
    default int getEnergyBarColor(ItemStack stack) {
        return RustedEnergy.DEFAULT_BAR_COLOR;
    }

    /**
     * Background RGB color of the GUI energy bar.
     */
    default int getEnergyBarBackgroundColor(ItemStack stack) {
        return RustedEnergy.DEFAULT_BAR_BACKGROUND_COLOR;
    }
}

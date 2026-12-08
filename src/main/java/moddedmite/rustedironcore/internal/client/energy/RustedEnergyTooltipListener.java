package moddedmite.rustedironcore.internal.client.energy;

import moddedmite.rustedironcore.api.energy.RustedEnergy;
import moddedmite.rustedironcore.api.energy.RustedEnergyItem;
import moddedmite.rustedironcore.api.energy.RustedEnergyStorage;
import moddedmite.rustedironcore.api.event.listener.ITooltipListener;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.EntityPlayer;
import net.minecraft.EnumChatFormatting;
import net.minecraft.ItemStack;
import net.minecraft.Slot;
import net.minecraft.StatCollector;

import java.util.List;

/**
 * Appends a formatted RustedEnergy (RE) capacity line to item tooltips when {@link RustedEnergy#find(ItemStack)}
 * exposes an energy storage.
 */
@Environment(EnvType.CLIENT)
public final class RustedEnergyTooltipListener implements ITooltipListener {

    @Override
    public void onTooltipTail(ItemStack stack, List<String> tooltip, EntityPlayer player, boolean detailed, Slot slot) {
        if (stack == null || tooltip == null) {
            return;
        }
        RustedEnergyStorage storage = RustedEnergy.find(stack);
        if (storage == null || storage.getMaxEnergyStored() <= 0) {
            return;
        }
        if (stack.getItem() instanceof RustedEnergyItem energyItem && !energyItem.showEnergyTooltip(stack)) {
            return;
        }

        int stored = Math.max(0, storage.getEnergyStored());
        int capacity = storage.getMaxEnergyStored();
        String storedText = detailed ? RustedEnergy.formatExact(stored) : RustedEnergy.formatEnergy(stored);
        String capacityText = detailed ? RustedEnergy.formatExact(capacity) : RustedEnergy.formatEnergy(capacity);
        String unit = StatCollector.func_94522_b("ric.energy.unit")
                ? StatCollector.translateToLocal("ric.energy.unit")
                : RustedEnergy.UNIT;
        String line = StatCollector.func_94522_b("ric.tooltip.energy")
                ? StatCollector.translateToLocalFormatted("ric.tooltip.energy", storedText, capacityText, unit)
                : RustedEnergy.NAME + ": " + storedText + " / " + capacityText + " " + unit;
        tooltip.add(EnumChatFormatting.AQUA + line);
    }
}

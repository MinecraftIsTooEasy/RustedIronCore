package moddedmite.rustedironcore.api.energy;

import net.minecraft.EnumFace;

/**
 * Convenience interface for {@link net.minecraft.TileEntity} or {@link net.minecraft.Block}
 * implementations that expose sided {@link RustedEnergyStorage}.
 */
public interface RustedEnergyProvider {

    /**
     * Returns the energy storage exposed on {@code side}, or {@code null} if inaccessible.
     *
     * @param side queried block face, or {@code null} for internal/non-directional access
     */
    RustedEnergyStorage getEnergyStorage(EnumFace side);
}

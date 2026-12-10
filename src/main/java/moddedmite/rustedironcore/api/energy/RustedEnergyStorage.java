package moddedmite.rustedironcore.api.energy;

/**
 * Core RustedEnergy (RE) storage contract using 32-bit integer precision.
 */
public interface RustedEnergyStorage {

    /**
     * Adds energy to the storage.
     *
     * @param maxReceive maximum amount of RE to insert (non-positive values return {@code 0})
     * @param simulate   if {@code true}, the insertion is only simulated without mutating state
     * @return amount of RE that was (or would have been) accepted
     */
    int receiveEnergy(int maxReceive, boolean simulate);

    /**
     * Removes energy from the storage.
     *
     * @param maxExtract maximum amount of RE to extract (non-positive values return {@code 0})
     * @param simulate   if {@code true}, the extraction is only simulated without mutating state
     * @return amount of RE that was (or would have been) extracted
     */
    int extractEnergy(int maxExtract, boolean simulate);

    /**
     * Returns the amount of RE currently stored.
     */
    int getEnergyStored();

    /**
     * Returns the maximum amount of RE this storage can hold.
     */
    int getMaxEnergyStored();

    /**
     * Returns whether energy can be extracted through this storage view.
     */
    boolean canExtract();

    /**
     * Returns whether energy can be inserted into this storage view.
     */
    boolean canReceive();

    default boolean isEmpty() {
        return this.getEnergyStored() <= 0;
    }

    default boolean isFull() {
        int max = this.getMaxEnergyStored();
        return max > 0 && this.getEnergyStored() >= max;
    }

    default float getFillRatio() {
        int max = this.getMaxEnergyStored();
        if (max <= 0) {
            return 0.0F;
        }
        return Math.max(0.0F, Math.min(1.0F, (float) this.getEnergyStored() / (float) max));
    }
}

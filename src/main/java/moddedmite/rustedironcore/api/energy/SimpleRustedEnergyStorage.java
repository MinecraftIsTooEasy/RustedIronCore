package moddedmite.rustedironcore.api.energy;

import net.minecraft.NBTTagCompound;

import java.util.Objects;

/**
 * Standard mutable {@link RustedEnergyStorage} implementation with overflow-safe math,
 * NBT serialization, internal machine helpers, and sided wrapper views.
 */
public class SimpleRustedEnergyStorage implements RustedEnergyStorage {

    public static final String DEFAULT_NBT_KEY = "ric_re";

    protected int energy;
    protected int capacity;
    protected int maxReceive;
    protected int maxExtract;
    private final Runnable onChanged;

    public SimpleRustedEnergyStorage(int capacity) {
        this(capacity, capacity, capacity, 0, null);
    }

    public SimpleRustedEnergyStorage(int capacity, int maxTransfer) {
        this(capacity, maxTransfer, maxTransfer, 0, null);
    }

    public SimpleRustedEnergyStorage(int capacity, int maxReceive, int maxExtract) {
        this(capacity, maxReceive, maxExtract, 0, null);
    }

    public SimpleRustedEnergyStorage(int capacity, int maxReceive, int maxExtract, int energy) {
        this(capacity, maxReceive, maxExtract, energy, null);
    }

    public SimpleRustedEnergyStorage(int capacity, int maxTransfer, Runnable onChanged) {
        this(capacity, maxTransfer, maxTransfer, 0, onChanged);
    }

    public SimpleRustedEnergyStorage(int capacity, int maxReceive, int maxExtract, int energy, Runnable onChanged) {
        this.capacity = Math.max(0, capacity);
        this.maxReceive = Math.max(0, maxReceive);
        this.maxExtract = Math.max(0, maxExtract);
        this.energy = clamp(energy, 0, this.capacity);
        this.onChanged = onChanged;
    }

    @Override
    public int receiveEnergy(int maxReceive, boolean simulate) {
        if (!this.canReceive() || maxReceive <= 0) {
            return 0;
        }
        int space = Math.max(0, this.capacity - this.energy);
        int accepted = Math.min(space, Math.min(this.maxReceive, maxReceive));
        if (!simulate && accepted > 0) {
            this.energy += accepted;
            this.onEnergyChanged();
        }
        return accepted;
    }

    @Override
    public int extractEnergy(int maxExtract, boolean simulate) {
        if (!this.canExtract() || maxExtract <= 0) {
            return 0;
        }
        int extracted = Math.min(this.energy, Math.min(this.maxExtract, maxExtract));
        if (!simulate && extracted > 0) {
            this.energy -= extracted;
            this.onEnergyChanged();
        }
        return extracted;
    }

    /**
     * Generates/inserts RE internally without enforcing external {@link #canReceive()} or {@link #maxReceive}.
     */
    public int receiveEnergyInternal(int maxReceive, boolean simulate) {
        if (maxReceive <= 0) {
            return 0;
        }
        int space = Math.max(0, this.capacity - this.energy);
        int accepted = Math.min(space, maxReceive);
        if (!simulate && accepted > 0) {
            this.energy += accepted;
            this.onEnergyChanged();
        }
        return accepted;
    }

    /**
     * Consumes/extracts RE internally without enforcing external {@link #canExtract()} or {@link #maxExtract}.
     */
    public int extractEnergyInternal(int maxExtract, boolean simulate) {
        if (maxExtract <= 0) {
            return 0;
        }
        int extracted = Math.min(this.energy, maxExtract);
        if (!simulate && extracted > 0) {
            this.energy -= extracted;
            this.onEnergyChanged();
        }
        return extracted;
    }

    @Override
    public int getEnergyStored() {
        return this.energy;
    }

    @Override
    public int getMaxEnergyStored() {
        return this.capacity;
    }

    @Override
    public boolean canExtract() {
        return this.maxExtract > 0;
    }

    @Override
    public boolean canReceive() {
        return this.maxReceive > 0 && this.capacity > 0;
    }

    public int getMaxReceive() {
        return this.maxReceive;
    }

    public int getMaxExtract() {
        return this.maxExtract;
    }

    public void setMaxReceive(int maxReceive) {
        this.maxReceive = Math.max(0, maxReceive);
    }

    public void setMaxExtract(int maxExtract) {
        this.maxExtract = Math.max(0, maxExtract);
    }

    public void setEnergy(int energy) {
        int clamped = clamp(energy, 0, this.capacity);
        if (clamped != this.energy) {
            this.energy = clamped;
            this.onEnergyChanged();
        }
    }

    public void setCapacity(int capacity) {
        this.capacity = Math.max(0, capacity);
        if (this.energy > this.capacity) {
            this.energy = this.capacity;
            this.onEnergyChanged();
        }
    }

    protected void onEnergyChanged() {
        if (this.onChanged != null) {
            this.onChanged.run();
        }
    }

    /**
     * Returns an insert-only view backed by this storage.
     */
    public RustedEnergyStorage asInsertOnly() {
        return new SidedView(this, true, false);
    }

    /**
     * Returns an extract-only view backed by this storage.
     */
    public RustedEnergyStorage asExtractOnly() {
        return new SidedView(this, false, true);
    }

    /**
     * Returns a read-only view backed by this storage.
     */
    public RustedEnergyStorage asReadOnly() {
        return new SidedView(this, false, false);
    }

    public void writeToNBT(NBTTagCompound tag) {
        this.writeToNBT(tag, DEFAULT_NBT_KEY);
    }

    public void writeToNBT(NBTTagCompound tag, String key) {
        Objects.requireNonNull(tag, "tag");
        Objects.requireNonNull(key, "key");
        tag.setInteger(key, this.energy);
    }

    public void readFromNBT(NBTTagCompound tag) {
        this.readFromNBT(tag, DEFAULT_NBT_KEY);
    }

    public void readFromNBT(NBTTagCompound tag, String key) {
        Objects.requireNonNull(tag, "tag");
        Objects.requireNonNull(key, "key");
        int loaded = tag.hasKey(key) ? tag.getInteger(key) : 0;
        this.energy = clamp(loaded, 0, this.capacity);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private record SidedView(RustedEnergyStorage delegate, boolean allowReceive, boolean allowExtract)
            implements RustedEnergyStorage {

        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            return this.allowReceive ? this.delegate.receiveEnergy(maxReceive, simulate) : 0;
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            return this.allowExtract ? this.delegate.extractEnergy(maxExtract, simulate) : 0;
        }

        @Override
        public int getEnergyStored() {
            return this.delegate.getEnergyStored();
        }

        @Override
        public int getMaxEnergyStored() {
            return this.delegate.getMaxEnergyStored();
        }

        @Override
        public boolean canExtract() {
            return this.allowExtract && this.delegate.canExtract();
        }

        @Override
        public boolean canReceive() {
            return this.allowReceive && this.delegate.canReceive();
        }
    }
}

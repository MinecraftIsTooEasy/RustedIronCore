package moddedmite.rustedironcore.api.energy;

import net.minecraft.ItemStack;
import net.minecraft.NBTTagCompound;

import java.util.Objects;

/**
 * {@link RustedEnergyStorage} backed by an {@link ItemStack}'s {@code NBTTagCompound}.
 * <p>
 * Energy is stored in NBT rather than {@code itemDamage} so MITE durability/repair/quality
 * semantics remain untouched. Mutations are refused when {@code stackSize != 1} to prevent
 * stack-splitting energy duplication exploits.
 */
public class ItemStackRustedEnergyStorage implements RustedEnergyStorage {

    public static final String DEFAULT_NBT_KEY = SimpleRustedEnergyStorage.DEFAULT_NBT_KEY;

    protected final ItemStack stack;
    protected final int capacity;
    protected final int maxReceive;
    protected final int maxExtract;
    protected final String nbtKey;

    public ItemStackRustedEnergyStorage(ItemStack stack, int capacity) {
        this(stack, capacity, capacity, capacity, DEFAULT_NBT_KEY);
    }

    public ItemStackRustedEnergyStorage(ItemStack stack, int capacity, int maxTransfer) {
        this(stack, capacity, maxTransfer, maxTransfer, DEFAULT_NBT_KEY);
    }

    public ItemStackRustedEnergyStorage(ItemStack stack, int capacity, int maxReceive, int maxExtract) {
        this(stack, capacity, maxReceive, maxExtract, DEFAULT_NBT_KEY);
    }

    public ItemStackRustedEnergyStorage(ItemStack stack, int capacity, int maxReceive, int maxExtract, String nbtKey) {
        this.stack = stack;
        this.capacity = Math.max(0, capacity);
        this.maxReceive = Math.max(0, maxReceive);
        this.maxExtract = Math.max(0, maxExtract);
        this.nbtKey = Objects.requireNonNull(nbtKey, "nbtKey");
    }

    protected boolean isModifiable() {
        return this.stack != null && this.stack.stackSize == 1;
    }

    @Override
    public int receiveEnergy(int maxReceive, boolean simulate) {
        if (!this.canReceive() || maxReceive <= 0) {
            return 0;
        }
        int stored = this.getEnergyStored();
        int space = Math.max(0, this.capacity - stored);
        int accepted = Math.min(space, Math.min(this.maxReceive, maxReceive));
        if (!simulate && accepted > 0) {
            this.setEnergyStored(stored + accepted);
        }
        return accepted;
    }

    @Override
    public int extractEnergy(int maxExtract, boolean simulate) {
        if (!this.canExtract() || maxExtract <= 0) {
            return 0;
        }
        int stored = this.getEnergyStored();
        int extracted = Math.min(stored, Math.min(this.maxExtract, maxExtract));
        if (!simulate && extracted > 0) {
            this.setEnergyStored(stored - extracted);
        }
        return extracted;
    }

    @Override
    public int getEnergyStored() {
        if (this.stack == null || !this.stack.hasTagCompound()) {
            return 0;
        }
        NBTTagCompound tag = this.stack.getTagCompound();
        if (tag == null || !tag.hasKey(this.nbtKey)) {
            return 0;
        }
        int stored = tag.getInteger(this.nbtKey);
        return Math.max(0, Math.min(this.capacity, stored));
    }

    @Override
    public int getMaxEnergyStored() {
        return this.capacity;
    }

    @Override
    public boolean canExtract() {
        return this.isModifiable() && this.maxExtract > 0;
    }

    @Override
    public boolean canReceive() {
        return this.isModifiable() && this.maxReceive > 0 && this.capacity > 0;
    }

    public void setEnergyStored(int energy) {
        if (this.stack == null) {
            return;
        }
        int clamped = Math.max(0, Math.min(this.capacity, energy));
        if (clamped <= 0) {
            if (!this.stack.hasTagCompound()) {
                return;
            }
            NBTTagCompound tag = this.stack.getTagCompound();
            if (tag != null && tag.hasKey(this.nbtKey)) {
                tag.removeTag(this.nbtKey);
                if (tag.hasNoTags()) {
                    this.stack.setTagCompound(null);
                }
            }
            return;
        }
        if (!this.stack.hasTagCompound()) {
            this.stack.setTagCompound(new NBTTagCompound());
        }
        NBTTagCompound tag = this.stack.getTagCompound();
        tag.setInteger(this.nbtKey, clamped);
    }
}

package moddedmite.rustedironcore.api.energy;

import moddedmite.rustedironcore.RustedIronCore;
import moddedmite.rustedironcore.api.lookup.BlockApiLookup;
import moddedmite.rustedironcore.api.lookup.ItemApiLookup;
import net.minecraft.EnumFace;
import net.minecraft.Item;
import net.minecraft.ItemStack;
import net.minecraft.ResourceLocation;
import net.minecraft.TileEntity;
import net.minecraft.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Central RustedEnergy (RE) entry point, capability lookups, transfer helpers, and formatting utilities.
 */
public final class RustedEnergy {

    public static final String NAME = "RustedEnergy";
    public static final String UNIT = "RE";
    public static final int DEFAULT_BAR_COLOR = 0x00D8FF;
    public static final int DEFAULT_BAR_BACKGROUND_COLOR = 0x002B36;

    public static final ResourceLocation BLOCK_LOOKUP_ID =
            new ResourceLocation(RustedIronCore.RESOURCE_NAMESPACE, "rusted_energy_sided", false);
    public static final ResourceLocation ITEM_LOOKUP_ID =
            new ResourceLocation(RustedIronCore.RESOURCE_NAMESPACE, "rusted_energy_item", false);

    public static final BlockApiLookup<RustedEnergyStorage, EnumFace> SIDED =
            BlockApiLookup.get(BLOCK_LOOKUP_ID, RustedEnergyStorage.class, EnumFace.class);
    public static final ItemApiLookup<RustedEnergyStorage, Void> ITEM =
            ItemApiLookup.get(ITEM_LOOKUP_ID, RustedEnergyStorage.class, Void.class);

    private static final AtomicBoolean INITIALIZED = new AtomicBoolean(false);

    static {
        init();
    }

    private RustedEnergy() {
    }

    /**
     * Ensures built-in fallback providers for {@link RustedEnergyProvider},
     * {@link RustedEnergyStorage}, and {@link RustedEnergyItem} are registered.
     */
    public static void init() {
        if (!INITIALIZED.compareAndSet(false, true)) {
            return;
        }
        SIDED.registerFallback((world, x, y, z, block, metadata, tileEntity, side) -> {
            if (tileEntity instanceof RustedEnergyProvider provider) {
                return provider.getEnergyStorage(side);
            }
            if (tileEntity instanceof RustedEnergyStorage storage) {
                return storage;
            }
            if (block instanceof RustedEnergyProvider provider) {
                return provider.getEnergyStorage(side);
            }
            return null;
        });
        ITEM.registerFallback((stack, context) -> {
            Item item = stack.getItem();
            if (item instanceof RustedEnergyItem energyItem) {
                return energyItem.getEnergyStorage(stack);
            }
            return null;
        });
    }

    public static RustedEnergyStorage find(World world, int x, int y, int z, EnumFace side) {
        return SIDED.find(world, x, y, z, side);
    }

    public static RustedEnergyStorage find(TileEntity tileEntity, EnumFace side) {
        if (tileEntity == null) {
            return null;
        }
        World world = tileEntity.getWorldObj();
        if (world != null) {
            return SIDED.find(
                    world,
                    tileEntity.xCoord,
                    tileEntity.yCoord,
                    tileEntity.zCoord,
                    tileEntity.getBlockType(),
                    tileEntity.blockMetadata,
                    tileEntity,
                    side
            );
        }
        if (tileEntity instanceof RustedEnergyProvider provider) {
            return provider.getEnergyStorage(side);
        }
        if (tileEntity instanceof RustedEnergyStorage storage) {
            return storage;
        }
        return null;
    }

    public static RustedEnergyStorage find(ItemStack stack) {
        return ITEM.find(stack, null);
    }

    public static boolean hasEnergy(ItemStack stack) {
        return find(stack) != null;
    }

    /**
     * Performs an atomic two-phase energy transfer from {@code from} to {@code to}.
     */
    public static int move(RustedEnergyStorage from, RustedEnergyStorage to, int maxAmount) {
        if (from == null || to == null || from == to || maxAmount <= 0 || !from.canExtract() || !to.canReceive()) {
            return 0;
        }
        int simulatedExtract = from.extractEnergy(maxAmount, true);
        if (simulatedExtract <= 0) {
            return 0;
        }
        int simulatedReceive = to.receiveEnergy(simulatedExtract, true);
        if (simulatedReceive <= 0) {
            return 0;
        }
        int extracted = from.extractEnergy(simulatedReceive, false);
        if (extracted <= 0) {
            return 0;
        }
        return to.receiveEnergy(extracted, false);
    }

    /**
     * Pushes up to {@code maxAmount} RE from {@code source} into the adjacent block on {@code side}.
     */
    public static int pushToSide(World world, int x, int y, int z, EnumFace side, RustedEnergyStorage source, int maxAmount) {
        if (world == null || world.isRemote || side == null || source == null || maxAmount <= 0 || !source.canExtract()) {
            return 0;
        }
        int nx = side.getNeighborX(x);
        int ny = side.getNeighborY(y);
        int nz = side.getNeighborZ(z);
        if (ny < 0 || ny >= 256 || !world.blockExists(nx, ny, nz)) {
            return 0;
        }
        RustedEnergyStorage target = find(world, nx, ny, nz, side.getOpposite());
        return move(source, target, maxAmount);
    }

    /**
     * Fairly distributes up to {@code maxTotal} RE from {@code source} to all adjacent blocks.
     */
    public static int pushToNeighbors(World world, int x, int y, int z, RustedEnergyStorage source, int maxTotal) {
        return pushToNeighbors(world, x, y, z, source, maxTotal, EnumFace.values());
    }

    /**
     * Fairly distributes up to {@code maxTotal} RE from {@code source} to adjacent blocks on {@code sides}.
     */
    public static int pushToNeighbors(World world, int x, int y, int z, RustedEnergyStorage source, int maxTotal, EnumFace... sides) {
        if (world == null || world.isRemote || source == null || maxTotal <= 0
                || sides == null || sides.length == 0 || !source.canExtract()) {
            return 0;
        }
        int available = source.extractEnergy(maxTotal, true);
        if (available <= 0) {
            return 0;
        }

        List<RustedEnergyStorage> targets = new ArrayList<>(sides.length);
        int seenSidesMask = 0;
        for (EnumFace side : sides) {
            if (side == null) {
                continue;
            }
            int bit = 1 << side.ordinal();
            if ((seenSidesMask & bit) != 0) {
                continue;
            }
            seenSidesMask |= bit;

            int nx = side.getNeighborX(x);
            int ny = side.getNeighborY(y);
            int nz = side.getNeighborZ(z);
            if (ny < 0 || ny >= 256 || !world.blockExists(nx, ny, nz)) {
                continue;
            }
            RustedEnergyStorage target = find(world, nx, ny, nz, side.getOpposite());
            if (target != null && target != source && target.canReceive() && target.receiveEnergy(available, true) > 0) {
                targets.add(target);
            }
        }
        if (targets.isEmpty()) {
            return 0;
        }

        int remaining = available;
        int totalPushed = 0;
        int remainingTargets = targets.size();
        for (RustedEnergyStorage target : targets) {
            if (remaining <= 0) {
                break;
            }
            int quota = remaining / remainingTargets;
            if (quota > 0) {
                int pushed = move(source, target, quota);
                remaining -= pushed;
                totalPushed += pushed;
            }
            remainingTargets--;
        }
        for (RustedEnergyStorage target : targets) {
            if (remaining <= 0) {
                break;
            }
            int pushed = move(source, target, remaining);
            remaining -= pushed;
            totalPushed += pushed;
        }
        return totalPushed;
    }

    /**
     * Computes a vanilla redstone comparator level ({@code 0..15}) from {@code storage}.
     */
    public static int getComparatorOutput(RustedEnergyStorage storage) {
        if (storage == null) {
            return 0;
        }
        int max = storage.getMaxEnergyStored();
        int stored = storage.getEnergyStored();
        if (max <= 0 || stored <= 0) {
            return 0;
        }
        int clamped = Math.min(stored, max);
        return Math.min(15, 1 + (int) Math.floor(((double) clamped / (double) max) * 14.0D));
    }

    /**
     * Formats an integer energy amount into a compact readable string (e.g. {@code 12.5k}, {@code 1.25M}).
     */
    public static String formatEnergy(int amount) {
        if (amount < 0) {
            return "-" + (amount == Integer.MIN_VALUE ? "2.15G" : formatEnergy(-amount));
        }
        if (amount < 1_000) {
            return Integer.toString(amount);
        }
        if (amount < 1_000_000) {
            return formatScaled(amount / 1_000.0D, "k");
        }
        if (amount < 1_000_000_000) {
            return formatScaled(amount / 1_000_000.0D, "M");
        }
        return formatScaled(amount / 1_000_000_000.0D, "G");
    }

    /**
     * Formats an exact integer energy amount with thousands separators.
     */
    public static String formatExact(int amount) {
        return String.format(Locale.ROOT, "%,d", amount);
    }

    /**
     * Formats {@code stored / capacity RE} in either compact or exact form.
     */
    public static String formatStorage(int stored, int capacity, boolean detailed) {
        String storedText = detailed ? formatExact(stored) : formatEnergy(stored);
        String capacityText = detailed ? formatExact(capacity) : formatEnergy(capacity);
        return storedText + " / " + capacityText + " " + UNIT;
    }

    private static String formatScaled(double value, String suffix) {
        String formatted = String.format(Locale.ROOT, value >= 100.0D ? "%.1f" : "%.2f", value);
        int dot = formatted.indexOf('.');
        if (dot >= 0) {
            int end = formatted.length();
            while (end > dot + 1 && formatted.charAt(end - 1) == '0') {
                end--;
            }
            if (end == dot + 1) {
                end = dot;
            }
            formatted = formatted.substring(0, end);
        }
        return formatted + suffix;
    }
}

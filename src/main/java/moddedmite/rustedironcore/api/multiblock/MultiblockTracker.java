package moddedmite.rustedironcore.api.multiblock;

import moddedmite.rustedironcore.internal.multiblock.MultiblockTrackerImpl;
import net.minecraft.ResourceLocation;
import net.minecraft.World;

import javax.annotation.Nullable;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

/**
 * Event-driven spatial index for active multiblock structures.
 * <p>
 * Authors register any arbitrary {@code owner} object alongside the world positions it occupies,
 * and receive block-change and chunk lifecycle callbacks without polling every tick.
 */
public final class MultiblockTracker {

    private MultiblockTracker() {
    }

    public static <T> MultiblockHandle<T> register(
            World world,
            T owner,
            Collection<BlockPos> positions,
            MultiblockListener listener
    ) {
        return register(world, owner, (ResourceLocation) null, positions, listener);
    }

    public static <T> MultiblockHandle<T> register(
            World world,
            T owner,
            @Nullable ResourceLocation patternId,
            Collection<BlockPos> positions,
            MultiblockListener listener
    ) {
        return MultiblockTrackerImpl.register(world, owner, patternId, positions, listener);
    }

    public static <T> MultiblockHandle<T> register(
            World world,
            T owner,
            MultiblockMatch match,
            MultiblockListener listener
    ) {
        return register(world, owner, null, match, listener);
    }

    public static <T> MultiblockHandle<T> register(
            World world,
            T owner,
            @Nullable ResourceLocation patternId,
            MultiblockMatch match,
            MultiblockListener listener
    ) {
        Objects.requireNonNull(match, "match");
        if (!match.isSuccess()) {
            throw new IllegalArgumentException("Cannot register a failed MultiblockMatch");
        }
        return register(world, owner, patternId, match.positions(), listener);
    }

    public static List<MultiblockHandle<?>> findAt(World world, int x, int y, int z) {
        return MultiblockTrackerImpl.findAt(world, x, y, z);
    }

    public static List<MultiblockHandle<?>> findAt(World world, BlockPos pos) {
        Objects.requireNonNull(pos, "pos");
        return findAt(world, pos.x(), pos.y(), pos.z());
    }

    public static <T> List<MultiblockHandle<T>> findAt(World world, BlockPos pos, Class<T> ownerType) {
        Objects.requireNonNull(pos, "pos");
        return MultiblockTrackerImpl.findAt(world, pos.x(), pos.y(), pos.z(), ownerType);
    }

    public static List<MultiblockHandle<?>> findInChunk(World world, int chunkX, int chunkZ) {
        return MultiblockTrackerImpl.findInChunk(world, chunkX, chunkZ);
    }

    public static Collection<MultiblockHandle<?>> getAll(World world) {
        return MultiblockTrackerImpl.getAll(world);
    }

    public static int count(World world) {
        return MultiblockTrackerImpl.count(world);
    }

    public static void clear(World world) {
        MultiblockTrackerImpl.clear(world);
    }
}

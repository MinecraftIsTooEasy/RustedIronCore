package moddedmite.rustedironcore.internal.multiblock;

import moddedmite.rustedironcore.api.event.Handlers;
import moddedmite.rustedironcore.api.event.listener.IChunkLoadListener;
import moddedmite.rustedironcore.api.multiblock.BlockPos;
import moddedmite.rustedironcore.api.multiblock.MultiblockHandle;
import moddedmite.rustedironcore.api.multiblock.MultiblockListener;
import net.minecraft.Chunk;
import net.minecraft.ResourceLocation;
import net.minecraft.World;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Global per-world registry for {@link moddedmite.rustedironcore.api.multiblock.MultiblockTracker}.
 */
public final class MultiblockTrackerImpl {

    private static final AtomicBoolean INITIALIZED = new AtomicBoolean(false);
    private static final AtomicLong NEXT_ID = new AtomicLong(1L);
    private static final Map<World, MultiblockWorldIndex> WORLD_INDEXES = new WeakHashMap<>();

    private MultiblockTrackerImpl() {
    }

    public static void init() {
        if (!INITIALIZED.compareAndSet(false, true)) {
            return;
        }
        Handlers.ChunkLoad.register(new IChunkLoadListener() {
            @Override
            public void onServerChunkLoad(Chunk chunk) {
                if (chunk == null || chunk.worldObj == null || chunk.worldObj.isRemote) {
                    return;
                }
                MultiblockWorldIndex index = getIndex(chunk.worldObj);
                if (index != null) {
                    index.onChunkLoaded(chunk.xPosition, chunk.zPosition);
                }
            }

            @Override
            public void onServerChunkUnload(Chunk chunk) {
                if (chunk == null || chunk.worldObj == null || chunk.worldObj.isRemote) {
                    return;
                }
                MultiblockWorldIndex index = getIndex(chunk.worldObj);
                if (index != null) {
                    index.onChunkUnloaded(chunk.xPosition, chunk.zPosition);
                }
            }
        });
    }

    public static <T> MultiblockHandle<T> register(
            World world,
            T owner,
            @Nullable ResourceLocation patternId,
            Collection<BlockPos> positions,
            MultiblockListener listener
    ) {
        Objects.requireNonNull(world, "world");
        return getOrCreateIndex(world).register(owner, patternId, positions, listener);
    }

    public static boolean hasTracked(@Nullable World world) {
        if (world == null) {
            return false;
        }
        MultiblockWorldIndex index = getIndex(world);
        return index != null && !index.isEmpty();
    }

    public static List<MultiblockHandle<?>> findAt(@Nullable World world, int x, int y, int z) {
        MultiblockWorldIndex index = getIndex(world);
        return index == null ? List.of() : index.findAt(x, y, z);
    }

    public static <T> List<MultiblockHandle<T>> findAt(@Nullable World world, int x, int y, int z, Class<T> ownerType) {
        MultiblockWorldIndex index = getIndex(world);
        return index == null ? List.of() : index.findAt(x, y, z, ownerType);
    }

    public static List<MultiblockHandle<?>> findInChunk(@Nullable World world, int chunkX, int chunkZ) {
        MultiblockWorldIndex index = getIndex(world);
        return index == null ? List.of() : index.findInChunk(chunkX, chunkZ);
    }

    public static Collection<MultiblockHandle<?>> getAll(@Nullable World world) {
        MultiblockWorldIndex index = getIndex(world);
        return index == null ? List.of() : index.getAll();
    }

    public static int count(@Nullable World world) {
        MultiblockWorldIndex index = getIndex(world);
        return index == null ? 0 : index.count();
    }

    public static void clear(@Nullable World world) {
        if (world == null) {
            return;
        }
        MultiblockWorldIndex index;
        synchronized (WORLD_INDEXES) {
            index = WORLD_INDEXES.remove(world);
        }
        if (index != null) {
            index.clear();
        }
    }

    public static void onBlockChanged(
            World world,
            int x,
            int y,
            int z,
            int oldBlockId,
            int oldMeta,
            int newBlockId,
            int newMeta
    ) {
        MultiblockWorldIndex index = getIndex(world);
        if (index != null) {
            index.onBlockChanged(x, y, z, oldBlockId, oldMeta, newBlockId, newMeta);
        }
    }

    public static void onServerTick() {
        List<MultiblockWorldIndex> snapshot = snapshotIndexes();
        for (MultiblockWorldIndex index : snapshot) {
            index.flushDirty();
        }
    }

    public static void clearAll() {
        List<MultiblockWorldIndex> snapshot;
        synchronized (WORLD_INDEXES) {
            if (WORLD_INDEXES.isEmpty()) {
                return;
            }
            snapshot = new ArrayList<>(WORLD_INDEXES.values());
            WORLD_INDEXES.clear();
        }
        for (MultiblockWorldIndex index : snapshot) {
            index.clear();
        }
    }

    public static List<WorldStats> getAllWorldStats() {
        List<WorldStats> stats = new ArrayList<>();
        synchronized (WORLD_INDEXES) {
            for (Map.Entry<World, MultiblockWorldIndex> entry : WORLD_INDEXES.entrySet()) {
                World world = entry.getKey();
                MultiblockWorldIndex index = entry.getValue();
                if (world != null && index != null && !index.isEmpty()) {
                    int dimId = world.provider != null ? world.provider.dimensionId : 0;
                    stats.add(new WorldStats(dimId, index.count(), index.pendingDirtyCount()));
                }
            }
        }
        return stats;
    }

    @Nullable
    private static MultiblockWorldIndex getIndex(@Nullable World world) {
        if (world == null) {
            return null;
        }
        synchronized (WORLD_INDEXES) {
            return WORLD_INDEXES.get(world);
        }
    }

    private static MultiblockWorldIndex getOrCreateIndex(World world) {
        synchronized (WORLD_INDEXES) {
            return WORLD_INDEXES.computeIfAbsent(world, w -> new MultiblockWorldIndex(w, NEXT_ID));
        }
    }

    private static List<MultiblockWorldIndex> snapshotIndexes() {
        synchronized (WORLD_INDEXES) {
            if (WORLD_INDEXES.isEmpty()) {
                return List.of();
            }
            return new ArrayList<>(WORLD_INDEXES.values());
        }
    }

    public record WorldStats(int dimensionId, int handleCount, int pendingDirtyCount) {
    }
}

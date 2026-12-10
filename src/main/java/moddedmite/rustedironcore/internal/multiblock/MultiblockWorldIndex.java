package moddedmite.rustedironcore.internal.multiblock;

import moddedmite.rustedironcore.api.multiblock.BlockPos;
import moddedmite.rustedironcore.api.multiblock.MultiblockHandle;
import moddedmite.rustedironcore.api.multiblock.MultiblockListener;
import net.minecraft.ResourceLocation;
import net.minecraft.World;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Per-world spatial index backing {@link moddedmite.rustedironcore.api.multiblock.MultiblockTracker}.
 */
public final class MultiblockWorldIndex {

    @Nullable
    private final World world;
    private final AtomicLong idGenerator;
    private final Map<Long, List<HandleImpl<?>>> byPos = new HashMap<>();
    private final Map<Long, Set<HandleImpl<?>>> byChunk = new HashMap<>();
    private final Map<Long, HandleImpl<?>> byId = new LinkedHashMap<>();
    private final Map<HandleImpl<?>, Set<BlockPos>> dirtyQueue = new LinkedHashMap<>();

    public MultiblockWorldIndex(@Nullable World world, AtomicLong idGenerator) {
        this.world = world;
        this.idGenerator = Objects.requireNonNull(idGenerator, "idGenerator");
    }

    public synchronized <T> MultiblockHandle<T> register(
            T owner,
            @Nullable ResourceLocation patternId,
            Collection<BlockPos> positions,
            MultiblockListener listener
    ) {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(positions, "positions");
        Objects.requireNonNull(listener, "listener");
        if (positions.isEmpty()) {
            throw new IllegalArgumentException("Multiblock footprint must contain at least one position");
        }
        long id = this.idGenerator.getAndIncrement();
        HandleImpl<T> handle = new HandleImpl<>(this, id, this.world, owner, patternId, listener);
        handle.setFootprintLocked(positions);
        this.byId.put(id, handle);
        this.indexHandleLocked(handle);
        return handle;
    }

    public synchronized boolean isEmpty() {
        return this.byId.isEmpty();
    }

    public synchronized int count() {
        return this.byId.size();
    }

    public synchronized int pendingDirtyCount() {
        return this.dirtyQueue.size();
    }

    public synchronized List<MultiblockHandle<?>> findAt(int x, int y, int z) {
        List<HandleImpl<?>> list = this.byPos.get(BlockPos.packLong(x, y, z));
        if (list == null || list.isEmpty()) {
            return List.of();
        }
        return new ArrayList<>(list);
    }

    public synchronized <T> List<MultiblockHandle<T>> findAt(int x, int y, int z, Class<T> ownerType) {
        Objects.requireNonNull(ownerType, "ownerType");
        List<HandleImpl<?>> list = this.byPos.get(BlockPos.packLong(x, y, z));
        if (list == null || list.isEmpty()) {
            return List.of();
        }
        List<MultiblockHandle<T>> matches = new ArrayList<>(list.size());
        for (HandleImpl<?> handle : list) {
            if (ownerType.isInstance(handle.owner())) {
                @SuppressWarnings("unchecked")
                MultiblockHandle<T> typed = (MultiblockHandle<T>) handle;
                matches.add(typed);
            }
        }
        return Collections.unmodifiableList(matches);
    }

    public synchronized List<MultiblockHandle<?>> findInChunk(int chunkX, int chunkZ) {
        Set<HandleImpl<?>> set = this.byChunk.get(BlockPos.packChunk(chunkX, chunkZ));
        if (set == null || set.isEmpty()) {
            return List.of();
        }
        return new ArrayList<>(set);
    }

    public synchronized Collection<MultiblockHandle<?>> getAll() {
        if (this.byId.isEmpty()) {
            return List.of();
        }
        return new ArrayList<>(this.byId.values());
    }

    public void onBlockChanged(int x, int y, int z, int oldBlockId, int oldMeta, int newBlockId, int newMeta) {
        if (oldBlockId == newBlockId && oldMeta == newMeta) {
            return;
        }
        long posKey = BlockPos.packLong(x, y, z);
        List<HandleImpl<?>> snapshot;
        BlockPos pos;
        synchronized (this) {
            List<HandleImpl<?>> matched = this.byPos.get(posKey);
            if (matched == null || matched.isEmpty()) {
                return;
            }
            snapshot = new ArrayList<>(matched);
            pos = new BlockPos(x, y, z);
            for (HandleImpl<?> handle : snapshot) {
                if (handle.registered) {
                    this.dirtyQueue.computeIfAbsent(handle, ignored -> new LinkedHashSet<>()).add(pos);
                }
            }
        }

        for (HandleImpl<?> handle : snapshot) {
            if (handle.isRegistered()) {
                handle.listener.onBlockChanged(handle, this.world, pos, oldBlockId, oldMeta, newBlockId, newMeta);
            }
        }
    }

    public void flushDirty() {
        List<DirtyEntry> snapshot;
        synchronized (this) {
            if (this.dirtyQueue.isEmpty()) {
                return;
            }
            snapshot = new ArrayList<>(this.dirtyQueue.size());
            for (Map.Entry<HandleImpl<?>, Set<BlockPos>> entry : this.dirtyQueue.entrySet()) {
                HandleImpl<?> handle = entry.getKey();
                if (handle.registered && !entry.getValue().isEmpty()) {
                    snapshot.add(new DirtyEntry(handle, Collections.unmodifiableSet(new LinkedHashSet<>(entry.getValue()))));
                }
            }
            this.dirtyQueue.clear();
        }

        for (DirtyEntry entry : snapshot) {
            if (entry.handle.isRegistered()) {
                entry.handle.listener.onDirty(entry.handle, this.world, entry.changedPositions);
            }
        }
    }

    public void onChunkUnloaded(int chunkX, int chunkZ) {
        List<HandleImpl<?>> snapshot = this.snapshotChunk(chunkX, chunkZ);
        for (HandleImpl<?> handle : snapshot) {
            if (handle.isRegistered()) {
                handle.listener.onChunkUnloaded(handle, this.world, chunkX, chunkZ);
            }
        }
    }

    public void onChunkLoaded(int chunkX, int chunkZ) {
        List<HandleImpl<?>> snapshot = this.snapshotChunk(chunkX, chunkZ);
        for (HandleImpl<?> handle : snapshot) {
            if (handle.isRegistered()) {
                handle.listener.onChunkLoaded(handle, this.world, chunkX, chunkZ);
            }
        }
    }

    public void clear() {
        List<HandleImpl<?>> snapshot;
        synchronized (this) {
            if (this.byId.isEmpty()) {
                return;
            }
            snapshot = new ArrayList<>(this.byId.values());
            for (HandleImpl<?> handle : snapshot) {
                handle.registered = false;
            }
            this.byPos.clear();
            this.byChunk.clear();
            this.byId.clear();
            this.dirtyQueue.clear();
        }
        for (HandleImpl<?> handle : snapshot) {
            handle.listener.onUnregistered(handle);
        }
    }

    private synchronized List<HandleImpl<?>> snapshotChunk(int chunkX, int chunkZ) {
        Set<HandleImpl<?>> set = this.byChunk.get(BlockPos.packChunk(chunkX, chunkZ));
        if (set == null || set.isEmpty()) {
            return List.of();
        }
        return new ArrayList<>(set);
    }

    private void updateHandlePositions(HandleImpl<?> handle, Collection<BlockPos> newPositions) {
        Objects.requireNonNull(newPositions, "newPositions");
        if (newPositions.isEmpty()) {
            throw new IllegalArgumentException("Multiblock footprint must contain at least one position");
        }
        synchronized (this) {
            if (!handle.registered) {
                throw new IllegalStateException("Cannot update positions of an unregistered MultiblockHandle");
            }
            this.deindexHandleLocked(handle);
            handle.setFootprintLocked(newPositions);
            this.indexHandleLocked(handle);
            this.dirtyQueue.remove(handle);
        }
    }

    private void unregisterHandle(HandleImpl<?> handle) {
        synchronized (this) {
            if (!handle.registered) {
                return;
            }
            handle.registered = false;
            this.deindexHandleLocked(handle);
            this.byId.remove(handle.id);
            this.dirtyQueue.remove(handle);
        }
        handle.listener.onUnregistered(handle);
    }

    private void indexHandleLocked(HandleImpl<?> handle) {
        for (BlockPos pos : handle.positions) {
            this.byPos.computeIfAbsent(pos.toLong(), ignored -> new ArrayList<>(1)).add(handle);
        }
        for (long chunkKey : handle.chunkKeys) {
            this.byChunk.computeIfAbsent(chunkKey, ignored -> new LinkedHashSet<>()).add(handle);
        }
    }

    private void deindexHandleLocked(HandleImpl<?> handle) {
        for (BlockPos pos : handle.positions) {
            long posKey = pos.toLong();
            List<HandleImpl<?>> list = this.byPos.get(posKey);
            if (list != null) {
                list.remove(handle);
                if (list.isEmpty()) {
                    this.byPos.remove(posKey);
                }
            }
        }
        for (long chunkKey : handle.chunkKeys) {
            Set<HandleImpl<?>> set = this.byChunk.get(chunkKey);
            if (set != null) {
                set.remove(handle);
                if (set.isEmpty()) {
                    this.byChunk.remove(chunkKey);
                }
            }
        }
    }

    private record DirtyEntry(HandleImpl<?> handle, Set<BlockPos> changedPositions) {
    }

    private static final class HandleImpl<T> implements MultiblockHandle<T> {
        private final MultiblockWorldIndex index;
        private final long id;
        @Nullable
        private final World world;
        private final T owner;
        @Nullable
        private final ResourceLocation patternId;
        private final MultiblockListener listener;
        private volatile boolean registered = true;
        private Set<BlockPos> positions = Set.of();
        private Set<Long> chunkKeys = Set.of();
        private BlockPos minPos = BlockPos.ORIGIN;
        private BlockPos maxPos = BlockPos.ORIGIN;

        private HandleImpl(
                MultiblockWorldIndex index,
                long id,
                @Nullable World world,
                T owner,
                @Nullable ResourceLocation patternId,
                MultiblockListener listener
        ) {
            this.index = index;
            this.id = id;
            this.world = world;
            this.owner = owner;
            this.patternId = patternId;
            this.listener = listener;
        }

        private void setFootprintLocked(Collection<BlockPos> newPositions) {
            Set<BlockPos> posSet = new LinkedHashSet<>(newPositions.size());
            Set<Long> chunks = new LinkedHashSet<>();
            BlockPos min = null;
            BlockPos max = null;
            for (BlockPos pos : newPositions) {
                Objects.requireNonNull(pos, "position");
                posSet.add(pos);
                chunks.add(pos.chunkKey());
                min = min == null ? pos : BlockPos.min(min, pos);
                max = max == null ? pos : BlockPos.max(max, pos);
            }
            this.positions = Collections.unmodifiableSet(posSet);
            this.chunkKeys = Collections.unmodifiableSet(chunks);
            this.minPos = min;
            this.maxPos = max;
        }

        @Override
        public long id() {
            return this.id;
        }

        @Nullable
        @Override
        public World world() {
            return this.world;
        }

        @Override
        public T owner() {
            return this.owner;
        }

        @Nullable
        @Override
        public ResourceLocation patternId() {
            return this.patternId;
        }

        @Override
        public Set<BlockPos> positions() {
            return this.positions;
        }

        @Override
        public Set<Long> chunkKeys() {
            return this.chunkKeys;
        }

        @Override
        public BlockPos minPos() {
            return this.minPos;
        }

        @Override
        public BlockPos maxPos() {
            return this.maxPos;
        }

        @Override
        public boolean isRegistered() {
            return this.registered;
        }

        @Override
        public void updatePositions(Collection<BlockPos> newPositions) {
            this.index.updateHandlePositions(this, newPositions);
        }

        @Override
        public void unregister() {
            this.index.unregisterHandle(this);
        }
    }
}

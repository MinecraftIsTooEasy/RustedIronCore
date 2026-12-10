package moddedmite.rustedironcore.api.multiblock;

import net.minecraft.World;

import java.util.Set;

/**
 * Callback interface invoked when a tracked multiblock experiences block changes,
 * chunk unload/load transitions, or unregistration.
 */
public interface MultiblockListener {

    MultiblockListener NO_OP = new MultiblockListener() {
    };

    /**
     * Invoked immediately on the server when a tracked block position changes ID or metadata.
     */
    default void onBlockChanged(
            MultiblockHandle<?> handle,
            World world,
            BlockPos pos,
            int oldBlockId,
            int oldMeta,
            int newBlockId,
            int newMeta
    ) {
    }

    /**
     * Invoked once at the end of the server tick with all deduplicated block positions
     * that changed within this multiblock during the tick.
     */
    default void onDirty(MultiblockHandle<?> handle, World world, Set<BlockPos> changedPositions) {
    }

    /**
     * Invoked when any chunk overlapped by this multiblock unloads on the server.
     */
    default void onChunkUnloaded(MultiblockHandle<?> handle, World world, int chunkX, int chunkZ) {
    }

    /**
     * Invoked when any chunk overlapped by this multiblock finishes loading on the server.
     */
    default void onChunkLoaded(MultiblockHandle<?> handle, World world, int chunkX, int chunkZ) {
    }

    /**
     * Invoked when this handle is removed from the spatial tracker.
     */
    default void onUnregistered(MultiblockHandle<?> handle) {
    }
}

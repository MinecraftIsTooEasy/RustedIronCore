package moddedmite.rustedironcore.api.multiblock;

import net.minecraft.ResourceLocation;
import net.minecraft.World;

import javax.annotation.Nullable;
import java.util.Collection;
import java.util.Set;

/**
 * Registration handle for an active multiblock tracked by {@link MultiblockTracker}.
 *
 * @param <T> arbitrary author-defined owner type (TileEntity, manager object, UUID, etc.)
 */
public interface MultiblockHandle<T> {

    long id();

    @Nullable
    World world();

    T owner();

    @Nullable
    ResourceLocation patternId();

    Set<BlockPos> positions();

    Set<Long> chunkKeys();

    BlockPos minPos();

    BlockPos maxPos();

    boolean isRegistered();

    /**
     * Replaces the tracked footprint of this multiblock without changing its {@link #id()} or {@link #owner()}.
     */
    void updatePositions(Collection<BlockPos> newPositions);

    /**
     * Unregisters this multiblock from spatial and chunk tracking. Idempotent.
     */
    void unregister();
}

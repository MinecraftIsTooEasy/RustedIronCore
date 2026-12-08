package moddedmite.rustedironcore.api.multiblock;

import net.minecraft.World;

/**
 * Open validation contract for custom or dynamic multiblocks (BFS flood-fill, resizable boxes, or declarative patterns).
 */
@FunctionalInterface
public interface MultiblockValidator {

    MultiblockMatch validate(BlockView view, BlockPos origin);

    default MultiblockMatch validate(World world, int x, int y, int z) {
        return this.validate(BlockView.of(world), new BlockPos(x, y, z));
    }
}

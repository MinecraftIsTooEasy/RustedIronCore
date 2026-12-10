package moddedmite.rustedironcore.api.multiblock;

import net.minecraft.TileEntity;
import net.minecraft.World;

import javax.annotation.Nullable;
import java.util.Objects;

/**
 * Read-only block lookup abstraction over a {@link World} or an arbitrary synthetic test/schematic source.
 */
public interface BlockView {

    boolean isLoaded(int x, int y, int z);

    int getBlockId(int x, int y, int z);

    int getBlockMetadata(int x, int y, int z);

    @Nullable
    TileEntity getTileEntity(int x, int y, int z);

    @Nullable
    default World world() {
        return null;
    }

    default boolean isLoaded(BlockPos pos) {
        Objects.requireNonNull(pos, "pos");
        return this.isLoaded(pos.x(), pos.y(), pos.z());
    }

    default int getBlockId(BlockPos pos) {
        Objects.requireNonNull(pos, "pos");
        return this.getBlockId(pos.x(), pos.y(), pos.z());
    }

    default int getBlockMetadata(BlockPos pos) {
        Objects.requireNonNull(pos, "pos");
        return this.getBlockMetadata(pos.x(), pos.y(), pos.z());
    }

    @Nullable
    default TileEntity getTileEntity(BlockPos pos) {
        Objects.requireNonNull(pos, "pos");
        return this.getTileEntity(pos.x(), pos.y(), pos.z());
    }

    static BlockView of(World world) {
        Objects.requireNonNull(world, "world");
        return new BlockView() {
            @Override
            public boolean isLoaded(int x, int y, int z) {
                return y >= 0 && y < 256 && world.blockExists(x, y, z);
            }

            @Override
            public int getBlockId(int x, int y, int z) {
                return world.getBlockId(x, y, z);
            }

            @Override
            public int getBlockMetadata(int x, int y, int z) {
                return world.getBlockMetadata(x, y, z);
            }

            @Nullable
            @Override
            public TileEntity getTileEntity(int x, int y, int z) {
                return world.getBlockTileEntity(x, y, z);
            }

            @Override
            public World world() {
                return world;
            }
        };
    }
}

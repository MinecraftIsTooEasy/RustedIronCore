package moddedmite.rustedironcore.api.multiblock;

import net.minecraft.ChunkCoordinates;
import net.minecraft.EnumFace;

import java.util.Objects;

/**
 * Immutable 3D integer block coordinate with compact 64-bit world and chunk packing helpers.
 */
public record BlockPos(int x, int y, int z) {

    public static final BlockPos ORIGIN = new BlockPos(0, 0, 0);

    private static final int NUM_X_BITS = 26;
    private static final int NUM_Z_BITS = NUM_X_BITS;
    private static final int NUM_Y_BITS = 64 - NUM_X_BITS - NUM_Z_BITS; // 12
    private static final long X_MASK = (1L << NUM_X_BITS) - 1L;
    private static final long Y_MASK = (1L << NUM_Y_BITS) - 1L;
    private static final long Z_MASK = (1L << NUM_Z_BITS) - 1L;
    private static final int Y_OFFSET = 0;
    private static final int Z_OFFSET = NUM_Y_BITS;
    private static final int X_OFFSET = NUM_Y_BITS + NUM_Z_BITS;

    public BlockPos offset(int dx, int dy, int dz) {
        return dx == 0 && dy == 0 && dz == 0 ? this : new BlockPos(this.x + dx, this.y + dy, this.z + dz);
    }

    public BlockPos offset(EnumFace face) {
        return this.offset(face, 1);
    }

    public BlockPos offset(EnumFace face, int distance) {
        Objects.requireNonNull(face, "face");
        if (distance == 0) {
            return this;
        }
        int dx = face.getNeighborX(0) * distance;
        int dy = face.getNeighborY(0) * distance;
        int dz = face.getNeighborZ(0) * distance;
        return new BlockPos(this.x + dx, this.y + dy, this.z + dz);
    }

    public BlockPos add(BlockPos other) {
        Objects.requireNonNull(other, "other");
        return this.offset(other.x, other.y, other.z);
    }

    public BlockPos subtract(BlockPos other) {
        Objects.requireNonNull(other, "other");
        return this.offset(-other.x, -other.y, -other.z);
    }

    public int chunkX() {
        return this.x >> 4;
    }

    public int chunkZ() {
        return this.z >> 4;
    }

    public long chunkKey() {
        return packChunk(this.chunkX(), this.chunkZ());
    }

    public long toLong() {
        return packLong(this.x, this.y, this.z);
    }

    public ChunkCoordinates toChunkCoordinates() {
        return new ChunkCoordinates(this.x, this.y, this.z);
    }

    public String toShortString() {
        return this.x + ", " + this.y + ", " + this.z;
    }

    public static BlockPos min(BlockPos a, BlockPos b) {
        Objects.requireNonNull(a, "a");
        Objects.requireNonNull(b, "b");
        return new BlockPos(Math.min(a.x, b.x), Math.min(a.y, b.y), Math.min(a.z, b.z));
    }

    public static BlockPos max(BlockPos a, BlockPos b) {
        Objects.requireNonNull(a, "a");
        Objects.requireNonNull(b, "b");
        return new BlockPos(Math.max(a.x, b.x), Math.max(a.y, b.y), Math.max(a.z, b.z));
    }

    public static BlockPos fromChunkCoordinates(ChunkCoordinates coords) {
        Objects.requireNonNull(coords, "coords");
        return new BlockPos(coords.posX, coords.posY, coords.posZ);
    }

    public static long packLong(int x, int y, int z) {
        return ((long) x & X_MASK) << X_OFFSET
                | ((long) z & Z_MASK) << Z_OFFSET
                | ((long) y & Y_MASK) << Y_OFFSET;
    }

    public static BlockPos fromLong(long packed) {
        int x = (int) (packed >> X_OFFSET);
        int y = (int) (packed << (64 - NUM_Y_BITS) >> (64 - NUM_Y_BITS));
        int z = (int) (packed << (64 - X_OFFSET) >> (64 - NUM_Z_BITS));
        return new BlockPos(x, y, z);
    }

    public static long packChunk(int chunkX, int chunkZ) {
        return ((long) chunkX << 32) | (chunkZ & 0xFFFFFFFFL);
    }

    public static int unpackChunkX(long chunkKey) {
        return (int) (chunkKey >> 32);
    }

    public static int unpackChunkZ(long chunkKey) {
        return (int) chunkKey;
    }
}

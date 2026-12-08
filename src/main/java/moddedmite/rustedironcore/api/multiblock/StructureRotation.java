package moddedmite.rustedironcore.api.multiblock;

import net.minecraft.EnumFace;

import java.util.Objects;

/**
 * 90-degree horizontal rotations around the Y axis (top-down clockwise).
 */
public enum StructureRotation {
    NONE,
    CLOCKWISE_90,
    CLOCKWISE_180,
    COUNTERCLOCKWISE_90;

    public BlockPos rotate(BlockPos pos) {
        Objects.requireNonNull(pos, "pos");
        return this.rotate(pos.x(), pos.y(), pos.z());
    }

    public BlockPos rotate(int x, int y, int z) {
        return switch (this) {
            case NONE -> new BlockPos(x, y, z);
            case CLOCKWISE_90 -> new BlockPos(-z, y, x);
            case CLOCKWISE_180 -> new BlockPos(-x, y, -z);
            case COUNTERCLOCKWISE_90 -> new BlockPos(z, y, -x);
        };
    }

    public StructureRotation inverse() {
        return switch (this) {
            case NONE -> NONE;
            case CLOCKWISE_90 -> COUNTERCLOCKWISE_90;
            case CLOCKWISE_180 -> CLOCKWISE_180;
            case COUNTERCLOCKWISE_90 -> CLOCKWISE_90;
        };
    }

    public StructureRotation then(StructureRotation after) {
        Objects.requireNonNull(after, "after");
        int sum = (this.ordinal() + after.ordinal()) & 3;
        return values()[sum];
    }

    public EnumFace rotate(EnumFace face) {
        Objects.requireNonNull(face, "face");
        if (face.isTopOrBottom()) {
            return face;
        }
        return switch (this) {
            case NONE -> face;
            case CLOCKWISE_90 -> switch (face) {
                case NORTH -> EnumFace.EAST;
                case EAST -> EnumFace.SOUTH;
                case SOUTH -> EnumFace.WEST;
                case WEST -> EnumFace.NORTH;
                default -> face;
            };
            case CLOCKWISE_180 -> face.getOpposite();
            case COUNTERCLOCKWISE_90 -> switch (face) {
                case NORTH -> EnumFace.WEST;
                case WEST -> EnumFace.SOUTH;
                case SOUTH -> EnumFace.EAST;
                case EAST -> EnumFace.NORTH;
                default -> face;
            };
        };
    }

    /**
     * Returns the rotation needed to orient a {@link EnumFace#NORTH}-facing template toward {@code facing}.
     */
    public static StructureRotation fromHorizontalFace(EnumFace facing) {
        Objects.requireNonNull(facing, "facing");
        return switch (facing) {
            case NORTH -> NONE;
            case EAST -> CLOCKWISE_90;
            case SOUTH -> CLOCKWISE_180;
            case WEST -> COUNTERCLOCKWISE_90;
            default -> throw new IllegalArgumentException("Expected horizontal face, got: " + facing);
        };
    }

    /**
     * Returns the rotation mapping horizontal face {@code from} to horizontal face {@code to}.
     */
    public static StructureRotation fromFaces(EnumFace from, EnumFace to) {
        int steps = (horizontalIndex(to) - horizontalIndex(from)) & 3;
        return values()[steps];
    }

    private static int horizontalIndex(EnumFace face) {
        Objects.requireNonNull(face, "face");
        return switch (face) {
            case NORTH -> 0;
            case EAST -> 1;
            case SOUTH -> 2;
            case WEST -> 3;
            default -> throw new IllegalArgumentException("Expected horizontal face, got: " + face);
        };
    }
}

package moddedmite.rustedironcore.api.multiblock;

import net.minecraft.EnumFace;

import java.util.Objects;

/**
 * Horizontal axis mirror modes across X (left-right) or Z (front-back).
 */
public enum StructureMirror {
    NONE,
    LEFT_RIGHT,
    FRONT_BACK;

    public BlockPos mirror(BlockPos pos) {
        Objects.requireNonNull(pos, "pos");
        return this.mirror(pos.x(), pos.y(), pos.z());
    }

    public BlockPos mirror(int x, int y, int z) {
        return switch (this) {
            case NONE -> new BlockPos(x, y, z);
            case LEFT_RIGHT -> new BlockPos(-x, y, z);
            case FRONT_BACK -> new BlockPos(x, y, -z);
        };
    }

    public EnumFace mirror(EnumFace face) {
        Objects.requireNonNull(face, "face");
        return switch (this) {
            case NONE -> face;
            case LEFT_RIGHT -> face.isEastOrWest() ? face.getOpposite() : face;
            case FRONT_BACK -> face.isNorthOrSouth() ? face.getOpposite() : face;
        };
    }
}

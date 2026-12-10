package moddedmite.rustedironcore.api.multiblock;

import net.minecraft.EnumFace;

import java.util.List;
import java.util.Objects;

/**
 * Isometric horizontal transform composed of {@link StructureMirror} followed by {@link StructureRotation}.
 */
public record StructureTransform(StructureRotation rotation, StructureMirror mirror) {

    public static final StructureTransform IDENTITY = new StructureTransform(StructureRotation.NONE, StructureMirror.NONE);

    /**
     * All 4 unmirrored horizontal rotations.
     */
    public static final List<StructureTransform> HORIZONTAL_ROTATIONS = List.of(
            new StructureTransform(StructureRotation.NONE, StructureMirror.NONE),
            new StructureTransform(StructureRotation.CLOCKWISE_90, StructureMirror.NONE),
            new StructureTransform(StructureRotation.CLOCKWISE_180, StructureMirror.NONE),
            new StructureTransform(StructureRotation.COUNTERCLOCKWISE_90, StructureMirror.NONE)
    );

    /**
     * All 8 distinct horizontal isometric transforms (4 rotations x {NONE, LEFT_RIGHT}).
     */
    public static final List<StructureTransform> ALL_HORIZONTAL = List.of(
            new StructureTransform(StructureRotation.NONE, StructureMirror.NONE),
            new StructureTransform(StructureRotation.CLOCKWISE_90, StructureMirror.NONE),
            new StructureTransform(StructureRotation.CLOCKWISE_180, StructureMirror.NONE),
            new StructureTransform(StructureRotation.COUNTERCLOCKWISE_90, StructureMirror.NONE),
            new StructureTransform(StructureRotation.NONE, StructureMirror.LEFT_RIGHT),
            new StructureTransform(StructureRotation.CLOCKWISE_90, StructureMirror.LEFT_RIGHT),
            new StructureTransform(StructureRotation.CLOCKWISE_180, StructureMirror.LEFT_RIGHT),
            new StructureTransform(StructureRotation.COUNTERCLOCKWISE_90, StructureMirror.LEFT_RIGHT)
    );

    public StructureTransform {
        Objects.requireNonNull(rotation, "rotation");
        Objects.requireNonNull(mirror, "mirror");
    }

    public static StructureTransform of(StructureRotation rotation) {
        return new StructureTransform(rotation, StructureMirror.NONE);
    }

    public static StructureTransform ofFacing(EnumFace facing) {
        return of(StructureRotation.fromHorizontalFace(facing));
    }

    public BlockPos transform(BlockPos local) {
        Objects.requireNonNull(local, "local");
        return this.transform(local.x(), local.y(), local.z());
    }

    public BlockPos transform(int localX, int localY, int localZ) {
        BlockPos mirrored = this.mirror.mirror(localX, localY, localZ);
        return this.rotation.rotate(mirrored);
    }

    public BlockPos inverseTransform(BlockPos relative) {
        Objects.requireNonNull(relative, "relative");
        return this.mirror.mirror(this.rotation.inverse().rotate(relative));
    }

    public BlockPos toWorld(BlockPos origin, BlockPos local) {
        Objects.requireNonNull(origin, "origin");
        return origin.add(this.transform(local));
    }

    public BlockPos toLocal(BlockPos origin, BlockPos worldPos) {
        Objects.requireNonNull(origin, "origin");
        Objects.requireNonNull(worldPos, "worldPos");
        return this.inverseTransform(worldPos.subtract(origin));
    }

    public EnumFace transform(EnumFace face) {
        return this.rotation.rotate(this.mirror.mirror(face));
    }
}

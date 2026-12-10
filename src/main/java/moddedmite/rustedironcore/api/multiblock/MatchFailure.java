package moddedmite.rustedironcore.api.multiblock;

import java.util.Objects;

/**
 * Diagnostic information describing why a multiblock validation failed.
 */
public record MatchFailure(
        BlockPos worldPos,
        BlockPos localPos,
        StructureTransform transform,
        String expected,
        int actualBlockId,
        int actualMeta,
        boolean unloadedChunk
) {

    public MatchFailure {
        Objects.requireNonNull(worldPos, "worldPos");
        Objects.requireNonNull(localPos, "localPos");
        Objects.requireNonNull(transform, "transform");
        Objects.requireNonNull(expected, "expected");
    }

    public String toReadableString() {
        if (this.unloadedChunk) {
            return "Chunk not loaded at (" + this.worldPos.toShortString() + "), expected " + this.expected;
        }
        if (this.actualBlockId < 0) {
            return "Structure constraint failed near (" + this.worldPos.toShortString() + "): " + this.expected;
        }
        return "Mismatch at (" + this.worldPos.toShortString() + ") [local " + this.localPos.toShortString()
                + ", " + this.transform.rotation() + "/" + this.transform.mirror()
                + "]: expected " + this.expected + ", found block#" + this.actualBlockId + ":" + this.actualMeta;
    }
}

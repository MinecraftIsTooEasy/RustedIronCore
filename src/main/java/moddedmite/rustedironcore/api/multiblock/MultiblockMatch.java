package moddedmite.rustedironcore.api.multiblock;

import javax.annotation.Nullable;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Immutable result of validating a multiblock structure.
 */
public final class MultiblockMatch {

    private final boolean success;
    @Nullable
    private final BlockPos origin;
    @Nullable
    private final StructureTransform transform;
    private final Set<BlockPos> positions;
    private final Set<Long> chunkKeys;
    @Nullable
    private final BlockPos minPos;
    @Nullable
    private final BlockPos maxPos;
    private final MatchContext context;
    @Nullable
    private final MatchFailure failure;

    private MultiblockMatch(
            boolean success,
            @Nullable BlockPos origin,
            @Nullable StructureTransform transform,
            Set<BlockPos> positions,
            Set<Long> chunkKeys,
            @Nullable BlockPos minPos,
            @Nullable BlockPos maxPos,
            MatchContext context,
            @Nullable MatchFailure failure
    ) {
        this.success = success;
        this.origin = origin;
        this.transform = transform;
        this.positions = positions;
        this.chunkKeys = chunkKeys;
        this.minPos = minPos;
        this.maxPos = maxPos;
        this.context = context;
        this.failure = failure;
    }

    public static MultiblockMatch success(
            BlockPos origin,
            StructureTransform transform,
            Collection<BlockPos> positions,
            MatchContext context
    ) {
        Objects.requireNonNull(origin, "origin");
        Objects.requireNonNull(transform, "transform");
        Objects.requireNonNull(positions, "positions");
        Objects.requireNonNull(context, "context");
        if (positions.isEmpty()) {
            throw new IllegalArgumentException("MultiblockMatch requires at least one block position");
        }
        Set<BlockPos> posSet = new LinkedHashSet<>(positions.size());
        Set<Long> chunks = new LinkedHashSet<>();
        BlockPos min = null;
        BlockPos max = null;
        for (BlockPos pos : positions) {
            Objects.requireNonNull(pos, "position");
            posSet.add(pos);
            chunks.add(pos.chunkKey());
            min = min == null ? pos : BlockPos.min(min, pos);
            max = max == null ? pos : BlockPos.max(max, pos);
        }
        return new MultiblockMatch(
                true,
                origin,
                transform,
                Collections.unmodifiableSet(posSet),
                Collections.unmodifiableSet(chunks),
                min,
                max,
                context.copy(),
                null
        );
    }

    public static MultiblockMatch failure(MatchFailure failure) {
        Objects.requireNonNull(failure, "failure");
        return new MultiblockMatch(false, null, null, Set.of(), Set.of(), null, null, new MatchContext(), failure);
    }

    public boolean isSuccess() {
        return this.success;
    }

    @Nullable
    public BlockPos origin() {
        return this.origin;
    }

    @Nullable
    public StructureTransform transform() {
        return this.transform;
    }

    public Set<BlockPos> positions() {
        return this.positions;
    }

    public Set<Long> chunkKeys() {
        return this.chunkKeys;
    }

    @Nullable
    public BlockPos minPos() {
        return this.minPos;
    }

    @Nullable
    public BlockPos maxPos() {
        return this.maxPos;
    }

    public MatchContext context() {
        return this.context;
    }

    @Nullable
    public MatchFailure failure() {
        return this.failure;
    }
}

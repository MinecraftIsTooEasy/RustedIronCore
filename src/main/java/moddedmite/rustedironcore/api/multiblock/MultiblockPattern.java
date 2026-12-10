package moddedmite.rustedironcore.api.multiblock;

import net.minecraft.EnumFace;
import net.minecraft.TileEntity;
import net.minecraft.World;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Declarative 3D character-grid multiblock pattern supporting horizontal rotation/mirroring,
 * repeatable vertical layers, anchor alignment, open {@link MatchContext} data collection,
 * and whole-structure context constraints.
 * <p>
 * Coordinate convention before transforms:
 * <ul>
 *     <li>{@code layer(...)} calls are ordered bottom-to-top (+Y).</li>
 *     <li>Each string row within a layer runs North-to-South (+Z).</li>
 *     <li>Each character within a row runs West-to-East (+X).</li>
 *     <li>Unmapped {@code ' '} characters act as structural wildcards (skipped and not tracked);
 *         map {@code ' '} explicitly via {@link Builder#where(char, BlockMatcher)} if air or tracking is required.</li>
 * </ul>
 */
public final class MultiblockPattern implements MultiblockValidator {

    private final List<LayerGroup> groups;
    private final Map<Character, BlockMatcher> matchers;
    private final List<ContextCheck> contextChecks;
    private final int width;
    private final int depth;
    private final int minHeight;
    private final int maxHeight;
    private final boolean hasExplicitAnchor;
    private final int anchorGroupIndex;
    private final int anchorX;
    private final int anchorZ;
    private final boolean preferMaxRepeats;

    private MultiblockPattern(
            List<LayerGroup> groups,
            Map<Character, BlockMatcher> matchers,
            List<ContextCheck> contextChecks,
            int width,
            int depth,
            int minHeight,
            int maxHeight,
            boolean hasExplicitAnchor,
            int anchorGroupIndex,
            int anchorX,
            int anchorZ,
            boolean preferMaxRepeats
    ) {
        this.groups = List.copyOf(groups);
        this.matchers = Map.copyOf(matchers);
        this.contextChecks = List.copyOf(contextChecks);
        this.width = width;
        this.depth = depth;
        this.minHeight = minHeight;
        this.maxHeight = maxHeight;
        this.hasExplicitAnchor = hasExplicitAnchor;
        this.anchorGroupIndex = anchorGroupIndex;
        this.anchorX = anchorX;
        this.anchorZ = anchorZ;
        this.preferMaxRepeats = preferMaxRepeats;
    }

    public static Builder builder() {
        return new Builder();
    }

    public int width() {
        return this.width;
    }

    public int depth() {
        return this.depth;
    }

    public int minHeight() {
        return this.minHeight;
    }

    public int maxHeight() {
        return this.maxHeight;
    }

    public int layerGroupCount() {
        return this.groups.size();
    }

    @Override
    public MultiblockMatch validate(BlockView view, BlockPos origin) {
        return this.matchHorizontal(view, origin);
    }

    public MultiblockMatch matchHorizontal(World world, int x, int y, int z) {
        return this.matchHorizontal(BlockView.of(world), new BlockPos(x, y, z));
    }

    public MultiblockMatch matchHorizontal(BlockView view, BlockPos origin) {
        return this.match(view, origin, StructureTransform.HORIZONTAL_ROTATIONS);
    }

    public MultiblockMatch matchHorizontalMirrored(World world, int x, int y, int z) {
        return this.matchHorizontalMirrored(BlockView.of(world), new BlockPos(x, y, z));
    }

    public MultiblockMatch matchHorizontalMirrored(BlockView view, BlockPos origin) {
        return this.match(view, origin, StructureTransform.ALL_HORIZONTAL);
    }

    public MultiblockMatch match(World world, int x, int y, int z, EnumFace facing) {
        return this.match(BlockView.of(world), new BlockPos(x, y, z), StructureTransform.ofFacing(facing));
    }

    public MultiblockMatch match(BlockView view, BlockPos origin, StructureTransform transform) {
        Objects.requireNonNull(view, "view");
        Objects.requireNonNull(origin, "origin");
        Objects.requireNonNull(transform, "transform");
        AttemptResult attempt = this.tryTransform(view, origin, transform);
        return attempt.match;
    }

    public MultiblockMatch match(BlockView view, BlockPos origin, Collection<StructureTransform> transforms) {
        Objects.requireNonNull(view, "view");
        Objects.requireNonNull(origin, "origin");
        Objects.requireNonNull(transforms, "transforms");
        if (transforms.isEmpty()) {
            throw new IllegalArgumentException("transforms must not be empty");
        }
        AttemptResult bestFailure = null;
        for (StructureTransform transform : transforms) {
            AttemptResult attempt = this.tryTransform(view, origin, transform);
            if (attempt.match.isSuccess()) {
                return attempt.match;
            }
            if (bestFailure == null || attempt.matchedCells > bestFailure.matchedCells) {
                bestFailure = attempt;
            }
        }
        return bestFailure.match;
    }

    private AttemptResult tryTransform(BlockView view, BlockPos origin, StructureTransform transform) {
        SearchState state = new SearchState(view, origin, transform);
        List<BlockPos> initialPositions = new ArrayList<>();
        MatchContext initialContext = new MatchContext();

        if (this.hasExplicitAnchor) {
            LayerResult anchorResult = this.testLayer(
                    view,
                    origin,
                    transform,
                    this.groups.get(this.anchorGroupIndex).rows,
                    0,
                    initialContext,
                    state
            );
            if (!anchorResult.success) {
                return new AttemptResult(MultiblockMatch.failure(state.bestFailure), state.bestMatchedCells);
            }
            initialPositions.addAll(anchorResult.positions);
            MultiblockMatch match = this.searchDownGroups(
                    state,
                    this.anchorGroupIndex - 1,
                    -1,
                    initialPositions,
                    anchorResult.nextContext,
                    anchorResult.matchedCells
            );
            if (match != null) {
                return new AttemptResult(match, Integer.MAX_VALUE);
            }
            return new AttemptResult(MultiblockMatch.failure(state.bestFailure), state.bestMatchedCells);
        }

        MultiblockMatch match = this.searchUpGroups(state, 0, 0, initialPositions, initialContext, 0);
        if (match != null) {
            return new AttemptResult(match, Integer.MAX_VALUE);
        }
        return new AttemptResult(MultiblockMatch.failure(state.bestFailure), state.bestMatchedCells);
    }

    @Nullable
    private MultiblockMatch searchDownGroups(
            SearchState state,
            int groupIndex,
            int nextLocalY,
            List<BlockPos> accumulatedPositions,
            MatchContext context,
            int totalMatchedCells
    ) {
        if (groupIndex < 0) {
            return this.searchUpGroups(state, this.anchorGroupIndex + 1, 1, accumulatedPositions, context, totalMatchedCells);
        }
        LayerGroup group = this.groups.get(groupIndex);
        List<RepeatBranch> branches = this.collectLayerRepeats(state, group, nextLocalY, -1, context, totalMatchedCells);
        for (RepeatBranch branch : branches) {
            List<BlockPos> nextPositions = new ArrayList<>(accumulatedPositions.size() + branch.positions.size());
            nextPositions.addAll(accumulatedPositions);
            nextPositions.addAll(branch.positions);
            MultiblockMatch found = this.searchDownGroups(
                    state,
                    groupIndex - 1,
                    nextLocalY - branch.repeatCount,
                    nextPositions,
                    branch.context,
                    totalMatchedCells + branch.matchedCells
            );
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    @Nullable
    private MultiblockMatch searchUpGroups(
            SearchState state,
            int groupIndex,
            int nextLocalY,
            List<BlockPos> accumulatedPositions,
            MatchContext context,
            int totalMatchedCells
    ) {
        if (groupIndex >= this.groups.size()) {
            for (ContextCheck check : this.contextChecks) {
                if (!check.predicate.test(context)) {
                    state.recordFailure(
                            totalMatchedCells,
                            new MatchFailure(state.origin, BlockPos.ORIGIN, state.transform, check.failureDescription, -1, -1, false)
                    );
                    return null;
                }
            }
            if (accumulatedPositions.isEmpty()) {
                state.recordFailure(
                        totalMatchedCells,
                        new MatchFailure(state.origin, BlockPos.ORIGIN, state.transform, "at least one tracked block", -1, -1, false)
                );
                return null;
            }
            return MultiblockMatch.success(state.origin, state.transform, accumulatedPositions, context);
        }

        LayerGroup group = this.groups.get(groupIndex);
        List<RepeatBranch> branches = this.collectLayerRepeats(state, group, nextLocalY, 1, context, totalMatchedCells);
        for (RepeatBranch branch : branches) {
            List<BlockPos> nextPositions = new ArrayList<>(accumulatedPositions.size() + branch.positions.size());
            nextPositions.addAll(accumulatedPositions);
            nextPositions.addAll(branch.positions);
            MultiblockMatch found = this.searchUpGroups(
                    state,
                    groupIndex + 1,
                    nextLocalY + branch.repeatCount,
                    nextPositions,
                    branch.context,
                    totalMatchedCells + branch.matchedCells
            );
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private List<RepeatBranch> collectLayerRepeats(
            SearchState state,
            LayerGroup group,
            int startLocalY,
            int yStep,
            MatchContext baseContext,
            int baseMatchedCells
    ) {
        List<RepeatBranch> validBranches = new ArrayList<>();
        if (group.minRepeat == 0) {
            validBranches.add(new RepeatBranch(0, List.of(), baseContext, 0));
        }

        MatchContext runningContext = baseContext;
        List<BlockPos> runningPositions = new ArrayList<>();
        int runningMatchedCells = 0;

        for (int count = 1; count <= group.maxRepeat; count++) {
            int localY = startLocalY + yStep * (count - 1);
            LayerResult layerResult = this.testLayer(
                    state.view,
                    state.origin,
                    state.transform,
                    group.rows,
                    localY,
                    runningContext,
                    baseMatchedCells + runningMatchedCells,
                    state
            );
            if (!layerResult.success) {
                break;
            }
            runningPositions.addAll(layerResult.positions);
            runningMatchedCells += layerResult.matchedCells;
            runningContext = layerResult.nextContext;
            if (count >= group.minRepeat) {
                validBranches.add(new RepeatBranch(
                        count,
                        List.copyOf(runningPositions),
                        runningContext,
                        runningMatchedCells
                ));
            }
        }

        if (this.preferMaxRepeats && validBranches.size() > 1) {
            List<RepeatBranch> reversed = new ArrayList<>(validBranches.size());
            for (int i = validBranches.size() - 1; i >= 0; i--) {
                reversed.add(validBranches.get(i));
            }
            return reversed;
        }
        return validBranches;
    }

    private LayerResult testLayer(
            BlockView view,
            BlockPos origin,
            StructureTransform transform,
            char[][] rows,
            int localY,
            MatchContext baseContext,
            SearchState state
    ) {
        return this.testLayer(view, origin, transform, rows, localY, baseContext, 0, state);
    }

    private LayerResult testLayer(
            BlockView view,
            BlockPos origin,
            StructureTransform transform,
            char[][] rows,
            int localY,
            MatchContext baseContext,
            int baseMatchedCells,
            SearchState state
    ) {
        MatchContext workingContext = baseContext.copy();
        List<BlockPos> layerPositions = new ArrayList<>();
        int matchedInLayer = 0;

        for (int z = 0; z < this.depth; z++) {
            char[] row = rows[z];
            for (int x = 0; x < this.width; x++) {
                char symbol = row[x];
                BlockMatcher matcher = this.matchers.get(symbol);
                if (matcher == null) {
                    // Unmapped space characters are structural wildcards and do not participate in tracking.
                    continue;
                }
                BlockPos localPos = new BlockPos(x - this.anchorX, localY, z - this.anchorZ);
                BlockPos worldPos = transform.toWorld(origin, localPos);
                if (!view.isLoaded(worldPos)) {
                    state.recordFailure(
                            baseMatchedCells + matchedInLayer,
                            new MatchFailure(worldPos, localPos, transform, matcher.describe(), -1, -1, true)
                    );
                    return LayerResult.FAILED;
                }
                int blockId = view.getBlockId(worldPos);
                int meta = view.getBlockMetadata(worldPos);
                TileEntity te = view.getTileEntity(worldPos);
                if (!matcher.test(view, worldPos.x(), worldPos.y(), worldPos.z(), blockId, meta, te, workingContext)) {
                    state.recordFailure(
                            baseMatchedCells + matchedInLayer,
                            new MatchFailure(worldPos, localPos, transform, matcher.describe(), blockId, meta, false)
                    );
                    return LayerResult.FAILED;
                }
                layerPositions.add(worldPos);
                matchedInLayer++;
            }
        }
        return new LayerResult(true, layerPositions, workingContext, matchedInLayer);
    }

    public static final class Builder {

        private final List<LayerGroup> groups = new ArrayList<>();
        private final Map<Character, BlockMatcher> matchers = new HashMap<>();
        private final List<ContextCheck> contextChecks = new ArrayList<>();
        private int expectedWidth = -1;
        private int expectedDepth = -1;
        private Character anchorSymbol;
        private boolean preferMaxRepeats = true;

        private Builder() {
        }

        /**
         * Adds one fixed horizontal layer from bottom (+Y). Rows run North-to-South (+Z); chars run West-to-East (+X).
         */
        public Builder layer(String... rows) {
            return this.addLayerGroup(1, 1, rows);
        }

        /**
         * Adds a horizontally identical layer slice that may repeat between {@code minRepeat} and {@code maxRepeat} times.
         */
        public Builder repeatableLayer(int minRepeat, int maxRepeat, String... rows) {
            if (minRepeat < 0 || maxRepeat < 1 || minRepeat > maxRepeat) {
                throw new IllegalArgumentException(
                        "Invalid repeat range [" + minRepeat + ", " + maxRepeat + "]: require 0 <= min <= max and max >= 1"
                );
            }
            return this.addLayerGroup(minRepeat, maxRepeat, rows);
        }

        private Builder addLayerGroup(int minRepeat, int maxRepeat, String... rows) {
            Objects.requireNonNull(rows, "rows");
            if (rows.length == 0) {
                throw new IllegalArgumentException("Layer must have at least one row");
            }
            if (this.expectedDepth < 0) {
                this.expectedDepth = rows.length;
            } else if (rows.length != this.expectedDepth) {
                throw new IllegalArgumentException(
                        "Inconsistent layer depth: expected " + this.expectedDepth + ", got " + rows.length
                );
            }
            char[][] grid = new char[rows.length][];
            for (int z = 0; z < rows.length; z++) {
                String row = Objects.requireNonNull(rows[z], "row[" + z + "]");
                if (row.isEmpty()) {
                    throw new IllegalArgumentException("Layer row cannot be empty");
                }
                if (this.expectedWidth < 0) {
                    this.expectedWidth = row.length();
                } else if (row.length() != this.expectedWidth) {
                    throw new IllegalArgumentException(
                            "Inconsistent row width at z=" + z + ": expected " + this.expectedWidth + ", got " + row.length()
                    );
                }
                grid[z] = row.toCharArray();
            }
            this.groups.add(new LayerGroup(minRepeat, maxRepeat, grid));
            return this;
        }

        public Builder where(char symbol, BlockMatcher matcher) {
            Objects.requireNonNull(matcher, "matcher");
            this.matchers.put(symbol, matcher);
            return this;
        }

        public Builder anchor(char symbol) {
            this.anchorSymbol = symbol;
            return this;
        }

        public Builder whereContext(Predicate<MatchContext> check, String failureDescription) {
            Objects.requireNonNull(check, "check");
            Objects.requireNonNull(failureDescription, "failureDescription");
            this.contextChecks.add(new ContextCheck(check, failureDescription));
            return this;
        }

        public Builder preferMaxRepeats(boolean preferMax) {
            this.preferMaxRepeats = preferMax;
            return this;
        }

        public MultiblockPattern build() {
            if (this.groups.isEmpty()) {
                throw new IllegalStateException("MultiblockPattern requires at least one layer");
            }
            Set<Character> usedSymbols = new LinkedHashSet<>();
            int anchorGroup = 0;
            int anchorX = 0;
            int anchorZ = 0;
            int anchorHits = 0;
            int minH = 0;
            int maxH = 0;

            for (int g = 0; g < this.groups.size(); g++) {
                LayerGroup group = this.groups.get(g);
                minH += group.minRepeat;
                maxH += group.maxRepeat;
                for (int z = 0; z < this.expectedDepth; z++) {
                    for (int x = 0; x < this.expectedWidth; x++) {
                        char c = group.rows[z][x];
                        usedSymbols.add(c);
                        if (this.anchorSymbol != null && c == this.anchorSymbol) {
                            if (group.minRepeat != 1 || group.maxRepeat != 1) {
                                throw new IllegalStateException(
                                        "Anchor symbol '" + c + "' cannot appear inside a repeatable layer"
                                );
                            }
                            anchorGroup = g;
                            anchorX = x;
                            anchorZ = z;
                            anchorHits++;
                        }
                    }
                }
            }

            for (char symbol : usedSymbols) {
                if (symbol != ' ' && !this.matchers.containsKey(symbol)) {
                    throw new IllegalStateException("Unmapped pattern symbol: '" + symbol + "'");
                }
            }

            boolean explicitAnchor = this.anchorSymbol != null;
            if (explicitAnchor && anchorHits != 1) {
                throw new IllegalStateException(
                        "Anchor symbol '" + this.anchorSymbol + "' must appear exactly once, found " + anchorHits
                );
            }

            return new MultiblockPattern(
                    this.groups,
                    this.matchers,
                    this.contextChecks,
                    this.expectedWidth,
                    this.expectedDepth,
                    minH,
                    maxH,
                    explicitAnchor,
                    anchorGroup,
                    anchorX,
                    anchorZ,
                    this.preferMaxRepeats
            );
        }
    }

    private record LayerGroup(int minRepeat, int maxRepeat, char[][] rows) {
    }

    private record ContextCheck(Predicate<MatchContext> predicate, String failureDescription) {
    }

    private record RepeatBranch(int repeatCount, List<BlockPos> positions, MatchContext context, int matchedCells) {
    }

    private record AttemptResult(MultiblockMatch match, int matchedCells) {
    }

    private static final class LayerResult {
        private static final LayerResult FAILED = new LayerResult(false, List.of(), null, 0);

        private final boolean success;
        private final List<BlockPos> positions;
        private final MatchContext nextContext;
        private final int matchedCells;

        private LayerResult(boolean success, List<BlockPos> positions, MatchContext nextContext, int matchedCells) {
            this.success = success;
            this.positions = positions;
            this.nextContext = nextContext;
            this.matchedCells = matchedCells;
        }
    }

    private static final class SearchState {
        private final BlockView view;
        private final BlockPos origin;
        private final StructureTransform transform;
        private int bestMatchedCells = -1;
        private MatchFailure bestFailure;

        private SearchState(BlockView view, BlockPos origin, StructureTransform transform) {
            this.view = view;
            this.origin = origin;
            this.transform = transform;
        }

        private void recordFailure(int matchedCells, MatchFailure failure) {
            if (this.bestFailure == null || matchedCells > this.bestMatchedCells) {
                this.bestMatchedCells = matchedCells;
                this.bestFailure = failure;
            }
        }
    }
}

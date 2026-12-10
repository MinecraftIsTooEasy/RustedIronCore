package moddedmite.rustedironcore.api.multiblock;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Open mutable key-value container populated during a single multiblock validation pass.
 * <p>
 * Authors can use it to count blocks, collect arbitrary ports/positions, or store custom metadata
 * without implementing any RIC-defined machine or hatch interfaces.
 */
public final class MatchContext {

    private final Map<String, Object> entries;
    private final Map<String, List<BlockPos>> positions;

    public MatchContext() {
        this.entries = new LinkedHashMap<>();
        this.positions = new LinkedHashMap<>();
    }

    private MatchContext(Map<String, Object> entries, Map<String, List<BlockPos>> positions) {
        this.entries = entries;
        this.positions = positions;
    }

    public void put(String key, @Nullable Object value) {
        Objects.requireNonNull(key, "key");
        if (value == null) {
            this.entries.remove(key);
        } else {
            this.entries.put(key, value);
        }
    }

    @Nullable
    public Object getRaw(String key) {
        Objects.requireNonNull(key, "key");
        return this.entries.get(key);
    }

    @Nullable
    public <T> T get(String key, Class<T> type) {
        Objects.requireNonNull(type, "type");
        Object value = this.getRaw(key);
        return type.isInstance(value) ? type.cast(value) : null;
    }

    public boolean containsKey(String key) {
        Objects.requireNonNull(key, "key");
        return this.entries.containsKey(key);
    }

    public int increment(String key) {
        return this.increment(key, 1);
    }

    public int increment(String key, int delta) {
        Objects.requireNonNull(key, "key");
        int next = this.getCount(key) + delta;
        this.entries.put(key, next);
        return next;
    }

    public int getCount(String key) {
        Objects.requireNonNull(key, "key");
        Object value = this.entries.get(key);
        return value instanceof Number number ? number.intValue() : 0;
    }

    public void addPosition(String key, BlockPos pos) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(pos, "pos");
        this.positions.computeIfAbsent(key, ignored -> new ArrayList<>()).add(pos);
    }

    public List<BlockPos> getPositions(String key) {
        Objects.requireNonNull(key, "key");
        List<BlockPos> list = this.positions.get(key);
        return list == null ? List.of() : Collections.unmodifiableList(list);
    }

    public Map<String, Object> asMap() {
        return Collections.unmodifiableMap(this.entries);
    }

    public Map<String, List<BlockPos>> allPositions() {
        Map<String, List<BlockPos>> copy = new LinkedHashMap<>();
        for (Map.Entry<String, List<BlockPos>> entry : this.positions.entrySet()) {
            copy.put(entry.getKey(), Collections.unmodifiableList(entry.getValue()));
        }
        return Collections.unmodifiableMap(copy);
    }

    /**
     * Creates a deep structural copy of entries and position lists for backtracking or snapshots.
     */
    public MatchContext copy() {
        Map<String, Object> entriesCopy = new LinkedHashMap<>(this.entries);
        Map<String, List<BlockPos>> positionsCopy = new LinkedHashMap<>();
        for (Map.Entry<String, List<BlockPos>> entry : this.positions.entrySet()) {
            positionsCopy.put(entry.getKey(), new ArrayList<>(entry.getValue()));
        }
        return new MatchContext(entriesCopy, positionsCopy);
    }
}

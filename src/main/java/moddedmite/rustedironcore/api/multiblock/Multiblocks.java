package moddedmite.rustedironcore.api.multiblock;

import net.minecraft.NBTTagCompound;
import net.minecraft.ResourceLocation;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Central pattern registry and NBT serialization helpers for the multiblock system.
 */
public final class Multiblocks {

    private static final Map<ResourceLocation, MultiblockPattern> PATTERNS = new ConcurrentHashMap<>();

    private Multiblocks() {
    }

    /**
     * Registers a named pattern in the global registry for lookup, cross-mod sharing, and debug commands.
     */
    public static MultiblockPattern registerPattern(ResourceLocation id, MultiblockPattern pattern) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(pattern, "pattern");
        MultiblockPattern existing = PATTERNS.putIfAbsent(id, pattern);
        if (existing != null) {
            throw new IllegalArgumentException("Duplicate multiblock pattern id: " + id);
        }
        return pattern;
    }

    @Nullable
    public static MultiblockPattern getPattern(ResourceLocation id) {
        Objects.requireNonNull(id, "id");
        return PATTERNS.get(id);
    }

    public static Map<ResourceLocation, MultiblockPattern> getPatterns() {
        return Collections.unmodifiableMap(PATTERNS);
    }

    public static Set<ResourceLocation> getPatternIds() {
        return Collections.unmodifiableSet(PATTERNS.keySet());
    }

    public static void writePos(NBTTagCompound tag, String key, BlockPos pos) {
        Objects.requireNonNull(tag, "tag");
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(pos, "pos");
        tag.setIntArray(key, new int[]{pos.x(), pos.y(), pos.z()});
    }

    @Nullable
    public static BlockPos readPos(NBTTagCompound tag, String key) {
        Objects.requireNonNull(tag, "tag");
        Objects.requireNonNull(key, "key");
        if (!tag.hasKey(key)) {
            return null;
        }
        int[] coords = tag.getIntArray(key);
        if (coords == null || coords.length != 3) {
            return null;
        }
        return new BlockPos(coords[0], coords[1], coords[2]);
    }

    public static void writeTransform(NBTTagCompound tag, String key, StructureTransform transform) {
        Objects.requireNonNull(tag, "tag");
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(transform, "transform");
        NBTTagCompound sub = new NBTTagCompound();
        sub.setString("rotation", transform.rotation().name());
        sub.setString("mirror", transform.mirror().name());
        tag.setCompoundTag(key, sub);
    }

    @Nullable
    public static StructureTransform readTransform(NBTTagCompound tag, String key) {
        Objects.requireNonNull(tag, "tag");
        Objects.requireNonNull(key, "key");
        if (!tag.hasKey(key)) {
            return null;
        }
        NBTTagCompound sub = tag.getCompoundTag(key);
        if (sub == null) {
            return null;
        }
        try {
            StructureRotation rotation = StructureRotation.valueOf(sub.getString("rotation"));
            StructureMirror mirror = StructureMirror.valueOf(sub.getString("mirror"));
            return new StructureTransform(rotation, mirror);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    public static void writeMatchSummary(NBTTagCompound tag, String key, MultiblockMatch match) {
        Objects.requireNonNull(tag, "tag");
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(match, "match");
        if (!match.isSuccess()) {
            throw new IllegalArgumentException("Cannot serialize failed MultiblockMatch");
        }
        NBTTagCompound sub = new NBTTagCompound();
        writePos(sub, "origin", match.origin());
        writeTransform(sub, "transform", match.transform());
        writePos(sub, "min", match.minPos());
        writePos(sub, "max", match.maxPos());
        sub.setInteger("count", match.positions().size());
        tag.setCompoundTag(key, sub);
    }
}

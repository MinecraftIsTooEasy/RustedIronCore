package moddedmite.rustedironcore.api.potion;

import moddedmite.rustedironcore.registry.Registries;

import net.minecraft.Potion;
import net.minecraft.ResourceLocation;
import net.xiaoyu233.fml.reload.utils.IdUtil;

import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.function.IntFunction;

/**
 * Named potion registration with checked native numeric IDs. Register during common initialization.
 * Numeric IDs are retained in native saves/packets; names do not provide cross-side or save remapping.
 */
public final class Potions {

    /**
     * Allocates through FML, skipping slots already used by legacy registrations.
     * Both sides must register in the same order; use the explicit-ID overload for fixed IDs.
     * The factory is called only after Potion's native static initialization has completed.
     *
     * @param id namespace-qualified registration name
     * @param factory constructs exactly one potion using the supplied numeric ID
     * @return the constructed and named potion
     * @throws IllegalArgumentException if the name is occupied or the factory uses a different ID
     * @throws IllegalStateException if no free custom numeric IDs remain
     */
    public static synchronized <T extends Potion> T register(
            ResourceLocation id, IntFunction<T> factory) {
        // Resolve native initialization before checking names; old stage callbacks can add names.
        checkCustomId(24);
        requireNameAvailable(id);
        Objects.requireNonNull(factory, "Potion factory");
        int numericId;
        do {
            numericId = nextNumericId();
            checkCustomId(numericId);
        } while (Potion.potionTypes[numericId] != null);
        return create(id, numericId, factory);
    }

    /**
     * Claims an explicit custom ID in 24-255 before constructing the potion.
     *
     * @param id namespace-qualified registration name
     * @param numericId the fixed native ID, identical on both sides and when reopening existing saves
     * @param factory constructs exactly one potion using numericId
     * @return the constructed and named potion
     * @throws IllegalArgumentException if the name/number is occupied, the number is outside 24-255,
     *         or the factory uses a different ID
     */
    public static synchronized <T extends Potion> T register(
            ResourceLocation id, int numericId, IntFunction<T> factory) {
        checkCustomId(numericId);
        requireNameAvailable(id);
        Objects.requireNonNull(factory, "Potion factory");
        if (Potion.potionTypes[numericId] != null)
            throw new IllegalArgumentException("Potion ID already occupied: " + numericId);
        return create(id, numericId, factory);
    }

    /**
     * Names an existing native potion without constructing or replacing it.
     * Registering the same name and instance again has no additional effect.
     *
     * @throws IllegalArgumentException if the instance is absent from its native slot,
     *         the name belongs to another instance or the instance already has a different name
     */
    public static synchronized void register(ResourceLocation id, Potion potion) {
        Objects.requireNonNull(id, "Potion name");
        Objects.requireNonNull(potion, "Potion");
        if (potion.id < 0 || potion.id >= Potion.potionTypes.length
                || potion.id > 255 || Potion.potionTypes[potion.id] != potion)
            throw new IllegalArgumentException("Potion is not registered at its native ID: " + potion.id);
        Potion named = Registries.MOD_POTION.getValue(id);
        if (named != null && named != potion)
            throw new IllegalArgumentException("Potion name already registered: " + id);
        ResourceLocation previousName = Registries.MOD_POTION.getKey(potion);
        if (previousName != null && !previousName.equals(id))
            throw new IllegalArgumentException("Potion already registered as " + previousName);
        Registries.MOD_POTION.register(id, potion);
    }

    /** Returns the named custom potion, or null when no potion was registered with this name. */
    @Nullable
    public static Potion get(ResourceLocation id) {
        return Registries.MOD_POTION.getValue(id);
    }

    /** Returns the custom registration name, or null for an unnamed potion; Potion.id is the numeric ID. */
    @Nullable
    public static ResourceLocation getKey(Potion potion) {
        return Registries.MOD_POTION.getKey(potion);
    }

    private static <T extends Potion> T create(
            ResourceLocation id, int numericId, IntFunction<T> factory) {
        T potion = Objects.requireNonNull(factory.apply(numericId), "Potion factory result");
        if (potion.id != numericId)
            throw new IllegalArgumentException("Potion factory must use the allocated ID " + numericId);
        register(id, potion);
        return potion;
    }

    private static void requireNameAvailable(ResourceLocation id) {
        Objects.requireNonNull(id, "Potion name");
        if (Registries.MOD_POTION.getValue(id) != null)
            throw new IllegalArgumentException("Potion name already registered: " + id);
    }

    private static void checkCustomId(int numericId) {
        if (numericId < 24 || numericId > 255 || numericId >= Potion.potionTypes.length)
            throw new IllegalArgumentException("Custom potion ID must be in 24-255: " + numericId);
    }

    private static int nextNumericId() {
        try {
            return IdUtil.getNextPotionId();
        } catch (IndexOutOfBoundsException exhausted) {
            // FML 3.4.x passes 255 as an exclusive bound, leaving the last byte ID unallocated.
            if (Potion.potionTypes.length > 255 && Potion.potionTypes[255] == null) return 255;
            throw new IllegalStateException("No free custom potion IDs remain in 24-255", exhausted);
        }
    }
}

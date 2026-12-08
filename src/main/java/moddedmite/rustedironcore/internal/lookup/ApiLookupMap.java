package moddedmite.rustedironcore.internal.lookup;

import net.minecraft.ResourceLocation;

import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Canonical thread-safe map of lookup instances keyed by resource identifier.
 */
public final class ApiLookupMap<L extends ApiLookupMap.LookupMetadata> {

    private final ConcurrentHashMap<String, L> lookups = new ConcurrentHashMap<>();

    public L getOrCreate(ResourceLocation id, Class<?> apiClass, Class<?> contextClass, Factory<L> factory) {
        Objects.requireNonNull(id, "lookupId");
        Objects.requireNonNull(apiClass, "apiClass");
        Objects.requireNonNull(contextClass, "contextClass");
        Objects.requireNonNull(factory, "factory");

        // Canonicalize with verify=false so lookups never enqueue client resource verification on servers or tests.
        ResourceLocation canonicalId = new ResourceLocation(id.getResourceDomain(), id.getResourcePath(), false);
        String key = canonicalId.toString();

        L existing = this.lookups.get(key);
        if (existing != null) {
            validateTypes(canonicalId, existing, apiClass, contextClass);
            return existing;
        }

        L created = Objects.requireNonNull(factory.create(canonicalId, apiClass, contextClass), "created lookup");
        L race = this.lookups.putIfAbsent(key, created);
        if (race != null) {
            validateTypes(canonicalId, race, apiClass, contextClass);
            return race;
        }
        return created;
    }

    private static void validateTypes(ResourceLocation id, LookupMetadata existing, Class<?> apiClass, Class<?> contextClass) {
        if (existing.apiClass() != apiClass || existing.contextClass() != contextClass) {
            throw new IllegalArgumentException("Lookup " + id + " is already registered with api="
                    + existing.apiClass().getName() + ", context=" + existing.contextClass().getName()
                    + " (requested api=" + apiClass.getName() + ", context=" + contextClass.getName() + ")");
        }
    }

    public interface LookupMetadata {
        Class<?> apiClass();

        Class<?> contextClass();
    }

    @FunctionalInterface
    public interface Factory<L> {
        L create(ResourceLocation id, Class<?> apiClass, Class<?> contextClass);
    }
}

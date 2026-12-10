package moddedmite.rustedironcore.api.lookup;

import moddedmite.rustedironcore.internal.lookup.ItemApiLookupImpl;
import net.minecraft.Item;
import net.minecraft.ItemStack;
import net.minecraft.ResourceLocation;

/**
 * Capability lookup registry for querying an API instance from an {@link ItemStack}.
 *
 * @param <A> queried API type
 * @param <C> optional lookup context type
 */
public interface ItemApiLookup<A, C> {

    /**
     * Gets or creates the canonical {@link ItemApiLookup} instance for {@code lookupId}.
     */
    static <A, C> ItemApiLookup<A, C> get(ResourceLocation lookupId, Class<A> apiClass, Class<C> contextClass) {
        return ItemApiLookupImpl.get(lookupId, apiClass, contextClass);
    }

    /**
     * Queries the API for {@code stack}, returning {@code null} when absent or empty.
     */
    A find(ItemStack stack, C context);

    /**
     * Registers a provider for one or more specific {@link Item} instances.
     */
    void registerForItems(ItemApiProvider<A, C> provider, Item... items);

    /**
     * Registers one or more {@link Item} instances that directly implement {@link #apiClass()}.
     */
    void registerSelf(Item... items);

    /**
     * Registers a fallback provider evaluated when no item-specific provider returned a non-null result.
     */
    void registerFallback(ItemApiProvider<A, C> fallbackProvider);

    ResourceLocation getId();

    Class<A> apiClass();

    Class<C> contextClass();

    @FunctionalInterface
    interface ItemApiProvider<A, C> {
        A find(ItemStack stack, C context);
    }
}

package moddedmite.rustedironcore.internal.lookup;

import moddedmite.rustedironcore.api.lookup.ItemApiLookup;
import net.minecraft.Item;
import net.minecraft.ItemStack;
import net.minecraft.ResourceLocation;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Default thread-safe implementation of {@link ItemApiLookup}.
 */
public final class ItemApiLookupImpl<A, C> implements ItemApiLookup<A, C>, ApiLookupMap.LookupMetadata {

    private static final ApiLookupMap<ItemApiLookupImpl<?, ?>> LOOKUPS = new ApiLookupMap<>();

    private final ResourceLocation id;
    private final Class<A> apiClass;
    private final Class<C> contextClass;
    private final ConcurrentHashMap<Item, CopyOnWriteArrayList<ItemApiProvider<A, C>>> itemProviders = new ConcurrentHashMap<>();
    private final CopyOnWriteArrayList<ItemApiProvider<A, C>> fallbackProviders = new CopyOnWriteArrayList<>();

    private ItemApiLookupImpl(ResourceLocation id, Class<A> apiClass, Class<C> contextClass) {
        this.id = id;
        this.apiClass = apiClass;
        this.contextClass = contextClass;
    }

    @SuppressWarnings("unchecked")
    public static <A, C> ItemApiLookup<A, C> get(ResourceLocation lookupId, Class<A> apiClass, Class<C> contextClass) {
        return (ItemApiLookup<A, C>) LOOKUPS.getOrCreate(
                lookupId,
                apiClass,
                contextClass,
                (id, api, ctx) -> new ItemApiLookupImpl<>(id, api, ctx)
        );
    }

    @Override
    public A find(ItemStack stack, C context) {
        if (context != null && !this.contextClass.isInstance(context)) {
            throw new IllegalArgumentException("Expected context of type " + this.contextClass.getName()
                    + ", got " + context.getClass().getName());
        }
        if (stack == null || stack.stackSize <= 0) {
            return null;
        }
        Item item = stack.getItem();
        if (item == null) {
            return null;
        }

        List<ItemApiProvider<A, C>> providers = this.itemProviders.get(item);
        if (providers != null) {
            for (ItemApiProvider<A, C> provider : providers) {
                A result = provider.find(stack, context);
                if (result != null) {
                    return result;
                }
            }
        }

        for (ItemApiProvider<A, C> fallback : this.fallbackProviders) {
            A result = fallback.find(stack, context);
            if (result != null) {
                return result;
            }
        }
        return null;
    }

    @Override
    public void registerForItems(ItemApiProvider<A, C> provider, Item... items) {
        Objects.requireNonNull(provider, "provider");
        Objects.requireNonNull(items, "items");
        for (Item item : items) {
            Objects.requireNonNull(item, "item");
            this.itemProviders.computeIfAbsent(item, key -> new CopyOnWriteArrayList<>()).add(provider);
        }
    }

    @Override
    public void registerSelf(Item... items) {
        Objects.requireNonNull(items, "items");
        for (Item item : items) {
            Objects.requireNonNull(item, "item");
            if (!this.apiClass.isInstance(item)) {
                throw new IllegalArgumentException("Item class " + item.getClass().getName()
                        + " does not implement " + this.apiClass.getName());
            }
            this.registerForItems((stack, context) -> this.apiClass.cast(stack.getItem()), item);
        }
    }

    @Override
    public void registerFallback(ItemApiProvider<A, C> fallbackProvider) {
        Objects.requireNonNull(fallbackProvider, "fallbackProvider");
        this.fallbackProviders.add(fallbackProvider);
    }

    @Override
    public ResourceLocation getId() {
        return this.id;
    }

    @Override
    public Class<A> apiClass() {
        return this.apiClass;
    }

    @Override
    public Class<C> contextClass() {
        return this.contextClass;
    }
}

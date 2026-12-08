package moddedmite.rustedironcore.internal.lookup;

import moddedmite.rustedironcore.api.lookup.BlockApiLookup;
import net.minecraft.Block;
import net.minecraft.ResourceLocation;
import net.minecraft.TileEntity;
import net.minecraft.World;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Default thread-safe implementation of {@link BlockApiLookup}.
 */
public final class BlockApiLookupImpl<A, C> implements BlockApiLookup<A, C>, ApiLookupMap.LookupMetadata {

    private static final ApiLookupMap<BlockApiLookupImpl<?, ?>> LOOKUPS = new ApiLookupMap<>();

    private final ResourceLocation id;
    private final Class<A> apiClass;
    private final Class<C> contextClass;
    private final ConcurrentHashMap<Block, CopyOnWriteArrayList<BlockApiProvider<A, C>>> blockProviders = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Class<? extends TileEntity>, CopyOnWriteArrayList<BlockEntityApiProvider<A, C>>> tileEntityProviders = new ConcurrentHashMap<>();
    private final CopyOnWriteArrayList<BlockApiProvider<A, C>> fallbackProviders = new CopyOnWriteArrayList<>();

    private BlockApiLookupImpl(ResourceLocation id, Class<A> apiClass, Class<C> contextClass) {
        this.id = id;
        this.apiClass = apiClass;
        this.contextClass = contextClass;
    }

    @SuppressWarnings("unchecked")
    public static <A, C> BlockApiLookup<A, C> get(ResourceLocation lookupId, Class<A> apiClass, Class<C> contextClass) {
        return (BlockApiLookup<A, C>) LOOKUPS.getOrCreate(
                lookupId,
                apiClass,
                contextClass,
                (id, api, ctx) -> new BlockApiLookupImpl<>(id, api, ctx)
        );
    }

    @Override
    public A find(World world, int x, int y, int z, Block block, int metadata, TileEntity tileEntity, C context) {
        Objects.requireNonNull(world, "world");
        if (context != null && !this.contextClass.isInstance(context)) {
            throw new IllegalArgumentException("Expected context of type " + this.contextClass.getName()
                    + ", got " + context.getClass().getName());
        }

        if (block != null) {
            List<BlockApiProvider<A, C>> providers = this.blockProviders.get(block);
            if (providers != null) {
                for (BlockApiProvider<A, C> provider : providers) {
                    A result = provider.find(world, x, y, z, block, metadata, tileEntity, context);
                    if (result != null) {
                        return result;
                    }
                }
            }
        }

        if (tileEntity != null) {
            List<BlockEntityApiProvider<A, C>> providers = this.tileEntityProviders.get(tileEntity.getClass());
            if (providers != null) {
                for (BlockEntityApiProvider<A, C> provider : providers) {
                    A result = provider.find(tileEntity, context);
                    if (result != null) {
                        return result;
                    }
                }
            }
        }

        for (BlockApiProvider<A, C> fallback : this.fallbackProviders) {
            A result = fallback.find(world, x, y, z, block, metadata, tileEntity, context);
            if (result != null) {
                return result;
            }
        }
        return null;
    }

    @Override
    public void registerForBlocks(BlockApiProvider<A, C> provider, Block... blocks) {
        Objects.requireNonNull(provider, "provider");
        Objects.requireNonNull(blocks, "blocks");
        for (Block block : blocks) {
            Objects.requireNonNull(block, "block");
            this.blockProviders.computeIfAbsent(block, key -> new CopyOnWriteArrayList<>()).add(provider);
        }
    }

    @Override
    public void registerForBlockEntity(BlockEntityApiProvider<A, C> provider, Class<? extends TileEntity> tileEntityClass) {
        Objects.requireNonNull(provider, "provider");
        Objects.requireNonNull(tileEntityClass, "tileEntityClass");
        this.tileEntityProviders.computeIfAbsent(tileEntityClass, key -> new CopyOnWriteArrayList<>()).add(provider);
    }

    @Override
    @SafeVarargs
    public final void registerForBlockEntities(BlockEntityApiProvider<A, C> provider, Class<? extends TileEntity>... tileEntityClasses) {
        Objects.requireNonNull(provider, "provider");
        Objects.requireNonNull(tileEntityClasses, "tileEntityClasses");
        for (Class<? extends TileEntity> tileEntityClass : tileEntityClasses) {
            this.registerForBlockEntity(provider, tileEntityClass);
        }
    }

    @Override
    @SafeVarargs
    public final void registerSelf(Class<? extends TileEntity>... tileEntityClasses) {
        Objects.requireNonNull(tileEntityClasses, "tileEntityClasses");
        for (Class<? extends TileEntity> tileEntityClass : tileEntityClasses) {
            Objects.requireNonNull(tileEntityClass, "tileEntityClass");
            if (!this.apiClass.isAssignableFrom(tileEntityClass)) {
                throw new IllegalArgumentException("TileEntity class " + tileEntityClass.getName()
                        + " does not implement " + this.apiClass.getName());
            }
            this.registerForBlockEntity((tileEntity, context) -> this.apiClass.cast(tileEntity), tileEntityClass);
        }
    }

    @Override
    public void registerFallback(BlockApiProvider<A, C> fallbackProvider) {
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

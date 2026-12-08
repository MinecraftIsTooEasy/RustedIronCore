package moddedmite.rustedironcore.api.lookup;

import moddedmite.rustedironcore.internal.lookup.BlockApiLookupImpl;
import net.minecraft.Block;
import net.minecraft.ResourceLocation;
import net.minecraft.TileEntity;
import net.minecraft.World;

/**
 * Capability lookup registry for querying an API instance at a world block position.
 *
 * @param <A> queried API type
 * @param <C> optional lookup context type (for example {@link net.minecraft.EnumFace})
 */
public interface BlockApiLookup<A, C> {

    /**
     * Gets or creates the canonical {@link BlockApiLookup} instance for {@code lookupId}.
     */
    static <A, C> BlockApiLookup<A, C> get(ResourceLocation lookupId, Class<A> apiClass, Class<C> contextClass) {
        return BlockApiLookupImpl.get(lookupId, apiClass, contextClass);
    }

    /**
     * Queries the API at {@code (x, y, z)} if the block coordinates are valid and loaded.
     */
    default A find(World world, int x, int y, int z, C context) {
        if (world == null || y < 0 || y >= 256 || !world.blockExists(x, y, z)) {
            return null;
        }
        Block block = world.getBlock(x, y, z);
        int metadata = world.getBlockMetadata(x, y, z);
        TileEntity tileEntity = world.getBlockTileEntity(x, y, z);
        return this.find(world, x, y, z, block, metadata, tileEntity, context);
    }

    /**
     * Queries the API using pre-fetched block, metadata, and tile entity references.
     */
    A find(World world, int x, int y, int z, Block block, int metadata, TileEntity tileEntity, C context);

    /**
     * Registers a provider for one or more specific {@link Block} instances.
     */
    void registerForBlocks(BlockApiProvider<A, C> provider, Block... blocks);

    /**
     * Registers a provider for a single {@link TileEntity} class.
     */
    void registerForBlockEntity(BlockEntityApiProvider<A, C> provider, Class<? extends TileEntity> tileEntityClass);

    /**
     * Registers a provider for one or more {@link TileEntity} classes.
     */
    @SuppressWarnings("unchecked")
    void registerForBlockEntities(BlockEntityApiProvider<A, C> provider, Class<? extends TileEntity>... tileEntityClasses);

    /**
     * Registers one or more {@link TileEntity} classes that directly implement {@link #apiClass()}.
     */
    @SuppressWarnings("unchecked")
    void registerSelf(Class<? extends TileEntity>... tileEntityClasses);

    /**
     * Registers a fallback provider evaluated when no block or tile entity provider returned a non-null result.
     */
    void registerFallback(BlockApiProvider<A, C> fallbackProvider);

    ResourceLocation getId();

    Class<A> apiClass();

    Class<C> contextClass();

    @FunctionalInterface
    interface BlockApiProvider<A, C> {
        A find(World world, int x, int y, int z, Block block, int metadata, TileEntity tileEntity, C context);
    }

    @FunctionalInterface
    interface BlockEntityApiProvider<A, C> {
        A find(TileEntity tileEntity, C context);
    }
}

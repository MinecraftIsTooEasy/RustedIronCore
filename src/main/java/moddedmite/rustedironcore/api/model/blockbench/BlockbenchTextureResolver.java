package moddedmite.rustedironcore.api.model.blockbench;

/**
 * Client texture binding and animated UV mapping used while emitting model primitives.
 */
@FunctionalInterface
public interface BlockbenchTextureResolver {

    /**
     * Binds/uploads one texture before its vertices are emitted; requires the render thread.
     */
    void bind(BlockbenchTexture texture);

    /**
     * Maps UVs for the most recent bind's animation frame; the default preserves them.
     */
    default BlockbenchVector mapUv(BlockbenchTexture texture, BlockbenchVector uv) {
        return uv;
    }
}

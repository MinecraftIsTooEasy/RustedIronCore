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

    /**
     * Identifies the bound texture object and sampling state, before {@link #bind} is called.
     * Equal keys within this resolver permit consecutive sprites to share one draw. The default
     * keeps each model texture separate. Atlas resolvers may return one shared, non-null key;
     * they must keep that texture object's pixels unchanged until pending geometry is submitted.
     *
     * @param texture model texture about to be bound; non-null
     * @return non-null stable binding key, compared using {@link Object#equals(Object)}
     */
    default Object textureKey(BlockbenchTexture texture) {
        return texture;
    }

    /**
     * Optional affine equivalent of {@link #mapUv} for the most recent bind. Built-in resolvers
     * provide it so cached vertex data can bypass per-vertex callback and texture-map lookups.
     * Custom/nonlinear resolvers retain the original callback path by returning null.
     * Render thread only; query after {@link #bind} for the same texture.
     *
     * @param texture most recently bound model texture; non-null
     * @return immutable equivalent mapping, or null to invoke {@code mapUv} for each vertex
     */
    default BlockbenchUvTransform uvTransform(BlockbenchTexture texture) {
        return null;
    }
}

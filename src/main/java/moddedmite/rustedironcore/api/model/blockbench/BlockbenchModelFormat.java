package moddedmite.rustedironcore.api.model.blockbench;

/**
 * Runtime-relevant capabilities from Blockbench's ModelFormat registry.
 */
public record BlockbenchModelFormat(
        boolean perTextureUvSize, boolean animatedTextures, boolean textureMcmeta) {

}

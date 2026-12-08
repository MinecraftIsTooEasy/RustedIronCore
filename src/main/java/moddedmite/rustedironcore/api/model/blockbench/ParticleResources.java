package moddedmite.rustedironcore.api.model.blockbench;

/**
 * Pack-resource access for the upstream runtime. Images must report their actual decoded
 * dimensions.
 */
public interface ParticleResources {

    String effect(String identifier);

    int[] imageSize(String source);
}

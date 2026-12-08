package moddedmite.rustedironcore.api.model;

/**
 * The independent output targets in Minecraft 1.21.1's transparency post chain.
 */
public enum TransparencyTarget {

    TRANSLUCENT("Translucent"),
    ITEM_ENTITY("ItemEntity"),
    PARTICLES("Particles"),
    WEATHER("Weather"),
    CLOUDS("Clouds"),
    ADDITIVE_PARTICLES("AdditiveParticles");

    private final String sampler;

    TransparencyTarget(String sampler) {
        this.sampler = sampler;
    }

    public String sampler() {
        return sampler;
    }
}

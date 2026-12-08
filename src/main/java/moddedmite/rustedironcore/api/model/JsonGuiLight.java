package moddedmite.rustedironcore.api.model;

/**
 * The vanilla block-model {@code gui_light} policy.
 */
public enum JsonGuiLight {

    FRONT("front"),
    SIDE("side");

    private final String name;

    JsonGuiLight(String name) {
        this.name = name;
    }

    public static JsonGuiLight getByName(String name) {
        for (JsonGuiLight light : values()) {
            if (light.name.equals(name)) return light;
        }
        throw new IllegalArgumentException("Invalid gui light: " + name);
    }

    public boolean lightLikeBlock() {
        return this == SIDE;
    }
}

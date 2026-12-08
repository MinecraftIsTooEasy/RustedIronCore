package moddedmite.rustedironcore.api.model.blockbench;

import huix.glacier.util.Identifier;

import java.util.HashMap;
import java.util.Map;

/**
 * Explicit bindings from editor file/effect references to packaged resources.
 */
public final class BlockbenchEffects {

    private static final Map<String, Identifier> PARTICLES = new HashMap<>(),
            SOUNDS = new HashMap<>();

    /**
     * Binds an exact editor reference to a full resource path such as {@code example:particles/spark.json}.
     */
    public static void registerParticle(String reference, Identifier resource) {
        PARTICLES.put(reference, resource);
    }

    /**
     * Binds an exact editor reference to a full OGG path such as {@code example:sounds/click.ogg}.
     */
    public static void registerSound(String reference, Identifier resource) {
        SOUNDS.put(reference, resource);
    }

    /**
     * Resolves a binding or relative particle ID; unbound absolute editor paths throw.
     */
    public static Identifier particle(String reference) {
        Identifier registered = PARTICLES.get(reference);
        if (registered != null) return registered;
        Identifier id = resource(reference);
        return id.getPath().endsWith(".json")
                ? id
                : new Identifier(id.getNamespace(), "particles/" + id.getPath() + ".json");
    }

    /**
     * Resolves a binding or relative sound-file ID; unbound absolute editor paths throw.
     */
    public static Identifier sound(String reference) {
        Identifier registered = SOUNDS.get(reference);
        if (registered != null) return registered;
        Identifier id = resource(reference);
        return id.getPath().endsWith(".ogg")
                ? id
                : new Identifier(id.getNamespace(), "sounds/" + id.getPath() + ".ogg");
    }

    private static Identifier resource(String reference) {
        if (reference.matches("^[a-zA-Z]:[\\\\/].*") || reference.startsWith("/"))
            throw new IllegalArgumentException(
                    "Bind the editor file to a packaged resource through BlockbenchEffects: "
                            + reference);
        return new Identifier(reference);
    }
}

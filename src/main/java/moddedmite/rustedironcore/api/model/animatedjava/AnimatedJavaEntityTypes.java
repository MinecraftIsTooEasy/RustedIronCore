package moddedmite.rustedironcore.api.model.animatedjava;

import moddedmite.rustedironcore.api.entity.Interaction;

import net.minecraft.Entity;
import net.minecraft.EntityList;
import net.minecraft.World;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * Namespaced locator entity factories. Native names retain EntityList's actual constructors.
 */
public final class AnimatedJavaEntityTypes {

    private static final Map<String, Function<World, Entity>> TYPES = new HashMap<>();
    private static final Map<String, String> ALIASES =
            Map.ofEntries(
                    Map.entry("zombified_piglin", "PigZombie"), Map.entry("horse", "EntityHorse"),
                    Map.entry("iron_golem", "VillagerGolem"), Map.entry("magma_cube", "LavaSlime"),
                    Map.entry("mooshroom", "MushroomCow"), Map.entry("snow_golem", "SnowMan"),
                    Map.entry("ocelot", "Ozelot"), Map.entry("wither", "WitherBoss"),
                    Map.entry("end_crystal", "EnderCrystal"),
                    Map.entry("minecart", "MinecartRideable"),
                    Map.entry("potion", "ThrownPotion"),
                    Map.entry("ender_pearl", "ThrownEnderpearl"),
                    Map.entry("experience_orb", "XPOrb"),
                    Map.entry("experience_bottle", "XPBottle"),
                    Map.entry("tnt", "PrimedTnt"), Map.entry("fireball", "Fireball"));

    /**
     * Registers/replaces a locator factory during mod setup; use a namespaced mod ID.
     * This does not register the entity type with FML or configure native tracking/spawn packets.
     */
    public static void register(String id, Function<World, Entity> factory) {
        TYPES.put(id.contains(":") ? id : "minecraft:" + id, factory);
    }

    /**
     * Constructs a detached entity through a registered factory or a supported native alias.
     * The caller owns spawning it into the world; unknown or unavailable types throw.
     */
    public static Entity create(String id, World world) {
        String key = id.contains(":") ? id : "minecraft:" + id;
        if (key.equals("minecraft:interaction")) return new Interaction(world);
        Function<World, Entity> factory = TYPES.get(key);
        if (factory != null) return factory.apply(world);
        if (!key.startsWith("minecraft:"))
            throw new IllegalArgumentException("Unregistered locator entity: " + id);
        String path = key.substring(10);
        String legacy = ALIASES.get(path);
        if (legacy == null) {
            StringBuilder name = new StringBuilder();
            for (String part : path.split("_"))
                if (!part.isEmpty())
                    name.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
            legacy = name.toString();
        }
        Entity entity = EntityList.createEntityByName(legacy, world);
        if (entity == null)
            throw new IllegalArgumentException("No MITE entity exists for locator type: " + id);
        return entity;
    }
}

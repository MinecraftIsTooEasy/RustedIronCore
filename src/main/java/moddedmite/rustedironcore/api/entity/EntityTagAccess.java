package moddedmite.rustedironcore.api.entity;

import java.util.Set;

/**
 * Minecraft Entity's persistent command tags.
 */
public interface EntityTagAccess {

    /**
     * Returns the live mutable tag set; prefer add/remove methods to respect the entity's tag limit.
     */
    Set<String> ric$getTags();

    /**
     * Adds a tag below the 1024-tag limit; returns whether it was newly inserted.
     */
    boolean ric$addTag(String tag);

    /**
     * Removes a tag; returns whether it was present.
     */
    boolean ric$removeTag(String tag);
}

package moddedmite.rustedironcore.api.sound;

import net.minecraft.SoundPoolEntry;

/**
 * Client SoundManager bridge; instances participate in the game's global audio lifecycle.
 */
public interface ResourceSoundAccess {

    ResourceSoundInstance ric$playInstance(
            SoundPoolEntry entry,
            float x,
            float y,
            float z,
            float volume,
            float pitch,
            boolean relative);
}

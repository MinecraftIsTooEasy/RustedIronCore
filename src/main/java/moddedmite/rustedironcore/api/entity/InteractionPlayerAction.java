package moddedmite.rustedironcore.api.entity;

import net.minecraft.NBTTagCompound;

import java.util.UUID;

/**
 * Interaction.PlayerAction's persistent UUID and game-time timestamp.
 *
 * @param player    player UUID, not the transient numeric entity ID
 * @param timestamp world's total time in game ticks, not seconds or wall-clock time
 */
public record InteractionPlayerAction(UUID player, long timestamp) {

    public NBTTagCompound write() {
        NBTTagCompound result = new NBTTagCompound();
        long most = player.getMostSignificantBits(), least = player.getLeastSignificantBits();
        result.setIntArray(
                "player",
                new int[]{(int) (most >> 32), (int) most, (int) (least >> 32), (int) least});
        result.setLong("timestamp", timestamp);
        return result;
    }

    public static InteractionPlayerAction read(NBTTagCompound data) {
        int[] uuid = data.getIntArray("player");
        if (uuid.length != 4)
            throw new IllegalArgumentException("Interaction player UUID requires four integers");
        return new InteractionPlayerAction(
                new UUID(
                        (long) uuid[0] << 32 | uuid[1] & 0xffffffffL,
                        (long) uuid[2] << 32 | uuid[3] & 0xffffffffL),
                data.getLong("timestamp"));
    }
}

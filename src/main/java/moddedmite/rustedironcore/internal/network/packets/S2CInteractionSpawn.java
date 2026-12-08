package moddedmite.rustedironcore.internal.network.packets;

import moddedmite.rustedironcore.api.entity.EntityIdentity;
import moddedmite.rustedironcore.api.entity.Interaction;
import moddedmite.rustedironcore.network.Packet;
import moddedmite.rustedironcore.network.PacketByteBuf;

import net.minecraft.EntityPlayer;
import net.minecraft.Minecraft;
import net.minecraft.ResourceLocation;

import java.util.UUID;

/**
 * Native tracker spawn; later movement, metadata and removal use Minecraft's existing packets.
 */
public record S2CInteractionSpawn(
        int id,
        UUID uuid,
        double x,
        double y,
        double z,
        float width,
        float height,
        float yaw,
        float pitch,
        boolean response,
        UUID owner,
        String node)
        implements Packet {

    public static final ResourceLocation CHANNEL = new ResourceLocation("RIC", "interaction_spawn");

    public S2CInteractionSpawn(Interaction entity) {
        this(
                entity.entityId,
                EntityIdentity.uuid(entity),
                entity.posX,
                entity.posY,
                entity.posZ,
                entity.getWidth(),
                entity.getHeight(),
                entity.rotationYaw,
                entity.rotationPitch,
                entity.getResponse(),
                entity.owner(),
                entity.node());
    }

    public S2CInteractionSpawn(PacketByteBuf buffer) {
        this(
                buffer.readInt(),
                new UUID(buffer.readLong(), buffer.readLong()),
                buffer.readDouble(),
                buffer.readDouble(),
                buffer.readDouble(),
                buffer.readFloat(),
                buffer.readFloat(),
                buffer.readFloat(),
                buffer.readFloat(),
                buffer.readBoolean(),
                buffer.readBoolean() ? new UUID(buffer.readLong(), buffer.readLong()) : null,
                buffer.readString());
    }

    @Override
    public void write(PacketByteBuf buffer) {
        buffer.writeInt(id);
        buffer.writeLong(uuid.getMostSignificantBits());
        buffer.writeLong(uuid.getLeastSignificantBits());
        buffer.writeDouble(x);
        buffer.writeDouble(y);
        buffer.writeDouble(z);
        buffer.writeFloat(width);
        buffer.writeFloat(height);
        buffer.writeFloat(yaw);
        buffer.writeFloat(pitch);
        buffer.writeBoolean(response);
        buffer.writeBoolean(owner != null);
        if (owner != null) {
            buffer.writeLong(owner.getMostSignificantBits());
            buffer.writeLong(owner.getLeastSignificantBits());
        }
        buffer.writeString(node);
    }

    @Override
    public void apply(EntityPlayer player) {
        var world = Minecraft.getMinecraft().theWorld;
        if (world == null) return;
        Interaction entity = new Interaction(world);
        entity.setSynchronizedId(uuid);
        entity.setNodeIdentity(owner, node);
        entity.setDimensions(width, height);
        entity.setResponse(response);
        entity.setPositionAndRotation(x, y, z, yaw, pitch);
        entity.prevPosX = entity.lastTickPosX = x;
        entity.prevPosY = entity.lastTickPosY = y;
        entity.prevPosZ = entity.lastTickPosZ = z;
        entity.entityId = id;
        world.addEntityToWorld(id, entity);
    }

    @Override
    public ResourceLocation getChannel() {
        return CHANNEL;
    }
}

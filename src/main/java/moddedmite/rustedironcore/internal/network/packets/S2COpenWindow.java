package moddedmite.rustedironcore.internal.network.packets;

import moddedmite.rustedironcore.client.api.ClientWindowRegistry;
import moddedmite.rustedironcore.internal.network.Packets;
import moddedmite.rustedironcore.network.Packet;
import moddedmite.rustedironcore.network.PacketByteBuf;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.EntityClientPlayerMP;
import net.minecraft.EntityPlayer;
import net.minecraft.Packet100OpenWindow;
import net.minecraft.ResourceLocation;
import org.jetbrains.annotations.ApiStatus;

/** Internal name-based opening protocol; it never sends a native inventoryType number. */
@ApiStatus.Internal
public final class S2COpenWindow implements Packet {

    private static final int PROTOCOL_VERSION = 1;

    private final ResourceLocation type;
    private final boolean hasCoordinates;
    private final Packet100OpenWindow opening;

    public S2COpenWindow(ResourceLocation type, boolean hasCoordinates, Packet100OpenWindow opening) {
        this.type = type;
        this.hasCoordinates = hasCoordinates;
        this.opening = opening;
    }

    public S2COpenWindow(PacketByteBuf buffer) {
        int version = buffer.readUnsignedByte();
        if (version != PROTOCOL_VERSION)
            throw new IllegalArgumentException("Unsupported RIC window protocol version: " + version);
        this.type = new ResourceLocation(buffer.readUTF());
        int windowId = buffer.readUnsignedByte();
        if (windowId < 1 || windowId > 100)
            throw new IllegalArgumentException("Invalid window session ID: " + windowId);
        String title = buffer.readUTF();
        if (title.length() > 32)
            throw new IllegalArgumentException("Window title exceeds the native 32-character limit");
        int slotCount = buffer.readUnsignedByte();
        boolean useProvidedTitle = buffer.readBoolean();
        this.opening = new Packet100OpenWindow(windowId, -1, title, slotCount, useProvidedTitle);
        this.hasCoordinates = buffer.readBoolean();
        if (this.hasCoordinates)
            this.opening.setCoords(buffer.readInt(), buffer.readInt(), buffer.readInt());
    }

    @Override
    public void write(PacketByteBuf buffer) {
        buffer.writeByte(PROTOCOL_VERSION);
        buffer.writeUTF(this.type.toString());
        buffer.writeByte(this.opening.windowId);
        buffer.writeUTF(this.opening.windowTitle);
        buffer.writeByte(this.opening.slotsCount);
        buffer.writeBoolean(this.opening.useProvidedWindowTitle);
        buffer.writeBoolean(this.hasCoordinates);
        if (this.hasCoordinates) {
            buffer.writeInt(this.opening.x);
            buffer.writeInt(this.opening.y);
            buffer.writeInt(this.opening.z);
        }
    }

    @Override
    @Environment(EnvType.CLIENT)
    public void apply(EntityPlayer player) {
        ClientWindowRegistry.handleOpenWindow(
                (EntityClientPlayerMP) player, this.type, this.hasCoordinates, this.opening);
    }

    @Override
    public ResourceLocation getChannel() {
        return Packets.OpenWindow;
    }
}

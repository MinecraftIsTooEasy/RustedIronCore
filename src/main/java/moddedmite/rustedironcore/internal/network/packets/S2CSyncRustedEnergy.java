package moddedmite.rustedironcore.internal.network.packets;

import moddedmite.rustedironcore.api.energy.RustedEnergyContainerSync;
import moddedmite.rustedironcore.internal.network.Packets;
import moddedmite.rustedironcore.network.Packet;
import moddedmite.rustedironcore.network.PacketByteBuf;
import net.minecraft.EntityPlayer;
import net.minecraft.ResourceLocation;

/**
 * Synchronizes a 32-bit RustedEnergy (RE) slot inside an open player container.
 */
public final class S2CSyncRustedEnergy implements Packet {

    private final int windowId;
    private final int slotId;
    private final int energy;
    private final int capacity;

    public S2CSyncRustedEnergy(int windowId, int slotId, int energy, int capacity) {
        this.windowId = windowId;
        this.slotId = slotId;
        this.energy = energy;
        this.capacity = capacity;
    }

    public S2CSyncRustedEnergy(PacketByteBuf buf) {
        this(buf.readInt(), buf.readVarInt(), buf.readInt(), buf.readInt());
    }

    @Override
    public void write(PacketByteBuf buf) {
        buf.writeInt(this.windowId);
        buf.writeVarInt(this.slotId);
        buf.writeInt(this.energy);
        buf.writeInt(this.capacity);
    }

    @Override
    public void apply(EntityPlayer entityPlayer) {
        if (entityPlayer == null || entityPlayer.openContainer == null) {
            return;
        }
        if (entityPlayer.openContainer.windowId == this.windowId
                && entityPlayer.openContainer instanceof RustedEnergyContainerSync sync) {
            sync.ric$onRustedEnergySync(this.slotId, this.energy, this.capacity);
        }
    }

    @Override
    public ResourceLocation getChannel() {
        return Packets.SyncRustedEnergy;
    }

    public int getWindowId() {
        return this.windowId;
    }

    public int getSlotId() {
        return this.slotId;
    }

    public int getEnergy() {
        return this.energy;
    }

    public int getCapacity() {
        return this.capacity;
    }
}

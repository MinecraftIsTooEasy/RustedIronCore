# Networking and native registration

[Simplified Chinese](../../zh-CN/core/networking-and-registries.md) | [Documentation index](../README.md)

## Custom packets

`network.Packet` supplies `write`, `apply`, and `getChannel`; `PacketReader` registers decoders for each receiving side. Use `Network.sendToClient`, `sendToAllPlayers`, or client-only `sendToServer` after RIC's initialization and a connection exists. Do not call RIC's internal `initClient/initServer` sender setup.

Save as `ExampleNoticePacket.java`. Call `registerClientReader()` once during client initialization. Call `send(player,value)` from server gameplay code with a connected player:

```java
import moddedmite.rustedironcore.network.Network;
import moddedmite.rustedironcore.network.Packet;
import moddedmite.rustedironcore.network.PacketByteBuf;
import moddedmite.rustedironcore.network.PacketReader;
import net.minecraft.EntityPlayer;
import net.minecraft.ResourceLocation;
import net.minecraft.ServerPlayer;

public record ExampleNoticePacket(int value) implements Packet {

    public static final ResourceLocation CHANNEL = new ResourceLocation("example", "notice");

    public static void registerClientReader() {
        PacketReader.registerClientPacketReader(CHANNEL,
                buffer -> new ExampleNoticePacket(buffer.readVarInt()));
    }

    public static void send(ServerPlayer player, int value) {
        Network.sendToClient(player, new ExampleNoticePacket(value));
    }

    @Override
    public void write(PacketByteBuf buffer) {
        buffer.writeVarInt(value);
    }

    @Override
    public void apply(EntityPlayer player) {
        player.addChatMessage("Value: " + value);
    }

    @Override
    public ResourceLocation getChannel() {
        return CHANNEL;
    }
}
```

Channel strings must fit native MITE's **20-character** custom-payload limit, including the colon. Use your namespace. Client readers receive server-to-client packets; server readers receive client-to-server packets. Register each direction only where needed. Current `PacketReader` maps replace the previous decoder for the same channel; they do not negotiate versions or detect collisions automatically.

Write/read fields in exactly the same order and encoding. `readString` and `readUTF` are different formats. `PacketByteBuf` exposes signed/unsigned bytes/shorts, fixed integers, VarInts, floating-point values, item stacks, and raw streams; malformed/truncated data may throw. Native packet size limits still apply.

`apply` runs through the native game packet-handler path, not a worker pool. C2S actions must validate permissions, distance, loaded positions, container/session identity, and accepted values before changing authoritative state; receiving a request is not authorization. This library supplies transport, not automatic arbitrary object synchronization. Use [WindowTypes](../gameplay/windows-and-potions.md) for container opening instead of creating another window-number allocator.

## Registry facade

`RicRegistry.getInstance()` names already constructed native items/blocks, entities, TileEntities, biomes, achievements, and potion effects. Register during the appropriate common initialization stage with available native numeric IDs. For ordinary FML content registration, its native registration events remain valid; use one registration path per object. `registerBlock` also creates an `ItemBlock`, so do not create/register a second block item through another path.

Save as `ExampleRegistration.java`; call `register` once when the owned item already exists with an available native ID. The texture argument is a legacy item texture name, not a modern JSON model ID:

```java
import moddedmite.rustedironcore.api.RicRegistry;
import net.minecraft.Item;
import net.minecraft.ResourceLocation;

public final class ExampleRegistration {

    public static void register(Item item) {
        RicRegistry.getInstance().registerItem(item,
                new ResourceLocation("example", "device"),
                new ResourceLocation("example", "device"));
    }
}
```

`registerEntity(clazz,id,numericId)` also records the named entity identity; `registerEntityEgg` requires the entity mapping first. `registerTileEntity` names its NBT mapping; `registerTileEntityData` returns a separate native description-packet discriminator, not a global entity ID. Keep description data decoding and writer layouts aligned. `RicApi.getEntityType(clazz)` returns the registered/vanilla type or null.

Potion construction uses the checked factory in [Potions](../gameplay/windows-and-potions.md). `registry.Registries` and `RicPlugin` are marked internal; use the public facade rather than their maps or implementation classes. Registry names do not replace every native save ID or provide general cross-version save migration.

RIC's loader ID remains `rusted_iron_core`. Its bundled **resource** namespace is `ric`; neither implies a consuming mod should register content or packets in RIC's namespace.

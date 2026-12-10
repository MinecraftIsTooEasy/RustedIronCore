# 网络与原生注册

[English](../../en/core/networking-and-registries.md) | [中文文档目录](../README.md)

## 自定义包

`network.Packet` 定义 `write/apply/getChannel`，`PacketReader` 为接收端注册解码器。RIC 初始化且连接存在后，用 `Network.sendToClient/sendToAllPlayers` 或仅客户端的 `sendToServer`。不要调用内部 `initClient/initServer` 重设发送器。

保存为 `ExampleNoticePacket.java`，客户端初始化调用一次 `registerClientReader()`，服务端对已连接玩家调用 `send(player,value)`：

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

完整通道名含冒号最多 **20 字符**，使用自己命名空间。client reader 接收 S2C，server reader 接收 C2S，只在所需方向注册。同名通道目前直接覆盖，不自动协商版本或检查冲突。

字段读写顺序和编码要相同，`readString` 与 `readUTF` 不同。`PacketByteBuf` 提供有/无符号字节短整型、固定整数、VarInt、浮点、堆叠与流，非法/截断数据可能抛异常，原生包长限制仍有效。

`apply` 经过原生游戏包处理路径，不是工作线程池。C2S 修改权威状态前校验权限、距离、加载位置、容器/会话和值域，收到包不代表授权。接口只提供传输，不自动同步任意对象；开容器用 [WindowTypes](../gameplay/windows-and-potions.md)，不另造窗口分配器。

## 注册门面

`RicRegistry.getInstance()` 为已构造物品/方块、实体、方块实体、群系、成就和药水建立对应注册。对应公共阶段执行，原生数字 ID 必须可用。普通 FML 注册事件仍可用，同一对象选择一条路径。`registerBlock` 会创建 `ItemBlock`，不要再另建第二个方块物品。

保存为 `ExampleRegistration.java`，物品使用可用原生 ID 构造后调用一次；纹理参数是旧物品贴图名，不是 JSON 模型 ID：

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

实体先 `registerEntity`，再注册刷怪蛋；`registerTileEntity` 注册 NBT 名称，`registerTileEntityData` 返回独立描述包类型，读写布局需一致。`RicApi.getEntityType(clazz)` 返回模组/原版实体名称，找不到为 null。

药水用 [Potions](../gameplay/windows-and-potions.md) 检查工厂。`registry.Registries` 和 `RicPlugin` 已标内部接口，不直接操作其映射或实现类。名称不能替代所有原生数字 ID，也不提供任意存档迁移。

RIC 加载 ID 是 `rusted_iron_core`，内置资源命名空间为 `ric`；接入方的内容和包使用自己的命名空间。

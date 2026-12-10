# 窗口类型与药水注册

[English](../../en/gameplay/windows-and-potions.md) | [中文文档目录](../README.md)

窗口公共 API 位于 `moddedmite.rustedironcore.api.gui`；界面工厂位于 `moddedmite.rustedironcore.client.api.ClientWindowRegistry`；药水注册位于 `moddedmite.rustedironcore.api.potion.Potions`。

公共注册在模组主初始化中执行一次；界面工厂只在客户端初始化中注册。开窗由服务端游戏线程调用，工厂由客户端处理开窗包时调用。公共注册类不导入 GUI 类。药水注册同样在公共初始化中执行，两端使用相同模组和注册配置。

## 窗口的两个编号

新窗口通过完整名称（例如 `example:properties`）识别界面种类。RIC 在自己的 `RIC:open_window` 通道中发送名称，客户端用本地同名注册项选择界面工厂；没有全局窗口类型数字，也不需要分配或协商原生字节编号。两端注册顺序不同不会影响匹配。

`Packet100OpenWindow.inventoryType` 是原生及旧模组使用的窗口类型数字。原生类型占用 0–13，旧模组可能写死其他数字，例如 MITE-ITE 的锻造台使用 14。RIC 的新接口不占用这些数字，因此不会与这些固定编号争用。

`ServerPlayer.currentWindowId` / `Container.windowId` 表示一次打开窗口的会话，原生按 1–100 循环，用于匹配点击、物品同步和关闭数据包。`Network.nextWindowId(player)` 推进该会话编号，不负责分配界面种类。

### 注册与打开

公共初始化时在两端注册同一名称及坐标布局。名称必须唯一；`example:properties` 和 `another:properties` 是两个不同类型。

各代码块可保存为同名 Java 文件；公共初始化时首次访问 `PropertiesWindows.PROPERTIES` 完成注册。

```java
import moddedmite.rustedironcore.api.gui.WindowType;
import moddedmite.rustedironcore.api.gui.WindowTypes;
import net.minecraft.ResourceLocation;

public final class PropertiesWindows {

    public static final WindowType PROPERTIES =
            WindowTypes.register(new ResourceLocation("example", "properties"));
}
```

客户端初始化时注册界面工厂，公共注册类不引用客户端 GUI 类。调用 `PropertiesWindowScreens.register` 时传入所属模组的界面构造函数，例如 `PropertiesScreen::new`：

```java
import moddedmite.rustedironcore.client.api.ClientWindowRegistry;
import net.minecraft.EntityClientPlayerMP;
import net.minecraft.GuiContainer;

import java.util.function.Function;

public final class PropertiesWindowScreens {

    public static void register(Function<EntityClientPlayerMP, ? extends GuiContainer> screens) {
        ClientWindowRegistry.register(PropertiesWindows.PROPERTIES,
                (player, packet) -> screens.apply(player));
    }
}
```

工厂返回 `GuiContainer`，内部创建与服务端槽位布局相同的 `Container`。RIC 校验槽位数量，设置客户端的 `openContainer` 和 `windowId`，再显示界面，不需要模组单独注入 `Packet100OpenWindow`。

为保持已有工厂签名，`packet` 参数继续使用 `Packet100OpenWindow` 承载开窗信息。名称方式下它只是本地数据视图，不会作为原生开窗包发送：`inventoryType` 为 -1，窗口身份来自注册的 `WindowType`。`packet.hasCoords()` 反映数据是否携带坐标，坐标值仍从 `packet.x/y/z` 读取。

服务端在完成权限与交互检查后调用以下方法，传入所属模组新建的容器：

```java
import moddedmite.rustedironcore.api.gui.WindowTypes;
import net.minecraft.Container;
import net.minecraft.ServerPlayer;

public final class OpenPropertiesWindow {

    public static void open(ServerPlayer player, Container container) {
        WindowTypes.open(player, PropertiesWindows.PROPERTIES, container, "example.properties", false);
    }
}
```

此方法关闭先前打开的容器、推进会话编号、发送开窗包、设置服务端容器并调用原生 `addCraftingToCrafters`，同时建立首次物品同步和后续槽位/进度更新监听。`false` 表示标题为翻译键，界面按 `packet.useProvidedWindowTitle` 解释 `packet.windowTitle`；RIC 不替自定义界面绘制或翻译标题。标题最多 32 个 UTF-16 字符，计入玩家背包后的总槽位数最多 255。

`open` 需要新建的 `Container`，不能传玩家当前的 `openContainer` 或原生 `inventoryContainer`。距离、方块存在性和权限由调用方及 `Container.canInteractWith` 负责，RIC 不绕过这些条件。

方块窗口可通过 `WindowTypes.register(id, true)` 声明携带坐标，使用带 `x, y, z` 的 `open` 重载。客户端从 `packet.x/y/z` 读取坐标。开窗包包含坐标标志，RIC 在调用工厂前验证它与客户端注册声明一致。

```java
import moddedmite.rustedironcore.api.gui.WindowType;
import moddedmite.rustedironcore.api.gui.WindowTypes;
import net.minecraft.Container;
import net.minecraft.ResourceLocation;
import net.minecraft.ServerPlayer;

public final class MachineWindows {

    public static final WindowType MACHINE =
            WindowTypes.register(new ResourceLocation("example", "machine"), true);

    // 公共初始化时首次访问 MACHINE；此方法仅在服务端交互检查通过后调用。
    public static void open(ServerPlayer player, Container container, int x, int y, int z) {
        WindowTypes.open(player, MACHINE, container, "container.example.machine", false, x, y, z);
    }
}
```

客户端初始化时调用以下注册方法。传入的工厂从 `packet.x/y/z` 创建所属模组的界面，例如 `(player, packet) -> new MachineScreen(player, packet.x, packet.y, packet.z)`：

```java
import moddedmite.rustedironcore.client.api.ClientWindowRegistry;
import net.minecraft.EntityClientPlayerMP;
import net.minecraft.GuiContainer;
import net.minecraft.Packet100OpenWindow;

import java.util.function.BiFunction;

public final class MachineWindowScreens {

    public static void register(
            BiFunction<EntityClientPlayerMP, Packet100OpenWindow, ? extends GuiContainer> screens) {
        ClientWindowRegistry.register(MachineWindows.MACHINE, screens);
    }
}
```

两端必须包含支持名称开窗协议的 RIC 构建，并注册相同名称及坐标布局。客户端缺少类型、缺少界面工厂、布局声明或槽位数量不一致时会明确报错，不按其他类型打开，也不回退到固定数字。协议每次开窗都发送完整名称，不缓存连接或世界专属的数字映射；重连、切换服务器和单人集成服务器不会残留映射。

| 入口 | 返回值及失败条件 |
| --- | --- |
| `WindowTypes.register(name[, coordinates])` | 返回按名称传输的 `WindowType`；重复名称抛出 `IllegalArgumentException` |
| `WindowTypes.get(name)` | 返回注册类型；不存在时为 `null` |
| `WindowType.hasFixedNetworkId()` | 新接口注册的类型返回 `false` |
| `WindowType.networkId()` | 仅用于显式数字注册的类型；名称类型调用时抛出 `IllegalStateException` |
| `ClientWindowRegistry.register(type, factory)` | 重复工厂抛出 `IllegalArgumentException`；工厂必须返回非空 `GuiContainer` |
| `WindowTypes.open(...)` | 无返回值；坐标重载与声明不符、重复使用已打开容器或超出包长度限制时抛出 `IllegalArgumentException` |

客户端类型、工厂、坐标布局及槽位数量不匹配时抛出 `IllegalStateException`。`requireRegistered` 和 `handleOpenWindow` 标记为内部桥接方法，普通模组通过上表入口接入。

### 旧数字接口

`WindowTypes.register(name, number[, coordinates])` 保留用于明确需要原生开窗包的接入，数字范围为 14–255。`WindowTypes.get(number)` 仅查询这些显式数字注册项；原生类型、名称类型及未注册数字返回 `null`。该旧路径只检查 RIC 已知的数字占用，无法发现旧模组私有 Mixin 写死的编号。新窗口优先使用上面的名称接口。

## 药水效果 ID

药水效果 ID 与药水物品的 metadata 不同。FML 将 `Potion.potionTypes` 扩展到 256，效果同步包仍按一个字节发送，新增效果使用 24–255。

`Potions` 提供工厂注册，先完成原生药水初始化，再检查空位并构造实例。公共初始化时在两端各调用一次以下方法：

```java
import moddedmite.rustedironcore.api.potion.Potions;
import moddedmite.rustedironcore.api.util.PotionExtend;
import net.minecraft.Potion;
import net.minecraft.ResourceLocation;

public final class ExamplePotions {

    public static Potion registerSlow() {
        return Potions.register(
                new ResourceLocation("example", "slow"),
                numericId -> new PotionExtend(numericId, true, 0x808080)
                        .setPotionName("effect.example.slow"));
    }
}
```

自动模式复用 FML 的 `IdUtil.getNextPotionId()`，并跳过已占用槽位；FML 3.4.x 分配器遗漏的末尾 ID 255 由 RIC 补齐。需要固定数字兼容时，可显式注册：

```java
import moddedmite.rustedironcore.api.potion.Potions;
import moddedmite.rustedironcore.api.util.PotionExtend;
import net.minecraft.Potion;
import net.minecraft.ResourceLocation;

public final class FixedPotions {

    public static Potion registerWard() {
        return Potions.register(
                new ResourceLocation("example", "ward"), 40,
                numericId -> new PotionExtend(numericId, false, 0x80C0FF)
                        .setPotionName("effect.example.ward"));
    }
}
```

数字和名称占用检查在工厂调用前执行。工厂必须只构造一个药水并使用传入的数字；抛出异常或返回其他数字属于工厂错误，不提供对原生药水构造副作用的回滚。

名称与数字仍是两套标识：`Potions.get(name)` 查询药水，`Potions.getKey(potion)` 查询名称，两者查询不到时均返回 `null`；数字 ID 读取 `potion.id` 或 `potion.getId()`。名称注册不会自动生成翻译、图标、酿造配方或效果行为，这些仍由具体药水实现。

`RicRegistry.getInstance().registerPotion(name, factory)` 及固定 ID 重载使用相同实现。已有 `registerPotion(potion, name)` 保留，适用于已经构造并放入原生表中的实例；同名同实例再次注册可重复执行，覆盖其他实例或把同一实例另起名称会报错。该旧入口在构造后接收实例，不能提前阻止直接调用原生构造器造成的数字槽位覆盖；新代码应使用工厂入口。

| 情况 | 结果 |
| --- | --- |
| 名称重复、固定数字占用、数字超出 24–255、工厂未使用分配数字 | `IllegalArgumentException` |
| 自动分配耗尽全部可用数字 | `IllegalStateException` |
| 查询未注册名称或未命名的药水实例 | `null` |

客户端与服务端必须使用一致的数字映射；已有存档也按数字 ID 保存效果。自动模式需保持两端以及后续版本的注册顺序一致；固定模式需保持所选数字不变并避开旧模组的直接注册。名称映射不提供存档迁移或跨端 ID 协商。

普通模组可在主初始化中直接使用工厂注册，无需依赖旧的 `Handlers.PotionRegistry` 回调时机。RIC 按无符号字节还原存档和客户端效果包中的 ID，避免 128–255 被当成负数；不改变 NBT、网络字节布局或跨端数字映射协议。

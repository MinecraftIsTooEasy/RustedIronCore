# 窗口类型与药水注册

窗口公共 API 位于 `moddedmite.rustedironcore.api.gui`；界面工厂位于 `moddedmite.rustedironcore.client.api.ClientWindowRegistry`；药水注册位于 `moddedmite.rustedironcore.api.potion.Potions`。

公共注册在模组主初始化中执行一次；界面工厂只在客户端初始化中注册。开窗由服务端游戏线程调用，工厂由客户端处理开窗包时调用。公共注册类不导入 GUI 类。药水注册同样在公共初始化中执行，两端使用相同模组和注册配置。

## 窗口的两个编号

`Packet100OpenWindow.inventoryType` 表示界面种类，客户端与服务端必须使用相同的固定编号。原生类型常量位于 `Packet100OpenWindow.TYPE_*`，占用 0–13。模组类型可使用 14–255，但必须避开没有接入 RIC 的旧模组所占编号，例如 MITE-ITE 的锻造台使用 14。

`ServerPlayer.currentWindowId` / `Container.windowId` 表示一次打开窗口的会话，原生按 1–100 循环，用于匹配点击、物品同步和关闭数据包。`Network.nextWindowId(player)` 推进该会话编号，不负责分配界面种类。

### 注册与打开

公共初始化时在两端注册同一类型。名称和数字都不能重复；RIC 不按模组加载顺序自动分配窗口类型，也不替换原生 0–13 的处理。

```java
public static final WindowType PROPERTIES =
        WindowTypes.register(new ResourceLocation("example", "properties"), 30);
```

客户端初始化时注册界面工厂，公共注册类不引用客户端 GUI 类：

```java
ClientWindowRegistry.register(PROPERTIES, (player, packet) -> new PropertiesScreen(player));
```

工厂返回 `GuiContainer`，内部创建与服务端槽位布局相同的 `Container`。RIC 设置客户端的 `openContainer` 和 `windowId`，再显示界面，不需要模组单独注入 `Packet100OpenWindow`。

服务端在完成权限与交互检查后打开新容器：

```java
WindowTypes.open(player, PROPERTIES, new PropertiesContainer(player), "example.properties", false);
```

此方法关闭先前打开的容器、推进会话编号、发送开窗包、设置服务端容器并调用原生 `addCraftingToCrafters`，同时建立首次物品同步和后续槽位/进度更新监听。`false` 表示标题为翻译键，界面按 `packet.useProvidedWindowTitle` 解释 `packet.windowTitle`；RIC 不替自定义界面绘制或翻译标题。标题最多 32 个 UTF-16 字符，计入玩家背包后的总槽位数最多 255。

`open` 需要新建的 `Container`，不能传玩家当前的 `openContainer` 或原生 `inventoryContainer`。距离、方块存在性和权限由调用方及 `Container.canInteractWith` 负责，RIC 不绕过这些条件。

方块窗口可通过 `WindowTypes.register(id, number, true)` 声明携带坐标，使用带 `x, y, z` 的 `open` 重载。客户端从 `packet.x/y/z` 读取坐标。两端的坐标布局声明也必须一致，否则原生包无法正确解码。

```java
public static final WindowType MACHINE =
        WindowTypes.register(new ResourceLocation("example", "machine"), 31, true);

// 客户端初始化；MachineScreen 内部建立相同槽位布局的容器。
ClientWindowRegistry.register(MACHINE, (player, packet) ->
        new MachineScreen(player, packet.x, packet.y, packet.z));

// 服务端交互通过后。
WindowTypes.open(player, MACHINE, new MachineContainer(player, x, y, z),
        "container.example.machine", false, x, y, z);
```

重复编号检测覆盖通过此 API 注册的类型；无法自动识别旧模组私有 Mixin 中写死的编号。跨端未注册、编号或布局不一致不会由本 API 自动协商。

| 入口 | 返回值及失败条件 |
| --- | --- |
| `WindowTypes.register(name, number[, coordinates])` | 返回 `WindowType`；重复名称、重复数字或数字超出 14–255 时抛出 `IllegalArgumentException` |
| `WindowTypes.get(name)` / `get(number)` | 返回注册类型；不存在时为 `null`，原生 0–13 也返回 `null` |
| `ClientWindowRegistry.register(type, factory)` | 重复工厂抛出 `IllegalArgumentException`；工厂必须返回非空 `GuiContainer` |
| `WindowTypes.open(...)` | 无返回值；坐标重载与声明不符、重复使用已打开容器或超出包长度限制时抛出 `IllegalArgumentException` |

已注册的窗口没有客户端工厂时会抛出 `IllegalStateException`。未通过 RIC 注册的类型继续由原生或旧模组的窗口处理路径负责。`requireRegistered` 和 `handleOpenWindow` 标记为内部桥接方法，普通模组通过上表入口接入。

## 药水效果 ID

药水效果 ID 与药水物品的 metadata 不同。FML 将 `Potion.potionTypes` 扩展到 256，效果同步包仍按一个字节发送，新增效果使用 24–255。

`Potions` 提供工厂注册，先完成原生药水初始化，再检查空位并构造实例：

```java
Potion slow = Potions.register(
        new ResourceLocation("example", "slow"),
        numericId -> new PotionExtend(numericId, true, 0x808080)
                .setPotionName("effect.example.slow"));
```

自动模式复用 FML 的 `IdUtil.getNextPotionId()`，并跳过已占用槽位；FML 3.4.x 分配器遗漏的末尾 ID 255 由 RIC 补齐。需要固定数字兼容时，可显式注册：

```java
Potion ward = Potions.register(
        new ResourceLocation("example", "ward"), 40,
        numericId -> new PotionExtend(numericId, false, 0x80C0FF)
                .setPotionName("effect.example.ward"));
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

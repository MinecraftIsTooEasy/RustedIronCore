# 事件、生命周期与 API 导航

[English](../../en/core/events-and-api-map.md) | [中文文档目录](../README.md)

## 注册生命周期

在模组初始化时订阅一次，并早于所需事件阶段。公共/服务端契约放在公共初始化，渲染、界面、按键和提示放在仅客户端入口。`Handlers.Initialization` 观察客户端/服务器启动完成，不能代替提前注册；具体回调以参数和端侧契约为准。

`AbstractHandler.register` 只对相同监听器对象去重，不会合并每次新建的等价监听器；需要注销时保留实例。监听列表不是并发事件总线，不要在遍历中或工作线程修改订阅。`EventHandler` 依次调用 pre、普通和 post 消费者。`StagedHandler` 由初始化阶段驱动，不是持续 tick 事件，不应假定任意晚订阅都补发。新药水使用 `Potions.register`。

## 示例：原生成就事件

保存为 `CraftedAchievement.java`，目标物品和成就注册后调用一次 `register(targetItem, achievement)`，将合成事件连接到已有成就：

```java
import moddedmite.rustedironcore.api.event.Handlers;
import moddedmite.rustedironcore.api.event.listener.IAchievementListener;
import net.minecraft.Achievement;
import net.minecraft.EntityPlayer;
import net.minecraft.Item;
import net.minecraft.ItemStack;

public final class CraftedAchievement {

    public static void register(Item target, Achievement achievement) {
        Handlers.Achievement.register(new IAchievementListener() {
            @Override
            public void onItemCrafted(EntityPlayer player, ItemStack stack) {
                if (stack.getItem() == target) player.triggerAchievement(achievement);
            }
        });
    }
}
```

`Handlers.Achievement` 提供事件，不等于 JSON 进度定义；后者见 [成就与进度](../gameplay/advancements.md)。实际条件与服务端权威由所属模组负责。

## Handler 索引

下表是 `moddedmite.rustedironcore.api.event.Handlers` 的全部字段，链接指向实际契约：

| Handler | 用途 |
| --- | --- |
| [`Plant`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/PlantHandler.java) | 土壤、耕作、催生与作物生长 |
| [`BeaconUpdate`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/BeaconUpdateHandler.java) | 信标基底与激活物品 |
| [`BiomeDecoration`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/BiomeDecorationHandler.java) | 群系装饰 |
| [`BiomeGenerate`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/BiomeGenerateHandler.java) | 群系生成与结构群系选择 |
| [`Enchanting`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/EnchantingHandler.java) | 附魔数量与等级规则 |
| [`EntityMobMixin`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/EntityMobMixinHandler.java) | 生物 NBT 读写回调 |
| [`FurnaceUpdate`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/FurnaceUpdateHandler.java) | 熔炉过程与计时 |
| [`GravelDrop`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/GravelDropHandler.java) | 沙砾掉落 |
| [`PlayerEvent`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/PlayerEventHandler.java) | 服务端登录与退出 |
| [`ArrowRegister`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/ArrowRegisterHandler.java) | 箭材料与贴图 |
| [`PropertiesRegistry`](../../../src/main/java/moddedmite/rustedironcore/api/event/StagedHandler.java) | 旧属性初始化阶段，需要提前订阅 |
| [`Smelting`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/SmeltingHandler.java) | 熔炼配方 |
| [`Sacrifice`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/SacrificeHandler.java) | 物品献祭经验规则 |
| [`SpawnCondition`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/SpawnConditionHandler.java) | 生成条件，群系刷怪表仍单独维护 |
| [`Crafting`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/CraftingHandler.java) | 合成、修理与配方修改 |
| [`Trading`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/TradingHandler.java) | 村民职业、贴图与交易 |
| [`Combat`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/CombatHandler.java) | 战斗回调 |
| [`Tick`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/TickHandler.java) | 客户端、服务端、实体与渲染 tick |
| [`LootTable`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/LootTableHandler.java) | 结构与地物战利品 |
| [`PlayerAttribute`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/PlayerAttributeHandler.java) | 玩家属性上限 |
| [`EntityAttribute`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/EntityAttributeHandler.java) | 生物属性 |
| [`EntityTracker`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/EntityTrackerHandler.java) | 原生非生物实体生成追踪 |
| [`TimedTask`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/TimedTaskHandler.java) | 延时且满足条件后执行的任务 |
| [`PotionRegistry`](../../../src/main/java/moddedmite/rustedironcore/api/event/StagedHandler.java) | 已弃用，优先使用 Potions.register |
| [`Achievement`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/AchievementHandler.java) | 合成、拾取、熔炼与维度旅行成就事件 |
| [`Barbecue`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/BarbecueHandler.java) | 原生火烤物品转换 |
| [`Initialization`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/InitializationHandler.java) | 客户端和服务端启动完成 |
| [`WorldLoad`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/WorldLoadHandler.java) | 客户端世界加载 |
| [`ChunkLoad`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/ChunkLoadHandler.java) | 区块加载与卸载 |
| [`Connection`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/ConnectionHandler.java) | 连接生命周期 |
| [`Keybinding`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/KeybindingHandler.java) | 客户端按键注册 |
| [`JsonModel`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/JsonModelHandler.java) | 客户端 JSON 模型注册 |
| [`ArmorModel`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/ArmorModelHandler.java) | 原生护甲模型钩子 |
| [`WorldInfo`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/WorldInfoHandler.java) | level.dat 数据 |
| [`Structure`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/StructureHandler.java) | 已弃用，优先使用 MapGen |
| [`TileEntityData`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/TileEntityDataHandler.java) | 原生方块实体描述包分派 |
| [`OreGeneration`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/OreGenerationHandler.java) | 矿物生成 |
| [`StructureNBT`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/StructureNBTHandler.java) | 结构 NBT |
| [`Tooltip`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/TooltipHandler.java) | 客户端物品提示 |
| [`FoodEffectTooltip`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/FoodEffectTooltipHandler.java) | 客户端食物效果提示 |
| [`Dimension`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/DimensionHandler.java) | 维度上下文 |
| [`Command`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/CommandHandler.java) | ICommand 与命令补全树注册 |
| [`MapGen`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/MapGenHandler.java) | 地图生成与结构 |
| [`EntityEvent`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/EntityEventHandler.java) | 实体生成、死亡、更新、伤害、摔落、跳跃 |
| [`Screen`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/ScreenHandler.java) | GUI 生命周期与绘制 |

`TimedTask.registerTimedTask(ticks, condition, task)` 要求正 tick 数；倒计时后持续检查条件，满足时执行一次。它不是后台执行器，也不会自动跨服务器重启保存。

## Handlers 之外的 API

| 包与入口 | 指南 |
| --- | --- |
| `api.advancement` | [成就、条件、奖励与数据生成](../gameplay/advancements.md) |
| `api.block/item/entity/plant/world` | [玩法契约与原生基类](../gameplay/gameplay-and-world.md) |
| `api.gui/potion` | [窗口与药水](../gameplay/windows-and-potions.md) |
| `api.chat/resource/sound` | [文本、资源与声音](resources-sound-and-text.md) |
| `api.hud`、`client.api.hud` | [HUD](../rendering/hud-api.md) |
| `api.lookup/energy` | [能力查询与 RE（WIP）](../gameplay/lookup-and-energy.md) |
| `api.multiblock` | [多方块](../gameplay/multiblocks.md) |
| `api.math` | [数学](math.md) |
| `api.model` | [JSON 模型](../rendering/json-models.md) |
| `api.model.blockbench/animatedjava` | [BB/AJ](../rendering/blockbench-models.md) |
| `api.model.equipment` | [装备](../rendering/equipment-models.md) |
| `network`、`api.RicRegistry` | [网络与注册](networking-and-registries.md) |

其他公开入口还有 `api.keybinding.KeybindingV1`、`api.render.RenderAPI`、`api.player.PlayerAPI` / `ServerPlayerAPI` / `ClientPlayerAPI`、`api.util` 及 `api.accessor.Accessor`。遵守各自源码契约，不要把所有 API 当作注册事件。`RicPlugin`、`registry.Registries` 标记为内部接口，`internal`、Mixin 与注册器实现类不是常规接入目标。

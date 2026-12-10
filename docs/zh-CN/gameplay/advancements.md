# 原生成就与 JSON 进度系统

[English](../../en/gameplay/advancements.md) | [中文文档目录](../README.md)

RIC 同时提供原生成就事件/名称注册与 JSON 进度。进度系统支持条件、组合要求、奖励、保存、客户端同步、原生成就界面的标签进度树、Toast 和公告。

## 原生成就

用 FML 可用成就 ID 构造原生 `Achievement`，按 FML/原生成就生命周期注册统计并提供翻译，再用 `RicRegistry.getInstance().registerAchievement(achievement, id)` 加入 RIC 名称映射。该门面本身只记录名称，不替你完成全部原生统计注册。`Handlers.Achievement` 提供合成、拾取、熔炼和维度旅行回调，见 [事件指南](../core/events-and-api-map.md)。

## 资源定义

同一 ID 选择一种布局，不要重复存放：

| 资源 | ID |
| --- | --- |
| `data/example/advancements/device.json`，1.20 约定 | `example:device` |
| `data/example/advancement/device.json`，1.21 约定 | `example:device` |
| `assets/example/advancements/device.json`，旧路径 | `example:device` |

模组数据由服务端加载。初始化时可用 `Advancements.registerDataPack(Path)` 增加目录/ZIP，世界 `datapacks` 中的条目优先级更高。以下是 `device.json`：

```json
{
  "display": {
    "icon": {"item": "minecraft:diamond"},
    "title": {"translate": "example.advancement.device.title"},
    "description": {"translate": "example.advancement.device.description"},
    "frame": "task",
    "show_toast": true,
    "announce_to_chat": true,
    "hidden": false
  },
  "criteria": {
    "activate": {"trigger": "minecraft:impossible"}
  },
  "rewards": {"experience": 10}
}
```

语言文件补齐标题/描述。`minecraft:impossible` 表示由所属模组的**服务端玩法事件**显式授予，不自动完成：

```java
import moddedmite.rustedironcore.api.advancement.Advancements;
import net.minecraft.ResourceLocation;
import net.minecraft.ServerPlayer;

public final class DeviceProgress {

    public static boolean activated(ServerPlayer player) {
        return Advancements.award(player,
                new ResourceLocation("example", "device"), "activate");
    }
}
```

返回值表示条件是否改变；定义/条件不存在或已授予时不会产生新授予。`revoke` 移除进度，`getProgress(player)` 获取玩家状态。授予需要逻辑服务端的实际服务端玩家，客户端显示不代表获得服务端进度。

## 自定义条件与 Java 定义

保存为 `ExampleAdvancements.java`，公共初始化且定义加载前调用一次 `register()`，在服务端实际操作中调用 `onAction`：

```java
import com.google.gson.JsonObject;
import moddedmite.rustedironcore.api.advancement.Advancement;
import moddedmite.rustedironcore.api.advancement.Advancements;
import moddedmite.rustedironcore.api.advancement.CriterionCodec;
import moddedmite.rustedironcore.api.advancement.SimpleCriterionTrigger;
import net.minecraft.ResourceLocation;
import net.minecraft.ServerPlayer;

public final class ExampleAdvancements {

    public static final SimpleCriterionTrigger<Integer> COUNT = Advancements.registerTrigger(
            new ResourceLocation("example", "action_count"),
            new SimpleCriterionTrigger<>(new CriterionCodec<>(
                    json -> json.get("count").getAsInt(),
                    count -> {
                        JsonObject json = new JsonObject();
                        json.addProperty("count", count);
                        return json;
                    })));

    public static void register() {
        Advancement.builder().addCriterion("three_actions", COUNT.createCriterion(3))
                .register(new ResourceLocation("example", "three_actions"));
    }

    public static void onAction(ServerPlayer player, int actualCount) {
        COUNT.trigger(player, requiredCount -> actualCount >= requiredCount);
    }
}
```

`CriterionCodec` 提供条件读写函数。旧式条件可覆写 `createInstance(JsonObject)` 并用 `createCriterion(conditions, instance)`。触发器 ID 与条件名需唯一，重复注册报错。资源中的对应条件为 `"trigger": "example:action_count"` 与 `"conditions": {"count": 3}`。

`requirements` 组间为 AND、组内为 OR：`[["a"],["b"]]` 要求两者，`[["a","b"]]` 满足其一即可；名称必须有效且全部被覆盖。父节点控制界面树，不阻止子节点积累条件。

## 适配与奖励

初始化、资源加载/重载前注册物品解析器/标签、方块标签/状态、实体、附魔、药水效果、群系、结构、药水物品谓词、物品组件、战利品条件/函数、统计与加载条件。优先用带 namespace 的 `registerItemResolver`，不属于自己的 ID 返回 null，解析结果会复制。

`registerReward(kind,id,Consumer<ServerPlayer>)` 接入所属模组的战利品/配方/函数奖励，`onCompleted` 订阅完成，奖励在服务端执行。任意新版命令、类、组件及缺少的玩法需所属模组适配，不支持条件会给诊断，不会默认为匹配。

## 保存、重载与生成

条件时间戳与配方解锁保存到玩家数据，跨死亡/维度保留并同步客户端。用 `Advancements.reload()` 刷新服务端定义，不继续使用上次重载前缓存的定义；管理入口为 `/advancement`。

`Advancement.builder()` 提供父节点、显示、条件、要求、奖励；`build(id)` 创建，`register(id)` 同时注册。`AdvancementGenerator.generate(output,singularDirectory,providers...)` 在 true 时输出 `data/<namespace>/advancement/`，否则为 `advancements/`。重复 ID、非法路径报错，文件错误为 `IOException`。生成属于开发阶段，不放在 tick 中执行。

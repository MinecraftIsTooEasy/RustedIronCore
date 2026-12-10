# 玩法、方块、实体与世界

[English](../../en/gameplay/gameplay-and-world.md) | [中文文档目录](../README.md)

本页补充 [Handlers](../core/events-and-api-map.md) 之外的契约。对应公共阶段构造/注册一次，权威玩法和世界修改在逻辑服务端，中键选取和渲染属于客户端。

## 床与方块/物品

| API | 用途 |
| --- | --- |
| `BedBlock(id,Supplier<Item>)` | 原生双部件床，含激活、掉落、中键选取。 |
| `BedItem(id,Supplier<BlockBed>)` | 对应床方块放置，supplier 在两对象存在后解析循环引用。 |
| `Bed` | 无法继承时实现，扩展识别、方向、占用、重生点和激活。 |
| `DoorBlock/PaneBlock/SlabBlock/StairsBlock/WallBlock/WorkbenchBlock` | 原生基类，构造前核对元数据/资源规则。 |
| `DynamicLightBlock` | 方块动态光照契约。 |
| `PickBlock` | 返回方块代表的堆叠，null 拒绝客户端中键选取。 |

床激活坐标指向睡眠位置，通常是床头。`BedBlock` 处理床尾/床头，接口实现者自行维护几何、元数据和激活一致。默认方向 `metadata & 3`，睡眠/占用/重生仍沿用原生，不自动添加彩床或将单格装饰变成双部件床。

内容照常注册，JSON 世界/物品模型另用 [模型 API](../rendering/json-models.md) 绑定，自定义元数据转换实际状态，不凭类名推断。

## 掉落与实体

`BlockDrops.dropStack(info,stack)` 复制并保留 NBT，经原生服务端掉落生成，null/空堆叠返回零，结果为生成数量或零。游戏规则、拾取延迟和爆炸运动仍原生处理；调用者决定概率/内容，避免再走默认路径重复掉落。

`DeathExperience.consume/isConsumed` 标记和查询死亡经验是否已消耗，供一次性战利品协调，不全面替换经验计算。

`EntityIdentity.uuid(entity)` 优先原 UUID，否则提供当前运行身份；null 输入返回 null。回退值不写回或保存，不能当跨会话持久身份。`EntityTagAccess` 通过 `ric$addTag/ric$removeTag` 维护命令标签和 1024 上限，优先不直接修改集合。`Interaction/InteractionPlayerAction` 的模型生命周期见 [AJ](../rendering/blockbench-models.md)。

## 农业

保存为 `ExampleSoils.java`，所属方块注册后调用一次：

```java
import moddedmite.rustedironcore.api.event.Handlers;
import moddedmite.rustedironcore.api.plant.SoilDefinition;
import net.minecraft.Block;

public final class ExampleSoils {

    public static void register(Block soil, Block tilled) {
        Handlers.Plant.registerSoil(soil, new SoilDefinition() {
            @Override
            public boolean supportsTrees(int metadata) {
                return true;
            }
        });
        Handlers.Plant.registerTilling(soil, (world, x, y, z) -> tilled);
    }
}
```

`SoilDefinition` 控制树木/平原植物/耕地支持、保土、日间蘑菇、植物支持及水分/施肥。`PlantSupportResult.DEFAULT` 保留原生决定，ALLOW/DENY 改变对应能力判断，不跳过无关放置条件。水分 0–7，自定义元数据完整覆写读写并保留其他位。

耕作是返回方块/null 的纯查询，权限/饥饿/耐久/肥力仍原生处理。`registerBonemeal` 的服务端回调返回 false 不再回退到近似原生催生。生长 modifier 按注册顺序组合，纯查询不推进随机数或修改世界。`registerTreeGenerator` 支持使用原生放置辅助方法的生成器。土壤/耕作/催生重复归属报错。

## 世界生成与维度

保存为 `ExampleOre.java`，方块创建后生成，再连接实际矿物/群系装饰注册；构造本身不生成矿：

```java
import moddedmite.rustedironcore.api.world.MinableWorldGen;
import net.minecraft.Block;

public final class ExampleOre {

    public static MinableWorldGen generator(Block ore, Block replace) {
        return new MinableWorldGen(ore.blockID, 8, replace.blockID)
                .setMinVeinHeight(8)
                .setMaxVeinHeight(48)
                .setRandomVeinHeight(MinableWorldGen.STANDARD_RANDOM_HEIGHT);
    }
}
```

最低、最高和随机高度 supplier 使用前都要设置，构造器不填充。`OreGeneration/BiomeDecoration/BiomeGenerate/LootTable/MapGen` 属不同阶段。

`Dimension` 是名称/数字身份，不是 provider 或安全分配器，已有世界保留 ID。`DimensionContext` 与 `Handlers.Dimension` 提供生成/provider，上述支持还受配置控制。`BiomeAPI` 查询群系名，`IdUtilExtra` 分配特定原生 ID，不协商网络身份。

## 其他辅助

`BowItem/FishingRodItem/DoorItem/IngotItem/NuggetItem` 提供原生物品辅助。箭材料实现 `IArrowMaterial` 并通过 `Handlers.ArrowRegister` 注册；实体/弓贴图域与物品贴图分别处理。`VesselUtil` 注册/查询材料容器，缺少桶/碗组合时为 `Optional.empty`。`VanillaItems` 解析支持的现代名，不加入不存在的物品。

`PlayerAPI/ServerPlayerAPI/ClientPlayerAPI` 是玩家扩展，遵守端侧签名，优先使用窄契约，不依赖 Mixin 实现。

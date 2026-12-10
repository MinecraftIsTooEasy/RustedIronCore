# 能力查询与 RustedEnergy

[English](../../en/gameplay/lookup-and-energy.md) | [中文文档目录](../README.md)

## 能力查询

`BlockApiLookup<A,C>` / `ItemApiLookup<A,C>` 独立于 Handlers。公共初始化时用 `get(id,apiClass,contextClass)` 获取共享查询器；同 ID 对应不同类型会报错，自定义能力使用自己的命名空间。

| 查询器 | 注册与调用 |
| --- | --- |
| 方块 | `registerForBlocks`、`registerForBlockEntity/Entities`、`registerSelf`、`registerFallback`，用 `find(world,x,y,z,context)` 查询。 |
| 物品 | `registerForItems`、`registerSelf`、`registerFallback`，用 `find(stack,context)` 查询。 |

先查询方块提供者，再查**准确运行时类**的方块实体提供者，最后 fallback。类注册不自动覆盖子类。物品先专用、后 fallback，返回 null 表示不提供。`registerSelf` 要求实际实现 API。无上下文使用 `Void.class` 与 null，方向常用 `EnumFace`。

世界为 null、Y 非法或位置未加载时，坐标查询返回 null；物品空栈返回 null。预取参数重载需调用方提供正确的世界/方块/元数据/方块实体。注册不负责同步或加载区块；查询不应改变无关世界状态。世界和堆叠操作在游戏线程执行，返回视图不超出存储寿命。

## RustedEnergy（RE）—— WIP

RE 仍在开发，接口和行为可能变化。存储使用非负 32 位整数，容量上限 `Integer.MAX_VALUE`，`receiveEnergy/extractEnergy` 返回实际转移量，`simulate=true` 不改状态；内置实现对非正请求返回零。

标准查询器是 `RustedEnergy.SIDED` 与 `.ITEM`。默认 fallback 识别 `RustedEnergyProvider`、直接实现存储的方块实体与 `RustedEnergyItem`；其他类型在公共初始化注册。保存为 `ExampleEnergy.java`，物品注册后调用一次 `registerBattery`，`transfer` 演示两个存储间转移：

```java
import moddedmite.rustedironcore.api.energy.ItemStackRustedEnergyStorage;
import moddedmite.rustedironcore.api.energy.RustedEnergy;
import moddedmite.rustedironcore.api.energy.SimpleRustedEnergyStorage;
import net.minecraft.Item;

public final class ExampleEnergy {

    public static void registerBattery(Item battery) {
        RustedEnergy.ITEM.registerForItems(
                (stack, context) -> new ItemStackRustedEnergyStorage(stack, 10000, 100), battery);
    }

    public static int transfer() {
        SimpleRustedEnergyStorage source = new SimpleRustedEnergyStorage(10000, 100, 100, 500);
        SimpleRustedEnergyStorage target = new SimpleRustedEnergyStorage(10000, 100);
        return RustedEnergy.move(source, target, 100);
    }
}
```

`SimpleRustedEnergyStorage` 校正容量、速率与初值，提供变化回调和仅输入/仅输出/只读视图。`writeToNBT/readFromNBT` 默认用 `ric_re` 保存能量，机器仍要在自身 NBT 生命周期调用并标记脏数据。internal 方法绕过外部速率，供自身发电/消耗。

`ItemStackRustedEnergyStorage` 读写实际堆叠 NBT，换栈后重新创建包装，不保留旧栈包装；不会自动建立机器 tick 或物品同步。修改和邻接转移只在逻辑服务端执行。`move/pushToSide/pushToNeighbors` 是显式调用，不是自动电网；模拟/提交依赖正确提供者，不提供任意事务回滚。

## 容器同步与显示

服务端容器持有 `RustedEnergySyncTracker`，按一致槽 ID 添加存储/值，并在变化检测时调用 `detectAndSendChanges(container,crafters)`。客户端容器实现 `RustedEnergyContainerSync` 接收 32 位能量与容量。两端槽 ID 相同；同步独立于持久 NBT，也不代替窗口注册，新监听器会收到初始值。

`RustedEnergyItem` 提供 Tooltip/GUI 能量条规则，另有格式化与 `getComparatorOutput`。机器配方、发电、线路及其他模组能量单位换算由所属模组负责。

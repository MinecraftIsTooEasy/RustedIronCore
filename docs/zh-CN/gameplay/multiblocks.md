# 多方块模板与追踪

[English](../../en/gameplay/multiblocks.md) | [中文文档目录](../README.md)

`api.multiblock` 提供匹配和事件驱动空间追踪，不提供机器控制器、配方、背包或电网。公共初始化注册定义，世界结构的验证/注册/更新/注销在逻辑服务端游戏线程执行。

## 定义模板

保存为 `MachinePattern.java`，方块注册完成后调用一次 `register(casing,controller)` 并保留返回模板：

```java
import moddedmite.rustedironcore.api.multiblock.BlockMatcher;
import moddedmite.rustedironcore.api.multiblock.MultiblockPattern;
import moddedmite.rustedironcore.api.multiblock.Multiblocks;
import net.minecraft.Block;
import net.minecraft.ResourceLocation;

public final class MachinePattern {

    public static MultiblockPattern register(Block casing, Block controller) {
        return Multiblocks.registerPattern(new ResourceLocation("example", "machine"),
                MultiblockPattern.builder()
                        .layer("SSS", "SCS", "SSS")
                        .where('S', BlockMatcher.block(casing))
                        .where('C', BlockMatcher.block(controller))
                        .anchor('C')
                        .build());
    }
}
```

`layer` 从下往上（+Y），行从北往南（+Z），字符从西往东（+X），再旋转/镜像。各层尺寸一致。显式锚点在固定层中只能出现一次，映射到匹配时传入的世界原点；没有锚点则用模板局部原点。

未映射空格是跳过的通配符，**不进入追踪**。要求为空且变化需要触发复检时，映射 `BlockMatcher.air()`；映射的 `BlockMatcher.any()` 也追踪格子。未定义非空格、重复次数非法、锚点歧义和尺寸不一致在构建时失败。

`repeatableLayer(min,max,rows...)` 提供可重复竖直层，锚点不能放在重复组；`preferMaxRepeats` 控制搜索偏好。匹配器支持方块 ID/实例、元数据、方块实体、组合谓词与 `onMatch` 收集。`MatchContext` 保存值/计数/坐标，`whereContext` 校验整体约束。搜索会回溯，回调只收集上下文，不能改世界或消耗物品。

## 匹配与追踪

`matchHorizontal` 尝试水平旋转，`matchHorizontalMirrored` 含镜像，`StructureTransform` 或 facing 重载指定变换。`BlockView` 提供受控查询，匹配要求格子可用，不强制加载区块。

保存为 `MachineTracking.java`，控制器已有世界后调用 `track`；保留非 null 句柄，null 表示验证失败：

```java
import moddedmite.rustedironcore.api.multiblock.MultiblockHandle;
import moddedmite.rustedironcore.api.multiblock.MultiblockListener;
import moddedmite.rustedironcore.api.multiblock.MultiblockMatch;
import moddedmite.rustedironcore.api.multiblock.MultiblockPattern;
import moddedmite.rustedironcore.api.multiblock.MultiblockTracker;
import net.minecraft.TileEntity;
import net.minecraft.World;

public final class MachineTracking {

    public static MultiblockHandle<TileEntity> track(
            World world, TileEntity owner, MultiblockPattern pattern, MultiblockListener listener) {
        MultiblockMatch match = pattern.matchHorizontal(world, owner.xCoord, owner.yCoord, owner.zCoord);
        if (!match.isSuccess()) return null;
        return MultiblockTracker.register(world, owner, match, listener);
    }
}
```

失败时读 `failure()`，成功后才读位置、边界、变换和 `context`。tracker 拒绝失败匹配；成功结果也不自动让机器成型或运行。

## 生命周期

| 入口 | 契约 |
| --- | --- |
| `onBlockChanged` | 被追踪格 ID/元数据变化时立即回调。 |
| `onDirty` | 服务端 tick 末尾收到去重坐标，适合较贵的复检。 |
| `onChunkUnloaded/onChunkLoaded` | 相交区块生命周期，由机器决定有效性和活动状态。 |
| `onUnregistered` | 句柄移除通知。 |
| `updatePositions` | 校验成功后替换占用格，保留 owner/ID。 |
| `unregister` | 幂等注销，永久移除时调用。 |

控制器区块卸载时释放持有其实例的注册，加载后重新验证/注册；追踪不会自动持久化或恢复 owner。避免保留旧 TileEntity。原生方块/元数据与区块/服务器钩子驱动通知，单纯 NBT 变化由机器自行复检。

`findAt/findInChunk/getAll/count` 查询当前注册。句柄失效后 world 可能为 null，检查 `isRegistered`。`clear(world)` 清理整个世界索引，不用于删单台机器。

## 保存与调试

`Multiblocks.writePos/readPos`、`writeTransform/readTransform`、`writeMatchSummary` 提供辅助序列化，摘要不重建背包、owner、listener 或句柄。控制器保存需要的数据并在加载时复检。模板 ID 需唯一，重复注册报错。

`/ricmultiblock` 是服务端调试入口，具体操作见命令用法，不能代替机器自身的校验和生命周期处理。

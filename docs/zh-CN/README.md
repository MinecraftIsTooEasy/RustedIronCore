# RIC API 中文文档

[English](../en/README.md) | [项目中文简介](../../README.zh-CN.md)

英文文档位于 `docs/en/`，中文位于 `docs/zh-CN/`，两边使用相同的主题目录和文件名，每篇提供语言切换。示例面向当前 1.6.2 API，方法细节见源码/Javadoc。RE 能量仍为 WIP，具体限制在对应指南说明。

RIC 加载 ID 为 `rusted_iron_core`，内置资源位于 `assets/ric/`，Java 常量为 `RustedIronCore.RESOURCE_NAMESPACE`。RIC 注册自己的资源域，接入方只注册自己的内容。资源包可以同路径覆盖内置图片，例如 `assets/ric/textures/misc/enchanted_glint_item.png`。

## 基础接口

| 主题 | 中文 | English |
| --- | --- | --- |
| 事件、生命周期与 API 导航 | [阅读](core/events-and-api-map.md) | [Read](../en/core/events-and-api-map.md) |
| 网络与原生注册 | [阅读](core/networking-and-registries.md) | [Read](../en/core/networking-and-registries.md) |
| 通用数学类型 | [阅读](core/math.md) | [Read](../en/core/math.md) |
| 资源、声音、文本与命令 | [阅读](core/resources-sound-and-text.md) | [Read](../en/core/resources-sound-and-text.md) |

## 渲染

| 主题 | 中文 | English |
| --- | --- | --- |
| JSON 模型接入 | [阅读](rendering/json-models.md) | [Read](../en/rendering/json-models.md) |
| Blockbench / Animated Java 模型 | [阅读](rendering/blockbench-models.md) | [Read](../en/rendering/blockbench-models.md) |
| Java 装备与身体挂件 | [阅读](rendering/equipment-models.md) | [Read](../en/rendering/equipment-models.md) |
| HUD API | [阅读](rendering/hud-api.md) | [Read](../en/rendering/hud-api.md) |

## 玩法与系统

| 主题 | 中文 | English |
| --- | --- | --- |
| 原生成就与 JSON 进度 | [阅读](gameplay/advancements.md) | [Read](../en/gameplay/advancements.md) |
| 自定义流体与桶 | [阅读](gameplay/fluids.md) | [英文](../en/gameplay/fluids.md) |
| 窗口类型与药水注册 | [阅读](gameplay/windows-and-potions.md) | [Read](../en/gameplay/windows-and-potions.md) |
| 能力查询与 RE 能量（WIP） | [阅读](gameplay/lookup-and-energy.md) | [Read](../en/gameplay/lookup-and-energy.md) |
| 多方块模板与追踪 | [阅读](gameplay/multiblocks.md) | [Read](../en/gameplay/multiblocks.md) |
| 玩法、方块、实体与世界 | [阅读](gameplay/gameplay-and-world.md) | [Read](../en/gameplay/gameplay-and-world.md) |


选择入口时先看事件与 API 导航。`Handlers` 是公共 API 的一部分，独立注册器、能力查询、资源、数学、网络等有自己的生命周期。

权威状态在服务端，GUI/渲染在客户端，模型/贴图不跨重载缓存。除明确说明外，Java 示例保存为同名文件，代码参数由所属模组提供。各主题的中英文示例使用相同 API。

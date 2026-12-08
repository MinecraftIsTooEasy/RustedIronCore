# JSON 模型 API 接入

用于 MITE 方块、物品的标准 Minecraft JSON 模型。Blockbench `.bbmodel` 和 Animated Java 另见 [模型运行时文档](blockbench-models.md)。

## 注册和路径

仅在客户端初始化时通过 `Handlers.JsonModel.register(listener)` 注册 `IJsonModelListener`，在其 `onJsonModelRegister(JsonModelRegistry registry)` 回调中声明绑定。注册时不读取贴图、不绘制；资源加载与贴图拼接由 RIC 执行。不要从服务端入口直接引用客户端模型管理器。

| 注册内容 | ID 示例 | 对应资源 |
| --- | --- | --- |
| 方块/物品模型 | `example:block/device` | `assets/example/models/block/device.json` |
| 物品模型 | `example:item/device` | `assets/example/models/item/device.json` |
| 方块状态 | `example:device` | `assets/example/blockstates/device.json` |
| 现代物品定义 | `example:device` | `assets/example/items/device.json` |

标准 JSON 引用不带 `.json`；完整写出 `block/`、`item/` 可以避免路径歧义。BB/AJ 资源管理器使用另一种契约：ID 包含 `models/` 和文件扩展名。

假设 `deviceBlock`、`deviceItem` 已由模组注册，监听器回调可以这样绑定：

```java
registry.registerBlockState(deviceBlock, "example:device");
registry.registerItemModel(deviceItem, "example:item/device");
```

世界方块与物品显示分别注册；方块的非零原生 render type 不妨碍显式 JSON 绑定。只有一个固定世界模型时，也可以使用 `registerBlockModel(deviceBlock, "example:block/device")`。带 metadata 的重载可分别绑定原生子类型。

## 状态与资源规则

`registerBlockStateProperties` 用于把 metadata、邻居或其他世界状态转换为 `variants` / `multipart` 中的字符串属性。回调在渲染时读取世界，需保持只读；已有同名默认属性应写入实际值，不能假设 MITE metadata 与高版本一致。

保留原资源的父模型、UV、`display`、`ambientocclusion`、`gui_light`、`light_emission` 和 `render_type`。未定义的显示变换先从父模型继承，仍未定义时保持原姿态；普通方块的默认 GUI 视角来自 `block/block`，不是所有模型通用的强制旋转。

材质支持 `solid`、`cutout_mipped`、`cutout`、`translucent`、`tripwire`；`cutout_mipped_all` 与 `cutout_mipped` 使用相同地形层，同时为物品开启 mipmap。普通半透明分层不要求开启可选的 Fabulous 合成。

`registerItemDefinitions(owner, bindings)` 显式绑定旧物品/子类型到 `items/*.json`。支持 `model`、`condition`、`select`、`range_dispatch`；自定义状态通过 `registerItemModelPredicate` 提供。MITE 不具备的物品状态依定义回退，不能仅凭资源 ID 自动推断模组物品身份。

`registerAuxiliaryModels(owner, ids)` 为尚未直接绑定的辅助模型声明资源依赖，避免遗漏贴图；同一 owner 的再次注册替换原列表，不接管无关方块或物品的渲染。

## 自定义宿主

资源声明 `parent: builtin/entity` 且没有方块元素时，使用 `registerBuiltInRenderer` 接入自定义绘制。回调已应用场景定位和 JSON `display`，不要再次套用旧手持缩放或现代 `display`。

只有绕过 RIC 正常物品路径的自定义宿主，才按 `JsonHeldItemTransforms` 的契约转换旧手持矩阵。`JsonModelTransforms.apply/applyInverse` 操作解析后的模型变换，调用方负责矩阵 push/pop；零缩放的变换不能求逆。

缓存由资源重载更新，宿主不要长期保留重载前的模型/纹理对象。新增客户端回调应限制在本模组注册的内容，未绑定的原生及其他模组模型继续沿用其现有渲染路径。

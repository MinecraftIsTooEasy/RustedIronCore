# JSON 模型 API 接入

[English](../../en/rendering/json-models.md) | [中文文档目录](../README.md)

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

将以下示例保存为 `DeviceModels.java`。客户端初始化时通过 `Handlers.JsonModel.register(new DeviceModels(deviceBlock, deviceItem))` 添加监听器，传入模组已注册的方块和物品：

```java
import moddedmite.rustedironcore.api.event.listener.IJsonModelListener;
import moddedmite.rustedironcore.api.model.JsonModelRegistry;
import net.minecraft.Block;
import net.minecraft.Item;

public final class DeviceModels implements IJsonModelListener {

    private final Block deviceBlock;
    private final Item deviceItem;

    public DeviceModels(Block deviceBlock, Item deviceItem) {
        this.deviceBlock = deviceBlock;
        this.deviceItem = deviceItem;
    }

    @Override
    public void onJsonModelRegister(JsonModelRegistry registry) {
        registry.registerBlockState(this.deviceBlock, "example:device");
        registry.registerItemModel(this.deviceItem, "example:item/device");
    }
}
```

世界方块与物品显示分别注册；方块的非零原生 render type 不妨碍显式 JSON 绑定。只有一个固定世界模型时，也可以使用 `registerBlockModel(deviceBlock, "example:block/device")`。带 metadata 的重载可分别绑定原生子类型。

## 状态与资源规则

`registerBlockStateProperties` 用于把 metadata、邻居或其他世界状态转换为 `variants` / `multipart` 中的字符串属性。回调在渲染时读取世界，需保持只读；已有同名默认属性应写入实际值，不能假设 MITE metadata 与高版本一致。

保留原资源的父模型、UV、`display`、`ambientocclusion`、`gui_light`、`light_emission` 和 `render_type`。未定义的显示变换先从父模型继承，仍未定义时保持原姿态；普通方块的默认 GUI 视角来自 `block/block`，不是所有模型通用的强制旋转。

材质支持 `solid`、`cutout_mipped`、`cutout`、`translucent`、`tripwire`；`cutout_mipped_all` 与 `cutout_mipped` 使用相同地形层，同时为物品开启 mipmap。普通半透明分层不要求开启可选的 Fabulous 合成。

`registerItemDefinitions(owner, bindings)` 显式绑定旧物品/子类型到 `items/*.json`。支持 `model`、`condition`、`select`、`range_dispatch`；自定义状态通过 `registerItemModelPredicate` 提供。MITE 不具备的物品状态依定义回退，不能仅凭资源 ID 自动推断模组物品身份。

`registerAuxiliaryModels(owner, ids)` 为尚未直接绑定的辅助模型声明资源依赖，避免遗漏贴图；同一 owner 的再次注册替换原列表，不接管无关方块或物品的渲染。

## 自定义宿主

标准 JSON 物品在背包、手持和掉落物路径中按原面顺序合并连续的同图集绘制。方块/物品图集切换，以及普通与自发光元素之间会结束当前批次；不会为减少调用而重排透明面。地形仍由区块编译及其渲染批次负责。

元素面按模型状态缓存烘焙后的顶点、法线和 UV 锁定结果，绘制时只读取缓存并应用当前颜色、亮度及世界位置。缓存随元素定义释放；贴图对象或图集 UV 位置变化时更新对应 UV，资源重载不会继续使用旧图集坐标。

资源声明 `parent: builtin/entity` 且没有方块元素时，使用 `registerBuiltInRenderer` 接入自定义绘制。回调已应用场景定位和 JSON `display`，不要再次套用旧手持缩放或现代 `display`。

只有绕过 RIC 正常物品路径的自定义宿主，才按 `JsonHeldItemTransforms` 的契约转换旧手持矩阵。`JsonModelTransforms.apply/applyInverse` 操作解析后的模型变换，调用方负责矩阵 push/pop；零缩放的变换不能求逆。

缓存由资源重载更新，宿主不要长期保留重载前的模型/纹理对象。新增客户端回调应限制在本模组注册的内容，未绑定的原生及其他模组模型继续沿用其现有渲染路径。

## 实现依据

标准模型以 Mojang 官方 Minecraft 1.21.1 客户端及其官方映射为依据：`BlockModel.bake` / `FaceBakery.bakeQuad` 生成 `BakedQuad`，`ItemRenderer.renderModelLists` / `renderQuadList` 消费已烘焙数据，`MultiBufferSource.BufferSource` 按渲染类型复用缓冲并在批次边界提交。

RIC 对应保留“烘焙与绘制分离”和连续材质批次，底层适配为 MITE 的 `Tessellator`、双图集与原生光照数据；它不是把 1.21.1 的 OpenGL 后端直接搬到 1.6.4，也不以每帧重新解析 JSON 或逐面提交作为替代。

可复核的官方输入：[1.21.1 版本清单](https://piston-meta.mojang.com/v1/packages/4ff15ed09cdf54e6fc68fed9f24ac0b6a5cad437/1.21.1.json)、[客户端映射](https://piston-data.mojang.com/v1/objects/2244b6f072256667bcd9a73df124d6c58de77992/client.txt)。核对使用的客户端 SHA-1 为 `30c73b1c5da787909b2f73340419fdf13b9def88`，映射 SHA-1 为 `2244b6f072256667bcd9a73df124d6c58de77992`。

# JSON model integration

[Simplified Chinese](../../zh-CN/rendering/json-models.md) | [Documentation index](../README.md)

Use these APIs for standard Minecraft block and item JSON models in MITE. For `.bbmodel` and Animated Java, see [Blockbench models](blockbench-models.md).

## Registration and resource paths

Register an `IJsonModelListener` through `Handlers.JsonModel` during **client initialization**. Declare bindings in `onJsonModelRegister(JsonModelRegistry)`, before texture stitching. Registration must not load textures or issue draw calls. Keep client model managers out of server initialization.

| Binding | ID | Resource |
| --- | --- | --- |
| Block model | `example:block/device` | `assets/example/models/block/device.json` |
| Item model | `example:item/device` | `assets/example/models/item/device.json` |
| Blockstate | `example:device` | `assets/example/blockstates/device.json` |
| Modern item definition | `example:device` | `assets/example/items/device.json` |

Standard JSON IDs omit `.json`. Include `block/` or `item/` explicitly. BB/AJ IDs instead include `models/` and the file extension.

Save as `DeviceModels.java`. After registering your block/item, call `Handlers.JsonModel.register(new DeviceModels(deviceBlock, deviceItem))` on the client:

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

World and item bindings are independent. A nonzero legacy block render type does not prevent an explicit JSON binding. `registerBlockModel(block, "example:block/device")` binds a single fixed world model; metadata overloads bind individual native subtypes.

## States and resources

Use `registerBlockStateProperties` to turn actual metadata, neighbors, or world state into string properties consumed by `variants`/`multipart`. Resolvers are read-only queries. Supply authoritative values instead of assuming modern and MITE metadata layouts are identical.

Preserve authored parents, UVs, `display`, `ambientocclusion`, `gui_light`, `light_emission`, and `render_type`. Missing display transforms inherit from parents, then retain the original pose; the block GUI transform comes from `block/block`, not a universal forced rotation.

Materials include `solid`, `cutout_mipped`, `cutout`, `translucent`, and `tripwire`. `cutout_mipped_all` shares the terrain layer of `cutout_mipped` and also enables item mipmaps. Ordinary translucent layering does not require Fabulous composition.

`registerItemDefinitions(owner, bindings)` binds native items/subtypes to modern `items/*.json`. Supported selectors include `model`, `condition`, `select`, and `range_dispatch`; custom state comes from `registerItemModelPredicate`. Unavailable MITE properties use the definition's fallback. Resource names do not identify a mod's item automatically.

`registerAuxiliaryModels(owner, ids)` declares unbound model dependencies so their textures are stitched. Registering the same owner again replaces its list without claiming unrelated renderers.

## Custom hosts and caching

RIC batches adjacent faces using the same atlas in their original order. Atlas changes and normal/emissive transitions end the batch. Transparent faces are not reordered to reduce draw calls. Terrain uses native chunk compilation and its rendering batches.

Baked positions, normals, and UV-lock results are cached by model state; drawing applies current light, tint, and position. Atlas or texture changes refresh dependent UVs. Resource reloads invalidate old models/textures; hosts must reacquire them.

For an element-free model with `parent: builtin/entity`, use `registerBuiltInRenderer`. The callback already includes scene positioning and JSON `display`; do not apply those transforms again.

Only custom renderers bypassing the normal RIC path need `JsonHeldItemTransforms`. `JsonModelTransforms.apply/applyInverse` use parsed model transforms and require caller-owned matrix push/pop; zero scale cannot be inverted. Bind only content owned by your mod.

## Implementation references

The behavior follows official-mapped Minecraft 1.21.1: `BlockModel.bake` / `FaceBakery.bakeQuad`, `ItemRenderer.renderModelLists` / `renderQuadList`, and `MultiBufferSource.BufferSource`. RIC separates baking from drawing and adapts submission to MITE's Tessellator, dual atlases, and native lighting.

Official inputs: [1.21.1 manifest](https://piston-meta.mojang.com/v1/packages/4ff15ed09cdf54e6fc68fed9f24ac0b6a5cad437/1.21.1.json), [client mappings](https://piston-data.mojang.com/v1/objects/2244b6f072256667bcd9a73df124d6c58de77992/client.txt). Client SHA-1: `30c73b1c5da787909b2f73340419fdf13b9def88`; mappings SHA-1: `2244b6f072256667bcd9a73df124d6c58de77992`.

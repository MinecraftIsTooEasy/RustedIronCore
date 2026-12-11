# 自定义流体

[English](../../en/gameplay/fluids.md) | [API 索引](../README.md)

在客户端与服务端共用的游戏注册入口调用 `Fluids.register`。每种流体需要独立的 `MaterialLiquid`、带命名空间的 ID、两张方块图集贴图和大于零的更新间隔。RIC 按 MITE 的要求为源方块与流动方块分配相邻数字 ID。升级时保持注册顺序稳定。

```java
ResourceLocation id = new ResourceLocation("example", "oil");
RegisteredFluid oil = Fluids.register(id, new MaterialLiquid("oil", MapColor.obsidianColor),
        new ResourceLocation("example", "oil_still"), new ResourceLocation("example", "oil_flow"), 20);

ResourceLocation bucketId = new ResourceLocation("example", "oil_bucket");
ItemBucket oilBucket = Fluids.registerBucket(oil, Item.bucketAncientMetalEmpty,
        bucketId, bucketId, CreativeTabs.tabMisc);
```

为每种允许采集该流体的空桶材质注册满桶。世界交互使用 MITE 的桶变体查询，也可以用 `VesselUtil.getBucket` 查询对应的满桶。手持空桶采集时由服务端移除源方块，生存模式下将一个空桶换成满桶。对准流动层或使用没有注册满桶的空桶时，方块和物品栏保持原状。

用 `RegisteredFluid.still()` 和 `flowing()` 取得原生方块，可用于放置和接入世界生成。世界生成、发射器和机器之间的储运需要各自接入。流体贴图相对于 `textures/blocks`，桶贴图相对于 `textures/items`。翻译键包含注册 ID 的命名空间，例如 `tile.example:oil.name` 与 `item.example:oil_bucket.name`。

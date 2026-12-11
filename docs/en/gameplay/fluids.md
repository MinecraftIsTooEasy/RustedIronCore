# Custom liquids

[Simplified Chinese](../../zh-CN/gameplay/fluids.md) | [API index](../README.md)

Call `Fluids.register` from the game registry entrypoint shared by the client and server. Each liquid needs its own `MaterialLiquid`, a namespaced ID, two block atlas textures, and a positive tick interval. RIC allocates the adjacent numeric IDs MITE needs for the source and flowing blocks. Keep registration order stable between releases.

```java
ResourceLocation id = new ResourceLocation("example", "oil");
RegisteredFluid oil = Fluids.register(id, new MaterialLiquid("oil", MapColor.obsidianColor),
        new ResourceLocation("example", "oil_still"), new ResourceLocation("example", "oil_flow"), 20);

ResourceLocation bucketId = new ResourceLocation("example", "oil_bucket");
ItemBucket oilBucket = Fluids.registerBucket(oil, Item.bucketAncientMetalEmpty,
        bucketId, bucketId, CreativeTabs.tabMisc);
```

Register a filled item for each empty bucket material that should collect the liquid. RIC uses the native bucket peer lookup for world interactions and `VesselUtil.getBucket` for querying bucket forms. Hand collection removes a source block on the server. In survival the filled bucket replaces one empty bucket. Flowing levels and empty buckets without a registered filled form leave the world and inventory unchanged.

Use `RegisteredFluid.still()` or `flowing()` for placement and world generation. These methods return native blocks. World generation, dispenser behavior, and storage or transfer between machines are separate integrations. Texture IDs are relative to `textures/blocks` for the liquid and `textures/items` for buckets. Use the namespaced block and bucket IDs in translation keys, for example `tile.example:oil.name` and `item.example:oil_bucket.name`.

# Gameplay, blocks, entities, and worlds

[Simplified Chinese](../../zh-CN/gameplay/gameplay-and-world.md) | [Documentation index](../README.md)

The contracts below complement [Handlers](../core/events-and-api-map.md); they are not additional global event registrations. Construct/register content once during the appropriate common stage. World mutations and authoritative gameplay belong on the logical server; pick-block/rendering are client contracts.

## Beds and native block/item classes

| API | Use |
| --- | --- |
| `BedBlock(int id, Supplier<Item> bedItem)` | Native two-part `BlockBed` subclass with bed activation, drops, and middle-click item selection. |
| `BedItem(int id, Supplier<BlockBed> bedBlock)` | Native bed placement for the matching block. Suppliers resolve circular block/item references after both objects exist. |
| `Bed` | Implement on blocks that cannot extend `BedBlock`; `isBed`, direction, occupied state, spawn position, and activation are override points. |
| `DoorBlock`, `PaneBlock`, `SlabBlock`, `StairsBlock`, `WallBlock`, `WorkbenchBlock` | Reusable native base classes; inspect constructors and resource/metadata contracts before subclassing. |
| `DynamicLightBlock` | Block-owned dynamic light contract. |
| `PickBlock` | Return the stack represented by a placed block; null declines client middle-click selection. |

For custom beds, activation coordinates must identify the sleeping position, normally the head. `BedBlock` resolves its foot/head pair; interface-only implementations must supply coherent geometry/metadata and activation. Direction is `metadata & 3` by default. Native sleep eligibility, occupancy, and respawn rules remain. RIC does not invent colored-bed content or turn a one-block decoration into a two-part bed.

Register the native block/item normally. JSON world/item rendering is separately bound through the [model API](../rendering/json-models.md). Custom metadata must be translated from actual state; do not infer render state solely from a class name.

## Drops and entity identity

`BlockDrops.dropStack(BlockBreakInfo, ItemStack)` spawns a copy preserving NBT through the native server drop path. Null/empty stacks return zero; the result is the spawned item count or zero. Native game rules, pickup delay, and explosion motion still apply. The caller owns drop contents and probability; avoid also invoking a default drop path for the same contents.

`DeathExperience.consume(entity)` marks a living entity's death experience consumed; `isConsumed` queries it. This is an explicit one-time-loot coordination mechanism, not a general replacement for native experience calculation.

`EntityIdentity.uuid(entity)` returns an existing UUID or a deterministic live compatibility identity for MITE entities without one; null input returns null. The fallback is not assigned to the entity or saved, so do not use it as a durable cross-session identity. `EntityTagAccess` exposes persistent command tags; prefer `ric$addTag/ric$removeTag` over direct set mutation to respect the 1024-tag limit.

`Interaction` / `InteractionPlayerAction` support actual interaction entities and records; [Animated Java](../rendering/blockbench-models.md) documents their model lifecycle.

## Agriculture

Save as `ExampleSoils.java`; register once after your owned soil/tilled blocks exist:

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

`SoilDefinition` controls tree/plains/farmland support, soil preservation, daylight mushrooms, plant support, and moisture/fertilization metadata. `PlantSupportResult.DEFAULT` preserves the native plant decision; ALLOW/DENY override that capability result while unrelated placement rules remain. Moisture is 0-7. Override all relevant metadata readers/writers for a custom layout and preserve unrelated bits.

Tilling is a pure target query returning a block or null. Native permissions, hunger, durability, and fertility checks still run. `registerBonemeal` supplies a server growth callback; a registered callback returning false does not fall through to approximate native growth. `registerBaseGrowthModifier` composes modifiers in registration order; do not advance randomness/world state in a pure query. `registerTreeGenerator` covers custom generators using native placement helpers. Duplicate soil/tilling/bonemeal ownership fails.

## World generation and dimensions

Save as `ExampleOre.java`. Create the generator after blocks exist, then connect it to your chosen ore/biome decoration registration; construction alone does not generate ore:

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

Configure minimum, maximum, and random-height suppliers before use; the base constructor does not populate them. `Handlers.OreGeneration`, `BiomeDecoration`, `BiomeGenerate`, `LootTable`, and `MapGen` cover distinct generation stages.

`Dimension` is a name/number identity, not a world provider or a safe allocator. Preserve IDs used by existing worlds. `DimensionContext` and `Handlers.Dimension` provide the generation/provider context; custom-dimension support is subject to RIC's configuration. `BiomeAPI` exposes biome names. `IdUtilExtra` allocates particular native ID categories, not network-negotiated identities.

## Other content helpers

`BowItem`, `FishingRodItem`, `DoorItem`, `IngotItem`, and `NuggetItem` are native item helpers. Custom arrow materials must implement `IArrowMaterial` and register via `Handlers.ArrowRegister`; texture resource domains and item textures are separate. `VesselUtil` registers/queries material/container combinations, returning `Optional` for absent bucket/bowl combinations. `VanillaItems` resolves modern item names to native stacks for supported mappings; it does not add unavailable modern items.

`PlayerAPI`, `ServerPlayerAPI`, and `ClientPlayerAPI` are native player extension contracts; follow side-specific signatures. Use the narrow contract you need rather than depending on Mixin implementation details.

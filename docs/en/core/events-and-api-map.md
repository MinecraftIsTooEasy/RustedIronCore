# Events, lifecycle, and API map

[Simplified Chinese](../../zh-CN/core/events-and-api-map.md) | [Documentation index](../README.md)

## Registration lifecycle

Register listeners once during your mod's initialization, before the stage they observe. Use common setup for server/common contracts and a client-only entry for rendering, screens, keys, and tooltips. `Handlers.Initialization` observes the running client/server; it is not a substitute for early registration. Read each callback's parameters and side contract.

`AbstractHandler.register` suppresses the same listener object, not newly allocated equivalent listeners. Retain a listener if you need `unregister`. Lists are not a concurrent event bus: do not mutate subscriptions while callbacks iterate or from worker threads. `EventHandler` supports pre/normal/post consumers in that order. `StagedHandler` is stage-driven, not a repeated tick event; do not rely on arbitrary late subscriptions being replayed. Use `Potions.register` for new potion registrations.

## Example: native achievement event

Save as `CraftedAchievement.java`. Call `register(targetItem, achievement)` once after both objects have been registered. The listener connects native crafting to your existing achievement:

```java
import moddedmite.rustedironcore.api.event.Handlers;
import moddedmite.rustedironcore.api.event.listener.IAchievementListener;
import net.minecraft.Achievement;
import net.minecraft.EntityPlayer;
import net.minecraft.Item;
import net.minecraft.ItemStack;

public final class CraftedAchievement {

    public static void register(Item target, Achievement achievement) {
        Handlers.Achievement.register(new IAchievementListener() {
            @Override
            public void onItemCrafted(EntityPlayer player, ItemStack stack) {
                if (stack.getItem() == target) player.triggerAchievement(achievement);
            }
        });
    }
}
```

`Handlers.Achievement` supplies events; it does not define a JSON advancement. See [advancements](../gameplay/advancements.md) for that system. Server authority and your gameplay conditions still apply.

## Handler index

All fields below are members of `moddedmite.rustedironcore.api.event.Handlers`. Links open the actual handler contract and its listener/event types.

| Handler | Purpose |
| --- | --- |
| [`Plant`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/PlantHandler.java) | Soil, tilling, bonemeal, crop growth |
| [`BeaconUpdate`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/BeaconUpdateHandler.java) | Beacon bases and activators |
| [`BiomeDecoration`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/BiomeDecorationHandler.java) | Biome decoration |
| [`BiomeGenerate`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/BiomeGenerateHandler.java) | Biome generation and structure biome choices |
| [`Enchanting`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/EnchantingHandler.java) | Enchanting limits and level rules |
| [`EntityMobMixin`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/EntityMobMixinHandler.java) | Mob NBT callbacks |
| [`FurnaceUpdate`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/FurnaceUpdateHandler.java) | Furnace processing and timing |
| [`GravelDrop`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/GravelDropHandler.java) | Gravel loot |
| [`PlayerEvent`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/PlayerEventHandler.java) | Server login/logout |
| [`ArrowRegister`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/ArrowRegisterHandler.java) | Arrow materials and textures |
| [`PropertiesRegistry`](../../../src/main/java/moddedmite/rustedironcore/api/event/StagedHandler.java) | Legacy initialization stage; register early |
| [`Smelting`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/SmeltingHandler.java) | Smelting recipes |
| [`Sacrifice`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/SacrificeHandler.java) | Item-to-experience sacrifice rules |
| [`SpawnCondition`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/SpawnConditionHandler.java) | Spawn eligibility; biome spawn lists remain separate |
| [`Crafting`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/CraftingHandler.java) | Crafting, repair, and recipe changes |
| [`Trading`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/TradingHandler.java) | Villager professions, textures, trades |
| [`Combat`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/CombatHandler.java) | Combat callbacks |
| [`Tick`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/TickHandler.java) | Client/server/entity/render ticks |
| [`LootTable`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/LootTableHandler.java) | Structure/feature loot |
| [`PlayerAttribute`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/PlayerAttributeHandler.java) | Player attribute limits |
| [`EntityAttribute`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/EntityAttributeHandler.java) | Creature attributes |
| [`EntityTracker`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/EntityTrackerHandler.java) | Native nonliving entity spawn tracking |
| [`TimedTask`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/TimedTaskHandler.java) | Delayed tasks gated by a condition |
| [`PotionRegistry`](../../../src/main/java/moddedmite/rustedironcore/api/event/StagedHandler.java) | Deprecated stage; prefer Potions.register |
| [`Achievement`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/AchievementHandler.java) | Craft/pickup/smelt/dimension achievement events |
| [`Barbecue`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/BarbecueHandler.java) | Native fire-cooking conversions |
| [`Initialization`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/InitializationHandler.java) | Client/server started callbacks |
| [`WorldLoad`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/WorldLoadHandler.java) | Client world loading |
| [`ChunkLoad`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/ChunkLoadHandler.java) | Chunk loading/unloading |
| [`Connection`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/ConnectionHandler.java) | Connection lifecycle |
| [`Keybinding`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/KeybindingHandler.java) | Client key registration |
| [`JsonModel`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/JsonModelHandler.java) | Client JSON model registration |
| [`ArmorModel`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/ArmorModelHandler.java) | Legacy armor model hook |
| [`WorldInfo`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/WorldInfoHandler.java) | level.dat data |
| [`Structure`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/StructureHandler.java) | Deprecated; prefer MapGen |
| [`TileEntityData`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/TileEntityDataHandler.java) | Native TileEntity description packet dispatch |
| [`OreGeneration`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/OreGenerationHandler.java) | Ore generation |
| [`StructureNBT`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/StructureNBTHandler.java) | Structure NBT |
| [`Tooltip`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/TooltipHandler.java) | Client item tooltips |
| [`FoodEffectTooltip`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/FoodEffectTooltipHandler.java) | Client food-effect tooltips |
| [`Dimension`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/DimensionHandler.java) | Dimension contexts |
| [`Command`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/CommandHandler.java) | ICommand and suggestion-tree registration |
| [`MapGen`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/MapGenHandler.java) | Map generation and structures |
| [`EntityEvent`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/EntityEventHandler.java) | Entity spawn/death/update/damage/fall/jump |
| [`Screen`](../../../src/main/java/moddedmite/rustedironcore/api/event/handler/ScreenHandler.java) | GUI lifecycle and drawing |

`TimedTask.registerTimedTask(ticks, condition, task)` requires positive ticks. After the countdown, the condition is rechecked until true, then the task runs once. Do not use it as a background executor or assume it persists across server restarts.

## APIs outside Handlers

Many APIs have their own registry, factory, value type, or interface and do not appear as a `Handlers` field:

| Package / entry point | Guide |
| --- | --- |
| `api.advancement` | [Advancements, criteria, rewards, data generation](../gameplay/advancements.md) |
| `api.block / api.item / api.entity / api.plant / api.world` | [Native gameplay contracts and reusable base classes](../gameplay/gameplay-and-world.md) |
| `api.gui / api.potion` | [Named windows and potion IDs](../gameplay/windows-and-potions.md) |
| `api.chat / api.resource / api.sound` | [Text, resource priority, sounds, command registration](resources-sound-and-text.md) |
| `api.hud / client.api.hud` | [Synchronized HUD and client widgets](../rendering/hud-api.md) |
| `api.lookup / api.energy` | [Capability lookup; RE energy is WIP](../gameplay/lookup-and-energy.md) |
| `api.multiblock` | [Patterns, matches, spatial tracking](../gameplay/multiblocks.md) |
| `api.math` | [Format-independent immutable math](math.md) |
| `api.model` | [Block/item JSON and display transforms](../rendering/json-models.md) |
| `api.model.blockbench / api.model.animatedjava` | [BB/AJ animation and rendering](../rendering/blockbench-models.md) |
| `api.model.equipment` | [Armor, weapons, body attachments](../rendering/equipment-models.md) |
| `network / registry / api.RicRegistry` | [Packets, names, native registration](networking-and-registries.md) |

Additional public entry points include `api.keybinding.KeybindingV1`, `api.render.RenderAPI`, `api.player.PlayerAPI` / `ServerPlayerAPI` / `ClientPlayerAPI`, `api.util` helpers, and `api.accessor.Accessor`. Follow their source contracts rather than treating everything in `api` as a registration event. `RicPlugin` is marked internal; `internal`, Mixin implementation classes, and registry implementation classes are not normal integration targets.

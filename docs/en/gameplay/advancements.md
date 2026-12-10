# Achievements and JSON advancements

[Simplified Chinese](../../zh-CN/gameplay/advancements.md) | [Documentation index](../README.md)

RIC provides native achievement hooks/registration and a JSON advancement system. JSON advancements support criteria, requirements, rewards, persistence, client synchronization, a tabbed progress view in the native achievement screen, Toasts, and announcements.

## Native achievement API

Use `RicRegistry.getInstance().registerAchievement(achievement, id)` for a native `Achievement` constructed with an available FML achievement ID. It adds RIC's name mapping; construct/register the native statistic through FML/the native achievement lifecycle and supply translations separately. `Handlers.Achievement` supplies crafting, pickup, smelting, and dimension-travel callbacks; see the [event guide](../core/events-and-api-map.md). A callback alone does not allocate an achievement or define a JSON advancement.

## Resource definition

Use one path per advancement ID:

| Resource | ID |
| --- | --- |
| `data/example/advancements/device.json` (1.20 convention) | `example:device` |
| `data/example/advancement/device.json` (1.21 convention) | `example:device` |
| `assets/example/advancements/device.json` (legacy) | `example:device` |

Packaged mod data loads on the server. `Advancements.registerDataPack(Path)` adds a directory/ZIP during setup; world `datapacks` entries have higher priority. Do not duplicate the same definition across the three layouts. Example `device.json`:

```json
{
  "display": {
    "icon": {"item": "minecraft:diamond"},
    "title": {"translate": "example.advancement.device.title"},
    "description": {"translate": "example.advancement.device.description"},
    "frame": "task",
    "show_toast": true,
    "announce_to_chat": true,
    "hidden": false
  },
  "criteria": {
    "activate": {"trigger": "minecraft:impossible"}
  },
  "rewards": {"experience": 10}
}
```

Add the title/description translation keys to your language files. This example uses `minecraft:impossible` so **your server gameplay event** awards it explicitly, rather than granting it automatically:

```java
import moddedmite.rustedironcore.api.advancement.Advancements;
import net.minecraft.ResourceLocation;
import net.minecraft.ServerPlayer;

public final class DeviceProgress {

    public static boolean activated(ServerPlayer player) {
        return Advancements.award(player,
                new ResourceLocation("example", "device"), "activate");
    }
}
```

The return value reports whether a criterion changed. Missing definitions/criteria or already-awarded progress do not produce a new award. `revoke` removes progress; `getProgress(player)` accesses the player's state. Awarding requires the logical server and a real server player; client display does not grant server progress.

## Custom criteria and Java definitions

Save as `ExampleAdvancements.java`. Call `register()` once during common mod initialization, before definitions are loaded; it initializes/registers the trigger and a definition. Call `onAction` only from your server action logic:

```java
import com.google.gson.JsonObject;
import moddedmite.rustedironcore.api.advancement.Advancement;
import moddedmite.rustedironcore.api.advancement.Advancements;
import moddedmite.rustedironcore.api.advancement.CriterionCodec;
import moddedmite.rustedironcore.api.advancement.SimpleCriterionTrigger;
import net.minecraft.ResourceLocation;
import net.minecraft.ServerPlayer;

public final class ExampleAdvancements {

    public static final SimpleCriterionTrigger<Integer> COUNT = Advancements.registerTrigger(
            new ResourceLocation("example", "action_count"),
            new SimpleCriterionTrigger<>(new CriterionCodec<>(
                    json -> json.get("count").getAsInt(),
                    count -> {
                        JsonObject json = new JsonObject();
                        json.addProperty("count", count);
                        return json;
                    })));

    public static void register() {
        Advancement.builder().addCriterion("three_actions", COUNT.createCriterion(3))
                .register(new ResourceLocation("example", "three_actions"));
    }

    public static void onAction(ServerPlayer player, int actualCount) {
        COUNT.trigger(player, requiredCount -> actualCount >= requiredCount);
    }
}
```

`CriterionCodec` supplies decode/encode functions. A legacy trigger may override `createInstance(JsonObject)` and use `createCriterion(conditions, instance)`. Trigger IDs and names must be unique; duplicate trigger/criterion registrations fail. For a resource definition using this trigger, use `"trigger": "example:action_count"` and `"conditions": {"count": 3}`.

`requirements` is AND across groups and OR within a group. `[["a"], ["b"]]` requires both; `[["a", "b"]]` requires either. All criterion names must be valid and covered. A parent describes the display tree and does not gate criterion progress.

## Mod-owned adapters and rewards

Register adapters during initialization, before loading/reload. `Advancements` exposes item resolvers/tags, block tags/state resolvers, entity types, enchantments, effects, biomes, structures, potion-item predicates, item components, loot conditions/functions, statistics, and load conditions. Prefer `registerItemResolver(namespace, resolver)` over a global resolver; return null when an ID is not yours. Returned resolved stacks are copied.

Use `registerReward(kind, id, Consumer<ServerPlayer>)` for mod equivalents of loot/recipe/function rewards, and `onCompleted` for completion callbacks. Completion rewards run on the server. Arbitrary modern commands/classes/components and unavailable gameplay require an owning-mod adapter; unsupported predicates are diagnosed, not silently accepted as matching.

## Persistence, reload, and data generation

RIC stores criterion timestamps and recipe unlock state in the player's save, retaining progress through death and dimension travel and synchronizing it to clients. Use `Advancements.reload()` when intentionally refreshing server definitions; do not award against cached definitions from an older reload. `/advancement` is the administrative command entry point.

`Advancement.builder()` supports parent/display/criteria/requirements/rewards; `build(id)` creates a definition and `register(id)` also registers it. `AdvancementGenerator.generate(output, singularDirectory, providers...)` writes provider output to `data/<namespace>/advancement/` when true or `advancements/` when false. Duplicate generated IDs and invalid output paths fail; filesystem errors are reported as `IOException`. Run generation as a development step, not every tick.

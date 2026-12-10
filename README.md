# RustedIronCore

[Simplified Chinese](README.zh-CN.md) | [API documentation](docs/en/README.md)

RustedIronCore (RIC) is a shared API library for Minecraft **1.6.4-MITE** mods running on **FishModLoader (FML)**. It provides gameplay hooks, registration helpers, networking, resource loading, and rendering APIs, including selected features adapted from modern Minecraft.

The examples below target the **1.6.2 API** and **Java 17**. This checkout builds against FML 3.4.2. Install a compatible RIC JAR alongside the mods that use it; multiplayer clients and servers need compatible builds for shared features.

**Work in progress:** RustedEnergy (RE) is still under development. Its APIs and behavior may change.

## API overview

| Area | Capabilities and entry points |
| --- | --- |
| Events and gameplay | [`Handlers`](docs/en/core/events-and-api-map.md) exposes registration and lifecycle hooks, recipes, loot, combat, attributes, world generation, and agriculture. |
| JSON models | [Blockstates, block/item models, display transforms, materials, and animated textures](docs/en/rendering/json-models.md). |
| Blockbench and Animated Java | [`.bbmodel` loading, skeletal animation, Molang, particles, sounds, display nodes, and shared rendering resources](docs/en/rendering/blockbench-models.md). |
| Equipment | [Model weapons, armor, and body attachments](docs/en/rendering/equipment-models.md), with native humanoid poses and texture/material extension points. |
| Windows and potions | [Named window types, container synchronization, and checked potion ID allocation](docs/en/gameplay/windows-and-potions.md). |
| HUD and text | [Titles, action bars, boss bars, Toast notifications, and text components](docs/en/rendering/hud-api.md); [resources, sounds, text, and command registration](docs/en/core/resources-sound-and-text.md) have a separate guide. |
| Achievement hooks | [`Handlers.Achievement`](docs/en/gameplay/advancements.md) exposes crafting, item pickup, smelting, and dimension travel events for native achievement logic. |
| JSON advancements | [JSON advancements, criteria, rewards, and progress APIs](docs/en/gameplay/advancements.md). |
| Capability lookup | [`BlockApiLookup` / `ItemApiLookup`](docs/en/gameplay/lookup-and-energy.md) for querying APIs provided by blocks, block entities, and items. |
| RustedEnergy (RE, WIP) | [Energy storage, transfer helpers, and container synchronization](docs/en/gameplay/lookup-and-energy.md); still under development. |
| Multiblocks | [Pattern matching, rotation/mirroring, validation, and structure tracking](docs/en/gameplay/multiblocks.md). |
| Math | [Immutable vectors, quaternions, and affine matrices](docs/en/core/math.md), independent of model formats. |

See the [documentation index](docs/en/README.md) for detailed guides and the [changelog](changeLog/更新日志.md) for version-specific changes. Guides are available in English and Chinese; API source includes Javadoc. [Networking/registration](docs/en/core/networking-and-registries.md) and [gameplay/world helpers](docs/en/gameplay/gameplay-and-world.md) cover APIs outside the model and HUD layers.

## Add RIC to your mod

In an existing FML Loom project, add the repository and dependency to `build.gradle`:

```groovy
repositories {
    maven {
        url = uri("https://maven.limingzxc.top/repository/maven-public/")
    }
}

dependencies {
    implementation "org.moddedmite:rusted-iron-core:1.6.2"
}
```

Merge this dependency into your mod's `fml.mod.json`:

```json
{
  "depends": {
    "rusted_iron_core": ">=1.6.2"
  }
}
```

Use a published version that contains the APIs you need. To develop against this checkout before a release, run `gradlew.bat publishToMavenLocal` in RIC and place `mavenLocal()` before remote repositories in your mod's build.

## Register a potion

Save this as `ExampleMod.java` and list `example.ExampleMod` in your mod's existing `entrypoints.main` array. FML calls `onInitialize()` on each side; register the effect once during common initialization.

```java
package example;

import moddedmite.rustedironcore.api.potion.Potions;
import moddedmite.rustedironcore.api.util.PotionExtend;
import net.fabricmc.api.ModInitializer;
import net.minecraft.Potion;
import net.minecraft.ResourceLocation;

public final class ExampleMod implements ModInitializer {

    public static Potion ward;

    @Override
    public void onInitialize() {
        ward = Potions.register(new ResourceLocation("example", "ward"),
                id -> new PotionExtend(id, false, 0x5070C0)
                        .setPotionName("effect.example.ward"));
    }
}
```

Provide the translation key in your own language resources. This registers the effect type; custom effect behavior belongs in your potion subclass. Automatic allocation checks occupied IDs, but native saves and packets still use numeric IDs: keep registration order and configuration consistent across client, server, and existing saves. See [windows and potions](docs/en/gameplay/windows-and-potions.md) for explicit IDs and compatibility rules.

## Bind an item model

Save this as `ExampleClientModels.java`. Call `ExampleClientModels.register(yourItem)` from your mod's **client setup**, after the item exists. Keep references to this class out of dedicated-server initialization.

```java
package example;

import moddedmite.rustedironcore.api.event.Handlers;
import moddedmite.rustedironcore.api.event.listener.IJsonModelListener;
import moddedmite.rustedironcore.api.model.JsonModelRegistry;
import net.minecraft.Item;

public final class ExampleClientModels {

    public static void register(Item item) {
        Handlers.JsonModel.register(new IJsonModelListener() {
            @Override
            public void onJsonModelRegister(JsonModelRegistry models) {
                models.registerItemModel(item, "example:item/device");
            }
        });
    }
}
```

Place the model at `assets/example/models/item/device.json` and its textures under `assets/example/textures/`. The model ID omits `models/` and `.json`; Blockbench resource IDs use a different convention documented in their guide. RIC handles loading and resource reloads, so registration callbacks should declare bindings without loading textures or drawing.

## Integration rules

- Use your mod's own namespace for its content. RIC's loader ID is `rusted_iron_core`; its bundled resources use `ric`, exposed by `RustedIronCore.RESOURCE_NAMESPACE`. RIC registers its own resource domain.
- Register common APIs on both sides, and keep GUI classes and rendering setup on the client. Follow each API's documented lifecycle and thread requirements.
- Mods own their gameplay, equipment sources, persistence, and synchronization. RIC supplies shared contracts; third-party animation or texture integrations belong in the mod providing those features.
- Modern-format support is documented per API. Equipment rendering does not create accessory inventory slots, and JSON or Blockbench resources do not supply missing gameplay systems automatically.

## Build

On Windows, run `gradlew.bat build` with Java 17. Build artifacts are written to `build/libs/`. Use `gradlew.bat publishToMavenLocal` to make a local development build available to dependent projects.

## License

RIC is distributed under the [MIT License](LICENSE). Bundled model runtimes have their own [third-party notices](src/main/resources/assets/ric/runtime/THIRD-PARTY.md) and license texts under `META-INF/licenses/`.

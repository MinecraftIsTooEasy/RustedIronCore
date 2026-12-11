# RIC API documentation

[Simplified Chinese](../zh-CN/README.md) | [Project README](../../README.md)

English guides live in `docs/en/`; Chinese guides live in `docs/zh-CN/`. Both use the same topic directories and filenames, with a language switch on each page. Examples target the current 1.6.2 API; see the linked source/Javadoc for individual method contracts. RustedEnergy (RE) is still WIP; see its guide for the current contracts.

RIC's loader ID is `rusted_iron_core`. Its built-in resources live under `assets/ric/`, identified by `ric:...`; use `RustedIronCore.RESOURCE_NAMESPACE` in Java. RIC registers that resource domain itself. Your mod registers only its own domain/content. Resource packs can override a bundled image at the same path, such as `assets/ric/textures/misc/enchanted_glint_item.png`.

## Core

| Topic | English | Simplified Chinese |
| --- | --- | --- |
| Events, lifecycle, and API map | [Read](core/events-and-api-map.md) | [Chinese](../zh-CN/core/events-and-api-map.md) |
| Networking and native registration | [Read](core/networking-and-registries.md) | [Chinese](../zh-CN/core/networking-and-registries.md) |
| Shared math types | [Read](core/math.md) | [Chinese](../zh-CN/core/math.md) |
| Resources, sounds, text, and commands | [Read](core/resources-sound-and-text.md) | [Chinese](../zh-CN/core/resources-sound-and-text.md) |

## Rendering

| Topic | English | Simplified Chinese |
| --- | --- | --- |
| JSON model integration | [Read](rendering/json-models.md) | [Chinese](../zh-CN/rendering/json-models.md) |
| Blockbench and Animated Java models | [Read](rendering/blockbench-models.md) | [Chinese](../zh-CN/rendering/blockbench-models.md) |
| Java equipment and body attachments | [Read](rendering/equipment-models.md) | [Chinese](../zh-CN/rendering/equipment-models.md) |
| HUD API | [Read](rendering/hud-api.md) | [Chinese](../zh-CN/rendering/hud-api.md) |

## Gameplay

| Topic | English | Simplified Chinese |
| --- | --- | --- |
| Achievements and JSON advancements | [Read](gameplay/advancements.md) | [Chinese](../zh-CN/gameplay/advancements.md) |
| Custom liquids and buckets | [Read](gameplay/fluids.md) | [Chinese](../zh-CN/gameplay/fluids.md) |
| Window types and potion registration | [Read](gameplay/windows-and-potions.md) | [Chinese](../zh-CN/gameplay/windows-and-potions.md) |
| Capability lookup and RustedEnergy (RE: WIP) | [Read](gameplay/lookup-and-energy.md) | [Chinese](../zh-CN/gameplay/lookup-and-energy.md) |
| Multiblock patterns and tracking | [Read](gameplay/multiblocks.md) | [Chinese](../zh-CN/gameplay/multiblocks.md) |
| Gameplay, blocks, entities, and worlds | [Read](gameplay/gameplay-and-world.md) | [Chinese](../zh-CN/gameplay/gameplay-and-world.md) |


Start with **Events, lifecycle, and API map** when choosing an entry point. `Handlers` is one part of the API: direct registries, lookup contracts, resources, geometry, networking, and value types have separate lifecycles.

Use the shared registration examples from the [project README](../../README.md). Keep authoritative state on the server, GUI/rendering on the client, and avoid retaining resource objects across reloads. Documentation examples are independent same-named Java files unless explicitly stated otherwise.

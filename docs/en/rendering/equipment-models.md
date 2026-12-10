# Java equipment models and body attachments

[Simplified Chinese](../../zh-CN/rendering/equipment-models.md) | [Documentation index](../README.md)

These client APIs adapt Minecraft Java 1.21.1's `HumanoidArmorLayer`, `HumanoidModel.copyPropertiesTo`, `ModelPart.translateAndRotate`, and item `ItemTransform` rules to MITE. RIC's model runtime reads `.bbmodel`; vanilla Java does not read that format. Bedrock `minecraft:attachable` is a separate system.

## Registration and lifecycle

After items exist, call `EquipmentModels.registerArmor` / `registerAttachment` during client initialization. Register once, not on every resource reload. Duplicate armor/attachment IDs throw `IllegalStateException`. Models load on first draw; reloads rebuild models, textures, and rig bindings. Shared caches retain definitions, not worn stacks or entities.

Registration, selectors, loading, and drawing run on the client thread. Armor uses existing synchronized native slots; attachments obtain stacks from the owning mod's `EquipmentStackProvider`. RIC does not add backpack/accessory slots or their persistence/networking. Public types are in `api.model.equipment`; the BB adapter is `api.model.blockbench.BlockbenchHumanoidModel`.

## Ownership and compatibility

| Owner | Responsibility |
| --- | --- |
| RIC | Generic loading, coordinates, final-pose contracts, materials, layers, and render-state restoration, using RIC/native public types. |
| Animation/texture mod | Integrate its actual final pose or texture behavior through RIC's public APIs; maintain its implementation/version handling. |
| Equipment mod | Register its models and supply equipment sources, synchronized state, animation lifecycle, and gameplay. |

RIC does not detect these dependents, reflect into them, or inject their classes. Feature providers maintain their own integration, so individual equipment mods do not duplicate it.

The equipment layer captures final joint matrices when the host main model is actually drawn, including root transforms, child scaling, and applied animation. Native `ModelRenderer` drawing is captured automatically. Replacement renderers must record their own final geometry boundary. Captures are scoped, nested draws restore outer scopes, and undrawn joints use current native fields.

The updated local MITE EMF/ETF projects implement their respective pose and random/blinking/emissive texture integrations. Use those builds with RIC 1.6.2; old builds do not gain integrations automatically. The generic native capture preserves external matrices such as Punchy's; EMF owns its replacement path. Resource/configuration rules remain with those mods; RIC does not convert JEM geometry.

### Custom renderer entry points

Call `EquipmentPoseCapture.recordPart(model, joint)` after applying root/joint transforms, scale, and external animation, immediately before submitting joint-local geometry. The current model-view matrix must be the actual draw matrix. Do not draw again or advance animation to capture it. Native parts need no extra call. Capture does not mutate GL state and only acts in the current main-model scope.

`HumanoidPose` is an entity-free immutable snapshot of seven joints, in native model pixels (X right, Y down), including parent and child transforms. Manual hosts can pass it to `BlockbenchHumanoidModel.pose(animation, finalPose, slot)` without adding those transforms again.

`HumanoidPose.fromModel(model)` reads current native fields; `partMatrix(model, part)` returns one `api.math.Matrix4`. Neither loads model files nor calls GL. `parts()` is `Map<HumanoidPart, Matrix4>`; all math uses [shared types](../core/math.md). Native pose calculation belongs to the generic pose layer, while the BB adapter owns coordinate conversion. Temporary external draw matrices require live capture.

Register appearance extensions once through `EquipmentModels.registerRenderExtension(id, extension)`; duplicate IDs fail. An extension decorates the same sampled pose: adjust textures, material, light, or color and call `next.draw`. Additional draws can supply overlays, with `isVisible(texture)` filtering faces. Extensions nest in registration order. Restore GL/third-party state even on exceptions; do not retain entities, advance animation, or change equipment. Example:

```java
import huix.glacier.util.Identifier;
import moddedmite.rustedironcore.api.model.JsonModelRenderType;
import moddedmite.rustedironcore.api.model.equipment.EquipmentModels;

public final class EquipmentAppearanceSetup {

    public static void register() {
        EquipmentModels.registerRenderExtension(new Identifier("example:appearance"),
                (context, textures, material, light, color, next) ->
                        next.draw(textures, JsonModelRenderType.TRANSLUCENT, light, 0x80FFFFFF));
    }
}
```

## Armor

Save examples as same-named Java files. During client initialization, pass your four registered armor items to `ArmorModels.register`:

```java
import huix.glacier.util.Identifier;
import moddedmite.rustedironcore.api.model.equipment.BlockbenchEquipmentModel;
import moddedmite.rustedironcore.api.model.equipment.EquipmentModels;
import moddedmite.rustedironcore.api.model.equipment.HumanoidPart;
import net.minecraft.ItemArmor;

import java.util.Map;

public final class ArmorModels {

    public static void register(ItemArmor helmet, ItemArmor chestplate,
                                ItemArmor leggings, ItemArmor boots) {
        BlockbenchEquipmentModel armor = new BlockbenchEquipmentModel(
                new Identifier("example:models/equipment/armor.bbmodel"),
                Map.of(
                        "head", HumanoidPart.HEAD,
                        "hat", HumanoidPart.HAT,
                        "body", HumanoidPart.BODY,
                        "right_arm", HumanoidPart.RIGHT_ARM,
                        "left_arm", HumanoidPart.LEFT_ARM,
                        "right_leg", HumanoidPart.RIGHT_LEG,
                        "left_leg", HumanoidPart.LEFT_LEG));
        EquipmentModels.registerArmor(helmet, armor);
        EquipmentModels.registerArmor(chestplate, armor);
        EquipmentModels.registerArmor(boots, armor);
        // 1.21.1 leggings use innerModel; bind their separate inner-layer resource.
        BlockbenchEquipmentModel inner = new BlockbenchEquipmentModel(
                new Identifier("example:models/equipment/armor_inner.bbmodel"), armor.bindings());
        EquipmentModels.registerArmor(leggings, inner);
    }
}
```

Bindings use node UUIDs or unique names. Duplicate names, duplicate bindings, missing joints, and unbound drawable geometry fail explicitly. Every drawable node must be bound or inherit a bound ancestor. Organizational parents may remain unbound; child bones may explicitly bind to another joint. Prefer UUIDs when names are ambiguous.

Models use Blockbench Java-export coordinates: X left, Y up, feet at Y=0, typical head pivot at Y=24. The adapter applies `[-x, 24-y, z]`, then inherits the actual host joint transform. Walking, looking, swinging, holding, blocking, bow poses, sneaking, riding, and integrated external animation come from the host draw. Do not add visual corrections or duplicate child transforms.

Armor must occupy the native slot matching `ItemArmor.armorType`. Draw order is chest, legs, feet, head:

| Slot | Visible parts |
| --- | --- |
| HEAD | head, hat |
| CHEST | body, right_arm, left_arm |
| LEGS | body, right_leg, left_leg |
| FEET | right_leg, left_leg |

Bound armor skips its legacy armor draw to avoid duplicates; other armor retains native/`IArmorModelListener` behavior. Automatic layers target `ModelBiped` hosts such as players and native humanoids. Other anatomies require appropriate renderer-owned adapters.

## Dye, overlays, and trims

`registerArmor(item, selector)` returns ordered model layers based on the current item/NBT. Base color uses native armor dye; ordinary material is white. Override `color(context)` for an independent white overlay, or `appearance(model, context)` for dynamic textures. Defaults follow cutout/no-cull and NO_OVERLAY, independent of skin hurt tint/opacity. Existing per-face shade, emission, brightness, and transparency still apply.

Use one registration approach per item. For a dyed base with an independent overlay:

```java
import huix.glacier.util.Identifier;
import moddedmite.rustedironcore.api.model.equipment.BlockbenchEquipmentModel;
import moddedmite.rustedironcore.api.model.equipment.EquipmentModels;
import moddedmite.rustedironcore.api.model.equipment.EquipmentRenderContext;
import net.minecraft.ItemArmor;

import java.util.List;

public final class DyedArmorModels {

    public static void register(ItemArmor chestplate, BlockbenchEquipmentModel base) {
        BlockbenchEquipmentModel overlay = new BlockbenchEquipmentModel(
                new Identifier("example:models/equipment/leather_overlay.bbmodel"), base.bindings()) {
            @Override
            public int color(EquipmentRenderContext context) {
                return 0xFFFFFFFF;
            }
        };
        EquipmentModels.registerArmor(chestplate, context -> List.of(base, overlay));
    }
}
```

An empty list hides the equipment. Selectors must return a non-null list and must not change game state. A stack/NBT change is read on the next draw. Native `ItemStack.hasEffect()` drives foil; after base layers, geometry with `hasFoil(context)=true` receives entity glint. Identical model/pose/bindings share a glint submission so overlays do not multiply the same geometry. A local overlay can return false and leave foil to the base.

MITE has no 1.21.1 armor-trim component/smithing system. This API supplies geometry/texture layers; the equipment mod supplies the actual trim state.

## Backpacks and accessories

Call `BackpackModels.register` on the client with an `EquipmentStackProvider` reading your mod's synchronized equipment; return null for an empty slot:

```java
import huix.glacier.util.Identifier;
import moddedmite.rustedironcore.api.model.equipment.BlockbenchEquipmentModel;
import moddedmite.rustedironcore.api.model.equipment.EquipmentModels;
import moddedmite.rustedironcore.api.model.equipment.EquipmentStackProvider;
import moddedmite.rustedironcore.api.model.equipment.HumanoidPart;

import java.util.List;
import java.util.Map;

public final class BackpackModels {

    public static void register(EquipmentStackProvider stacks) {
        BlockbenchEquipmentModel backpack = new BlockbenchEquipmentModel(
                new Identifier("example:models/equipment/backpack.bbmodel"),
                Map.of("backpack", HumanoidPart.BODY));
        EquipmentModels.registerAttachment(
                new Identifier("example:backpack"), stacks, context -> List.of(backpack));
    }
}
```

For attachments `context.slot()` is null, and all bound parts are visible. Bind head/body/arms/legs for hats, backpacks, bracelets, or other attachments. Draw order follows registration. Empty equipment skips the selector; selectors can return an empty list for conditions such as invisibility. As with Java equipment layers, default equipment visibility is independent of skin visibility.

## Weapons and item display

Register in `IJsonModelListener.onJsonModelRegister`. On the client, call `Handlers.JsonModel.register(new WeaponModels(weapon))` with your registered item, or merge the callback into an existing listener:

```java
import huix.glacier.util.Identifier;
import moddedmite.rustedironcore.api.event.listener.IJsonModelListener;
import moddedmite.rustedironcore.api.model.JsonModelRegistry;
import moddedmite.rustedironcore.api.model.equipment.BlockbenchEquipmentModel;
import moddedmite.rustedironcore.api.model.equipment.EquipmentModels;
import net.minecraft.Item;

public final class WeaponModels implements IJsonModelListener {

    private final Item weapon;

    public WeaponModels(Item weapon) {
        this.weapon = weapon;
    }

    @Override
    public void onJsonModelRegister(JsonModelRegistry registry) {
        EquipmentModels.registerItem(
                registry, this.weapon, new Identifier("example:item/weapon"),
                new BlockbenchEquipmentModel(new Identifier("example:models/equipment/weapon.bbmodel")));
    }
}
```

The model at `assets/example/models/item/weapon.json` supplies ordinary Java item display transforms, for example:

```json
{
  "parent": "builtin/entity",
  "display": {
    "thirdperson_righthand": {
      "rotation": [0, -90, 55],
      "translation": [0, 4, 0.5],
      "scale": [0.85, 0.85, 0.85]
    },
    "firstperson_righthand": {
      "rotation": [0, -90, 25],
      "translation": [1.13, 3.2, 1.13],
      "scale": [0.68, 0.68, 0.68]
    }
  }
}
```

RIC applies translation, rotation, scale, and model-center adjustment once; BB geometry retains its authored coordinates. GUI, ground, fixed, head, and left/right first/third-person contexts are supported. Left-hand X translation and Y/Z rotation follow `ItemTransform.apply`; absent left-hand display inherits the right-hand definition. Native MITE has only its normal right-hand flow. Existing custom left-hand/head hosts can use `JsonModernHeldItemRenderer`; this does not create an offhand inventory.

Items use item glint. Legacy extra passes skip builtin/entity models already completely rendered by this API. Java 1.21.1 does not add full worn armor/backpack/accessory rendering in first person; weapons retain actual use/swing/hand matrices.

## Animation and reference

Override `pose(model, context)` to sample a separately owned player/controller, or use `context.ageSeconds()` for explicitly synchronized pure sampling. Model animation is sampled before host joints. Rendering can repeat for contexts and glint: never advance clocks or dispatch effects there. Advance effectful `BlockbenchAnimationPlayer` instances on host ticks, synchronize start state, and close them on removal/equipment changes.

References are official-mapped Minecraft 1.21.1's `HumanoidArmorLayer.render/renderArmorPiece/setPartVisibility`, `HumanoidModel.copyPropertiesTo`, `AgeableListModel.renderToBuffer`, `ModelPart.translateAndRotate`, `ItemInHandLayer`, `CustomHeadLayer`, and `ItemTransform.apply`. Client SHA-1: `30c73b1c5da787909b2f73340419fdf13b9def88`; mappings: `2244b6f072256667bcd9a73df124d6c58de77992`. BB conversion follows `js/formats/modded_entity.ts` at Blockbench `a9603c8f144de07ef2fad03102fe0ef648ff014e`.

# Window types and potion registration

[Simplified Chinese](../../zh-CN/gameplay/windows-and-potions.md) | [Documentation index](../README.md)

Window types are in `api.gui`, client factories in `client.api.ClientWindowRegistry`, and potion registration in `api.potion.Potions` under `moddedmite.rustedironcore`.

Register common definitions once on both sides during mod initialization. Register GUI factories only on the client. Open windows from the server game thread; client factories run when the opening packet is handled. Common registration classes must not import GUI classes. Both sides need matching mods and registration configuration.

## Two different window IDs

New screens use a qualified name such as `example:properties`. RIC transmits the name on its own `RIC:open_window` channel. There is no global numeric screen-type allocation or negotiation; different registration order does not change name matching.

Native `Packet100OpenWindow.inventoryType` is a separate legacy screen-type number: vanilla occupies 0-13 and old mods may hardcode others, such as MITE-ITE's type 14. Named RIC windows do not claim those numbers.

`ServerPlayer.currentWindowId` / `Container.windowId` identify one open-container **session**, cycling through 1-100. `Network.nextWindowId(player)` advances this session number; it does not allocate a screen type.

## Register and open

Save each example as a same-named Java file. Access `PropertiesWindows.PROPERTIES` once during common initialization to register the same name/layout on both sides:

```java
import moddedmite.rustedironcore.api.gui.WindowType;
import moddedmite.rustedironcore.api.gui.WindowTypes;
import net.minecraft.ResourceLocation;

public final class PropertiesWindows {

    public static final WindowType PROPERTIES =
            WindowTypes.register(new ResourceLocation("example", "properties"));
}
```

On the client, call `PropertiesWindowScreens.register(PropertiesScreen::new)` with your GUI constructor:

```java
import moddedmite.rustedironcore.client.api.ClientWindowRegistry;
import net.minecraft.EntityClientPlayerMP;
import net.minecraft.GuiContainer;

import java.util.function.Function;

public final class PropertiesWindowScreens {

    public static void register(Function<EntityClientPlayerMP, ? extends GuiContainer> screens) {
        ClientWindowRegistry.register(PropertiesWindows.PROPERTIES,
                (player, packet) -> screens.apply(player));
    }
}
```

Return a `GuiContainer` with the same slot layout as the server container. RIC checks slot count, sets the client's open container/session ID, and displays the screen. Your mod does not need its own `Packet100OpenWindow` injection.

For factory signature compatibility, `packet` is still a `Packet100OpenWindow` data view. Named openings never transmit it as the native packet: `inventoryType` is -1, and the registered `WindowType` supplies identity. `packet.hasCoords()` reports coordinate presence; read coordinates from `packet.x/y/z`.

After permissions and interaction checks pass, open a newly constructed container on the server:

```java
import moddedmite.rustedironcore.api.gui.WindowTypes;
import net.minecraft.Container;
import net.minecraft.ServerPlayer;

public final class OpenPropertiesWindow {

    public static void open(ServerPlayer player, Container container) {
        WindowTypes.open(player, PropertiesWindows.PROPERTIES, container, "example.properties", false);
    }
}
```

`open` closes the previous container, advances the session ID, sends opening data, attaches the server container, and calls native `addCraftingToCrafters` for initial and subsequent slot/progress synchronization. `false` marks the title as a translation key; your GUI interprets `packet.useProvidedWindowTitle` and `packet.windowTitle`. Titles are limited to 32 UTF-16 characters; total slots, including player inventory, must not exceed 255.

Do not reuse `openContainer` or `inventoryContainer`. The caller and `Container.canInteractWith` retain ownership of range, block-presence, and access checks.

For block screens, register with `coordinates=true` and use the coordinate overload. RIC validates the transmitted coordinate flag against the client declaration:

```java
import moddedmite.rustedironcore.api.gui.WindowType;
import moddedmite.rustedironcore.api.gui.WindowTypes;
import net.minecraft.Container;
import net.minecraft.ResourceLocation;
import net.minecraft.ServerPlayer;

public final class MachineWindows {

    public static final WindowType MACHINE =
            WindowTypes.register(new ResourceLocation("example", "machine"), true);

    // Access MACHINE during common initialization; call only after server interaction checks.
    public static void open(ServerPlayer player, Container container, int x, int y, int z) {
        WindowTypes.open(player, MACHINE, container, "container.example.machine", false, x, y, z);
    }
}
```

Register the corresponding client factory, for example `(player, packet) -> new MachineScreen(player, packet.x, packet.y, packet.z)`:

```java
import moddedmite.rustedironcore.client.api.ClientWindowRegistry;
import net.minecraft.EntityClientPlayerMP;
import net.minecraft.GuiContainer;
import net.minecraft.Packet100OpenWindow;

import java.util.function.BiFunction;

public final class MachineWindowScreens {

    public static void register(
            BiFunction<EntityClientPlayerMP, Packet100OpenWindow, ? extends GuiContainer> screens) {
        ClientWindowRegistry.register(MachineWindows.MACHINE, screens);
    }
}
```

Both sides need matching named-window protocol support, names, layout flags, and slot layouts. Missing types/factories or mismatches fail explicitly; no fixed-number fallback is used. Each opening sends the full name, with no connection/world-specific numeric mapping retained across reconnects.

| API | Result / failure |
| --- | --- |
| `WindowTypes.register(name[, coordinates])` | Named `WindowType`; duplicate names throw `IllegalArgumentException`. |
| `WindowTypes.get(name)` | Registered type or `null`. |
| `WindowType.hasFixedNetworkId()` | `false` for named registration. |
| `WindowType.networkId()` | Only for explicit numeric registrations; named types throw `IllegalStateException`. |
| `ClientWindowRegistry.register(type, factory)` | Duplicate factory: `IllegalArgumentException`; factory must return a non-null GUI. |
| `WindowTypes.open(...)` | No return value; bad coordinates declaration, reused container, or packet limits: `IllegalArgumentException`. |

Client registration/factory/layout mismatches throw `IllegalStateException`. `requireRegistered` and `handleOpenWindow` are bridge methods, not normal integration entry points.

### Legacy numeric registration

`WindowTypes.register(name, number[, coordinates])` remains available for native packet integration, with numbers 14-255. `get(number)` only returns explicit numeric registrations, not vanilla or named types. It cannot detect hardcoded numbers hidden in other mods' Mixins. Prefer named registration for new screens.

## Potion effect IDs

Effect IDs are distinct from potion-item metadata. FML extends `Potion.potionTypes` to 256, while synchronization still uses a byte. Custom effects use IDs 24-255.

Register through a factory during common initialization. RIC completes native static initialization before checking slots or constructing the effect:

```java
import moddedmite.rustedironcore.api.potion.Potions;
import moddedmite.rustedironcore.api.util.PotionExtend;
import net.minecraft.Potion;
import net.minecraft.ResourceLocation;

public final class ExamplePotions {

    public static Potion registerSlow() {
        return Potions.register(
                new ResourceLocation("example", "slow"),
                numericId -> new PotionExtend(numericId, true, 0x808080)
                        .setPotionName("effect.example.slow"));
    }
}
```

Automatic allocation uses FML's `IdUtil.getNextPotionId()` and skips occupied slots. RIC supplies ID 255 when FML 3.4.x's exclusive allocation bound omits it. For a deliberate fixed-ID mapping:

```java
import moddedmite.rustedironcore.api.potion.Potions;
import moddedmite.rustedironcore.api.util.PotionExtend;
import net.minecraft.Potion;
import net.minecraft.ResourceLocation;

public final class FixedPotions {

    public static Potion registerWard() {
        return Potions.register(
                new ResourceLocation("example", "ward"), 40,
                numericId -> new PotionExtend(numericId, false, 0x80C0FF)
                        .setPotionName("effect.example.ward"));
    }
}
```

Name and numeric occupancy checks run before the factory. Construct exactly one potion using the supplied number. A throwing factory or mismatched number is a factory error; native constructor side effects are not rolled back.

`Potions.get(name)` and `getKey(potion)` return `null` when absent. Read native numeric identity from `potion.id` / `getId()`. Name registration does not generate translations, icons, brewing recipes, or effect behavior.

`RicRegistry.getInstance().registerPotion(name, factory)` and its fixed-ID overload use the same implementation. The existing `registerPotion(potion, name)` overload names an already constructed native instance; the same name/instance is idempotent, but conflicting names/instances fail. It cannot prevent a native constructor from overwriting a slot before registration. Prefer factories for new effects.

| Condition | Result |
| --- | --- |
| Duplicate name, occupied fixed number, number outside 24-255, factory ID mismatch | `IllegalArgumentException` |
| No automatic IDs remain | `IllegalStateException` |
| Unknown name / unnamed potion | `null` |

Client, server, and existing saves must retain consistent numeric mappings. Automatic mode requires consistent registration order; fixed mode requires the chosen number to remain stable and avoid legacy direct registrations. Names do not provide save migration or cross-side ID negotiation.

Factories can run directly during mod initialization without the old `Handlers.PotionRegistry` timing dependency. RIC restores IDs 128-255 as unsigned bytes in saves and client effect packets without changing NBT/network layouts.

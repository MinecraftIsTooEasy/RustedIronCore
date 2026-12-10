# HUD API

[Simplified Chinese](../../zh-CN/rendering/hud-api.md) | [Documentation index](../README.md)

The behavior follows Minecraft 1.21.1's `Gui`, `ChatListener`, `ServerBossEvent`, `BossHealthOverlay`, `PlayerTabOverlay`, and `ToastComponent`. RIC supplies display and synchronization; mods own trigger conditions, translations, and custom Toast registration.

## Registration and text

Register once during common initialization with the same ID on both sides. Native custom-payload channel IDs are limited to **20 characters including namespace and colon**. Channel IDs and translation keys are separate.

Save each example as a same-named Java file. Access `ExampleHud.HUD` once during initialization, then call the methods from the appropriate game events:

```java
import moddedmite.rustedironcore.api.chat.TextComponent;
import moddedmite.rustedironcore.api.hud.HudChannel;
import net.minecraft.EntityPlayer;
import net.minecraft.ResourceLocation;

public final class ExampleHud {

    public static final HudChannel HUD = HudChannel.register(new ResourceLocation("example", "hud"));

    public static void showIngredients(EntityPlayer player) {
        HUD.showActionBar(player, TextComponent.translatable("example.hint.ingredients", 3));
    }

    public static void showReady(EntityPlayer player) {
        HUD.showSystemMessage(player, TextComponent.translatable("example.message.ready"));
    }

    public static void showMessage(EntityPlayer player) {
        HUD.displayMessage(player, TextComponent.literal("Message"), true);
    }
}
```

Common APIs are in `api.hud`, client APIs in `client.api.hud`, and structured text in `api.chat.TextComponent`. Styles, colors, appended siblings, nested translation arguments, and keybind names are retained. Resolve command-context text on the server for the recipient; ordinary translations remain client-localized.

Server calls send to the specified player; client calls affect the local player. Trigger one side per interaction to avoid duplicates. Ordinary channels share native display positions; later messages replace earlier ones at that position. Positioned RIC hints distinguish anchor/offset slots.

`HotbarHint` is a compact facade over `HudChannel`. Register an ID through either API, not both.

## Action bar

Messages last 60 ticks and fade over the final 20, with optional native color animation. Text uses the modern shadow/backdrop behavior. `HudChannel` defaults to no repeat suppression; its four-argument overload accepts a delay. `HotbarHint` defaults to 10 ticks. `clearActionBar` clears the current message.

Action bars, titles, and custom hints use the modern `drawStringWithBackdrop` behavior. The default background is transparent. `Hud.setTextBackgroundOpacity(0.5F)` sets opacity (0-1), with two GUI pixels of padding and shared fade. This does not change MITE's own chat background.

## Positioned hints (RIC extension)

`HotbarHint.register(id)` / `register(id, repeatDelayTicks)` retain the native hotbar position. Supply `HintPosition` for other positions:

```java
import moddedmite.rustedironcore.api.chat.TextComponent;
import moddedmite.rustedironcore.api.hud.HintPosition;
import moddedmite.rustedironcore.api.hud.HotbarHint;
import net.minecraft.EntityPlayer;
import net.minecraft.ResourceLocation;

public final class ExampleHints {

    // Access HINT once during common initialization.
    public static final HotbarHint HINT = HotbarHint.register(
            new ResourceLocation("example", "hint"), HintPosition.TOP_CENTER.offset(0, 12));

    public static void showIngredients(EntityPlayer player) {
        HINT.showTranslated(player, "example.hint.ingredients", 3);
    }

    public static void showReady(EntityPlayer player) {
        HINT.show(player, TextComponent.translatable("example.hint.ready"));
    }

    public static void clear(EntityPlayer player) {
        HINT.clear(player);
    }
}
```

`register(id, position, repeatDelayTicks)` also controls repeats. Position is sent with the message; no extra packet or renderer is needed.

| Preset | Position |
| --- | --- |
| `HOTBAR` | Native position above the hotbar |
| `TOP_LEFT` / `TOP_CENTER` / `TOP_RIGHT` | Upper screen edge |
| `CENTER_LEFT` / `CENTER` / `CENTER_RIGHT` | Vertical center |
| `BOTTOM_LEFT` / `BOTTOM_CENTER` / `BOTTOM_RIGHT` | Lower screen edge |

Nine-grid presets inset eight GUI pixels from relevant edges. Offsets are positive right/down; `TOP_CENTER.offset(0, 12)` is therefore 20 pixels below the top. `new HintPosition(HintAnchor.TOP_RIGHT, -12, 24)` places the text's right edge 12 pixels inside the right edge and 24 below the top. Left/right anchors align the corresponding text edge; center anchors align its center. Layout uses scaled GUI dimensions and updates on resize/GUI-scale changes.

Unshifted `HOTBAR` keeps native shared-slot behavior. Other positions, including offset `HOTBAR`, use RIC's draw path with the same lifetime/fade and hide with the HUD or ghost state. Equal anchor/offset pairs share a slot; new text replaces old text. Repeat suppression is per current channel/text, and clearing a channel does not erase another channel's newer replacement. Different positions coexist; RIC does not automatically avoid chat, boss bars, titles, or Toasts.

Existing channels can call `showHint(player, text, position[, repeatDelay])` and `clearHint(player, position)` without registering another facade.

## Titles

```java
import moddedmite.rustedironcore.api.chat.TextComponent;
import moddedmite.rustedironcore.api.hud.HudChannel;
import net.minecraft.EntityPlayer;

public final class ExampleTitles {

    public static void show(HudChannel hud, EntityPlayer player) {
        hud.setTitleTimes(player, 10, 70, 20);
        hud.setSubtitle(player, TextComponent.translatable("example.subtitle"));
        hud.setTitle(player, TextComponent.translatable("example.title"));
    }

    public static void clear(HudChannel hud, EntityPlayer player) {
        hud.clearTitles(player, false);
    }
}
```

Titles use native centered layout, 4x title/2x subtitle scaling, and default 10/70/20 tick fade-in/stay/fade-out. Negative timing inputs preserve that component. Changing the subtitle does not restart timing; changing the title does. `clearTitles(player, true)` resets timings too. Client-only direct access is `Hud.getTitles()`.

## Tab header/footer

```java
import moddedmite.rustedironcore.api.chat.TextComponent;
import moddedmite.rustedironcore.api.hud.HudChannel;
import net.minecraft.EntityPlayer;

public final class ExampleTabList {

    public static void show(HudChannel hud, EntityPlayer player) {
        hud.setTabHeaderAndFooter(player,
                TextComponent.translatable("example.tab.header"),
                TextComponent.translatable("example.tab.footer"));
    }

    public static void clear(HudChannel hud, EntityPlayer player) {
        hud.clearTabList(player);
    }
}
```

Newlines and wrapping contribute to panel width and vertical placement. MITE still draws player rows, retaining level, scoreboard, teams, and latency. Native player-list visibility rules remain. The client entry point is `Hud.getTabList()`.

## Boss bars

```java
import moddedmite.rustedironcore.api.chat.TextComponent;
import moddedmite.rustedironcore.api.hud.BossBarColor;
import moddedmite.rustedironcore.api.hud.BossBarOverlay;
import moddedmite.rustedironcore.api.hud.HudChannel;
import moddedmite.rustedironcore.api.hud.ServerBossBar;
import net.minecraft.ServerPlayer;

public final class ExampleBossBars {

    public static ServerBossBar create(HudChannel hud, ServerPlayer player) {
        ServerBossBar boss = hud.createBossBar(
                TextComponent.translatable("example.boss.name"),
                BossBarColor.PURPLE, BossBarOverlay.NOTCHED_10);
        boss.setProgress(0.75F);
        boss.setDarkenScreen(true).setCreateWorldFog(true).setPlayBossMusic(true);
        boss.addPlayer(player);
        return boss; // Retain this handle and update progress from the host health.
    }

    public static void stopTracking(ServerBossBar boss, ServerPlayer player) {
        boss.removePlayer(player);
    }

    public static void close(ServerBossBar boss) {
        boss.setVisible(false);
        boss.removeAllPlayers();
    }
}
```

The mod owns subscriptions: add/remove players when tracking starts/stops, and clean up on entity removal. UUIDs identify bars. Name/progress/style/environment flags synchronize incrementally; hiding retains state and showing again sends full state.

Seven colors and continuous/6/10/12/20-segment overlays follow vanilla. Progress interpolates over 100 ms in insertion order and stops at one-third screen height. Native MITE boss bars remain above new bars. Fog follows native environment rules; boss music is selected only in the End. Client-only bars use `Hud.getBosses().add(new ClientBossBar(...))`.

## Toasts

Server system Toasts can be sent through the common channel:

```java
import moddedmite.rustedironcore.api.chat.TextComponent;
import moddedmite.rustedironcore.api.hud.HudChannel;
import moddedmite.rustedironcore.api.hud.SystemToastData;
import net.minecraft.EntityPlayer;
import net.minecraft.ResourceLocation;

public final class ExampleSystemToasts {

    public static void show(HudChannel hud, EntityPlayer player) {
        hud.showToast(player, new SystemToastData(
                new ResourceLocation("example", "notice"),
                TextComponent.translatable("example.notice.title"),
                TextComponent.translatable("example.notice.message")));
    }

    public static void remove(HudChannel hud, EntityPlayer player) {
        hud.removeToast(player, new ResourceLocation("example", "notice"));
    }
}
```

On the client, add `SystemToast`, `AdvancementToast`, `RecipeToast`, `TutorialToast`, or a custom `Toast`. Challenge sounds/title transitions, merged recipe icons, and tutorial progress follow their templates; achievement, recipe-unlock, and tutorial gameplay remain mod-owned.

```java
import moddedmite.rustedironcore.api.chat.TextComponent;
import moddedmite.rustedironcore.client.api.hud.AdvancementToast;
import moddedmite.rustedironcore.client.api.hud.AdvancementToastFrame;
import moddedmite.rustedironcore.client.api.hud.Hud;
import net.minecraft.ItemStack;
import net.minecraft.ResourceLocation;

public final class ExampleAdvancementToasts {

    // Call only on the client.
    public static void show(ItemStack iconStack) {
        Hud.getToasts().addToast(new AdvancementToast(
                new ResourceLocation("example", "achievement"),
                TextComponent.translatable("example.achievement.name"),
                iconStack, AdvancementToastFrame.CHALLENGE));
    }
}
```

For custom server-to-client Toasts, define matching `ToastType<T>` codecs in common code and register the factory on the client. Resolve custom command-context text with `ChatComponents.resolveFor(text, source, player)` before sending. `showToast(player, SystemToastData)` resolves its title/body automatically; ordinary translations remain client-side.

```java
import moddedmite.rustedironcore.api.hud.HudChannel;
import moddedmite.rustedironcore.api.hud.ToastType;
import moddedmite.rustedironcore.network.PacketByteBuf;
import net.minecraft.ResourceLocation;
import net.minecraft.ServerPlayer;

import java.util.function.BiConsumer;
import java.util.function.Function;

public final class ExampleNotices<T> {

    private final ToastType<T> type;

    // Create once during common initialization with matching codecs and ID on both sides.
    public ExampleNotices(Function<PacketByteBuf, T> reader, BiConsumer<PacketByteBuf, T> writer) {
        this.type = new ToastType<>(new ResourceLocation("example", "notice"), reader, writer);
    }

    public ToastType<T> type() {
        return this.type;
    }

    public void show(HudChannel hud, ServerPlayer player, T notice) {
        hud.showToast(player, this.type, notice);
    }
}
```

Pass that type and your Toast constructor to this client setup helper:

```java
import moddedmite.rustedironcore.api.hud.ToastType;
import moddedmite.rustedironcore.client.api.hud.Hud;
import moddedmite.rustedironcore.client.api.hud.Toast;

import java.util.function.Function;

public final class ExampleNoticeClient {

    public static <T> void register(ToastType<T> type, Function<T, Toast> factory) {
        Hud.getToasts().registerType(type, factory);
    }
}
```

`Toast.render` receives `HudGraphics`, the manager, and visible milliseconds after sliding in. Return `SHOW` or `HIDE`. Templates/custom Toasts may define size, token, text, textures, item icons, and display conditions. Height rounds up to 32-pixel slots with at most five occupied slots. `HudGraphics` supplies structured text, wrapping, arbitrary texture UVs, rectangles, items, and matrix operations. `setNotificationDisplayTimeMultiplier` adjusts template durations.

## Lifecycle and resources

Disconnect clears title, boss, Tab, Toast, and hint runtime state while retaining registered factories. Dimension changes do not clear display state still owned by the server.

The 1.21.1 GUI sprites live under `assets/ric/textures/gui/sprites/boss_bar/` and `toast/`; native sizes/crops/UVs are retained. Boss fill uses `Mth.lerpDiscrete(progress, 0, 182)`. Audio is under `assets/ric/sounds/ui/toast/` and `sounds/music/game/end/boss.ogg` and can be overridden by resource packs. The imported assets were checked against the local 1.21.1 asset index 17. Sounds use RIC's resource playback path; music uses MITE's music volume/source.

Reference checks cover routing, 60-tick action bars, 10/70/20 title timing, 100-ms boss interpolation, 600-ms Toast animation, and Tab layout. NeoForge-specific hooks are not part of the vanilla contract; MITE retains its player-row behavior.

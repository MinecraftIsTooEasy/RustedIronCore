# Resources, sounds, text, and commands

[Simplified Chinese](../../zh-CN/core/resources-sound-and-text.md) | [Documentation index](../README.md)

## Namespaces and resource lifecycle

Register your mod's own resource domain using FML during initialization. RIC registers `ric` for its bundled resources; its loader ID remains `rusted_iron_core`. Put owned resources under `assets/<your_namespace>/`. Use qualified IDs, not absolute disk paths. Client resource loading/drawing must stay out of dedicated-server initialization.

Resource pack selection and ordering belong to the pack manager. `ResourcePackOrder.packs(manager)` returns a low-to-high priority snapshot, `rank`/`exactRank` return -1 when absent, and `highest` chooses among candidate paths. RIC observes actual reload order rather than enabling/reordering packs for consumers. Its clear/add methods are reload bookkeeping; ordinary mods should not rewrite that stack.

`LegacyResourcePaths` and `LegacyTextureResources` bridge old/modern paths. `findMatching` also checks expected texture proportions so fixed-UV legacy models do not select a different atlas layout accidentally. Results may be null; retain original native behavior when an optional lookup fails. `ModernPackMetadata` handles metadata compatibility, not resource-pack discovery. `PackTextureResources`, `LegacyHudSprites`, and `ExactResourcePack` are specialized resource bridges, not general mod-registration hooks.

Do not retain model/texture handles across reload. The corresponding [JSON](../rendering/json-models.md), [BB/AJ](../rendering/blockbench-models.md), and [equipment](../rendering/equipment-models.md) APIs document cache ownership and disposal.

## Named sounds and explicit audio files

Save as `ExampleSounds.java`; access `CLICK` once during common initialization. Play from a logical-server event; native range/player handling broadcasts the event:

```java
import moddedmite.rustedironcore.api.sound.SoundEvent;
import moddedmite.rustedironcore.api.sound.SoundEvents;
import net.minecraft.ResourceLocation;
import net.minecraft.World;

public final class ExampleSounds {

    public static final SoundEvent CLICK = SoundEvents.register(
            new ResourceLocation("example", "device.click"));

    public static void play(World world, int x, int y, int z) {
        CLICK.play(world, x + 0.5, y + 0.5, z + 0.5, 1.0F, 1.0F);
    }
}
```

Declare `assets/example/sounds.json`:

```json
{
  "device.click": {
    "sounds": ["example:device/click"]
  }
}
```

Provide `assets/example/sounds/device/click.ogg`. Event IDs omit the `sounds/` prefix and `.ogg`; direct file playback uses the full path. Duplicate `SoundEvents.register` IDs throw `IllegalArgumentException`, and `get` returns null when unknown. Client packs choose weighted files/events and append/replace definitions. TileEntity sound calls need a live world; the player overload targets one player.

`ResourceSoundPlayer.playEvent` / `play` are client-only event/file playback. `playInstance` returns an owned `ResourceSoundInstance` or null when unavailable/muted/not initialized. Retain it for pause/resume/rate/close and close when the host is removed. Global pause/stop and resource reload are integrated; do not stop another host's source to clean up your own animation.

`BlockSoundType` on a `StepSound` subclass, or immutable `BlockSoundSet`, supplies separate break/step/place/hit/fall events. Assign it with `block.setStepSound(...)`; the resource event IDs must exist. It is independent of a JSON model.

## Structured text and click actions

`TextComponent` supports literal/translated/keybind/score/selector/NBT content, siblings, and inherited `TextStyle`. `ChatComponents.create` bridges it to native `ChatMessageComponent`; serializer helpers preserve JSON. Ordinary translations use the recipient's client language. Server text with selector/score/NBT context should first use `ChatComponents.resolveFor(text, source, target)`.

Save as `ExampleChat.java` and call on the server for a connected player:

```java
import moddedmite.rustedironcore.api.chat.ChatClickAction;
import moddedmite.rustedironcore.api.chat.ChatClickEvent;
import moddedmite.rustedironcore.api.chat.ChatComponents;
import moddedmite.rustedironcore.api.chat.TextComponent;
import net.minecraft.ServerPlayer;

public final class ExampleChat {

    public static void send(ServerPlayer player) {
        TextComponent link = TextComponent.literal("Open the project page")
                .withStyle(style -> style.withUnderlined(true).withClickEvent(
                        new ChatClickEvent(ChatClickAction.OPEN_URL, "https://example.com")));
        player.sendChatToPlayer(ChatComponents.create(link));
    }
}
```

Click actions include open URL/file, run/suggest command, copy to clipboard, and change page. Server-provided local-file actions are filtered; page changes apply only to a page-capable host. Opening links follows the client click flow. Insertion text is handled on Shift-click. Plain-string renderers can integrate hit ranges through `client.api.chat.ChatClickTextProviders`.

`ChatFonts` / `TextFonts` preserve and normalize the optional font ID for JSON/style inheritance. This does **not** implement arbitrary modern font atlases; actual glyph rendering still follows the available MITE/BGS font backend. [HUD](../rendering/hud-api.md) covers messages, titles, and Toasts built on structured text.

## Commands

Register commands through `Handlers.Command` during common initialization. Save as `ExampleCommandSetup.java`; pass your own `ICommand` implementation once. The minimal tree below provides only the command literal; add arguments/suggestions matching the command's actual syntax:

```java
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import moddedmite.rustedironcore.api.event.Handlers;
import net.minecraft.ICommand;
import net.minecraft.ICommandSender;

public final class ExampleCommandSetup {

    public static void register(ICommand command) {
        Handlers.Command.register(event -> {
            event.register(command);
            event.registerSuggestionTree(
                    LiteralArgumentBuilder.<ICommandSender>literal(command.getCommandName()));
        });
    }
}
```

`ICommand` owns execution, usage, permissions, and game effects. `registerSuggestionTree` supplies Brigadier parsing/suggestions/usage metadata; it does not implement execution automatically. Do not register mismatching syntax or give a suggestion tree responsibility for authorization. Commands are created at the proper command registration stage, rather than manually replacing a server dispatcher from client code.

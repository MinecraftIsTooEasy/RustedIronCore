# 资源、声音、文本与命令

[English](../../en/core/resources-sound-and-text.md) | [中文文档目录](../README.md)

## 资源归属与重载

模组通过 FML 注册自己的资源域，资源放 `assets/<自己的命名空间>/`，使用完整 ID，不使用绝对磁盘路径。RIC 自行注册 `ric`，加载 ID 仍为 `rusted_iron_core`；客户端资源加载/绘制不进入独立服务器初始化。

资源包选择排序由管理方负责。`ResourcePackOrder.packs` 返回低到高优先级快照，`rank/exactRank` 缺失为 -1，`highest` 从候选选择。RIC 记录实际顺序，不替接入方启用/重排包；clear/add 属重载记账，不由普通模组改写。

`LegacyResourcePaths/LegacyTextureResources` 桥接旧/新路径，`findMatching` 额外检查纹理比例，避免固定 UV 模型错用图集布局。可选查询失败返回 null 时保留原生行为。`ModernPackMetadata` 只处理元数据，不发现资源包。`PackTextureResources/LegacyHudSprites/ExactResourcePack` 是专用桥接，不是全局注册入口。

模型与纹理不跨重载长期持有，生命周期见 [JSON](../rendering/json-models.md)、[BB/AJ](../rendering/blockbench-models.md) 和 [装备](../rendering/equipment-models.md)。

## 声音

保存为 `ExampleSounds.java`，公共初始化首次访问 `CLICK`，在逻辑服务端事件中播放：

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

`assets/example/sounds.json`：

```json
{
  "device.click": {
    "sounds": ["example:device/click"]
  }
}
```

提供 `assets/example/sounds/device/click.ogg`。事件 ID 不带 `sounds/` 与 `.ogg`，直接文件播放带完整路径。事件重复注册抛 `IllegalArgumentException`，`get` 找不到返回 null。客户端包决定权重和 append/replace；TileEntity 播放需要世界，玩家重载只发目标玩家。

`ResourceSoundPlayer.playEvent/play` 仅客户端。`playInstance` 返回独立句柄，不可用/静音/未初始化可能为 null。宿主保留它暂停、恢复、调速、关闭，移除时关闭；全局暂停/停止与重载已接入，不为清理自己而停止其他宿主音源。

`BlockSoundType` 可在 `StepSound` 子类实现，或用不可变 `BlockSoundSet`，经 `setStepSound` 提供破坏/脚步/放置/敲击/摔落音效，事件资源需存在，能力不依赖 JSON 模型。

## 文本与点击

`TextComponent` 提供字面量/翻译/按键/计分板/选择器/NBT、拼接和继承样式。`ChatComponents.create` 桥接原生聊天组件，序列化保留 JSON。普通翻译在目标客户端完成；含命令上下文的文本先由服务端 `resolveFor(text,source,target)` 解析。

保存为 `ExampleChat.java`，服务端对已连接玩家发送：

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

支持打开 URL/文件、运行/建议命令、复制、翻页；服务器本地文件动作被过滤，翻页需要支持页面的宿主。链接走客户端点击流程，Shift 点击处理 insertion。纯文本渲染器通过 `ChatClickTextProviders` 接入命中范围。

`ChatFonts/TextFonts` 保存/规范化字体 ID 并参与继承，不代表已实现任意现代字形图集，实际仍由 MITE/BGS 后端绘制。HUD 用法见 [HUD](../rendering/hud-api.md)。

## 命令

公共初始化订阅 `Handlers.Command`。保存为 `ExampleCommandSetup.java`，传入自己的 `ICommand` 实现一次；例子只声明命令名，参数/建议继续按实际语法补充：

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

`ICommand` 负责执行、用法、权限和效果；补全树只提供 Brigadier 解析/建议/提示，不自动执行，也不代替权限校验。命令在相应注册阶段创建，不从客户端手动替换服务端 dispatcher。

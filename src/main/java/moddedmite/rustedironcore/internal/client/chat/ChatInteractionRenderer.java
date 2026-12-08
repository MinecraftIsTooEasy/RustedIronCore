package moddedmite.rustedironcore.internal.client.chat;

import moddedmite.rustedironcore.api.chat.TextHoverEvent;
import net.minecraft.FontRenderer;
import net.minecraft.Minecraft;

public final class ChatInteractionRenderer {

    public static void renderHoverTooltip(FontRenderer fontRenderer, TextHoverEvent hoverEvent,
                                          int mouseX, int mouseY, int screenWidth, int screenHeight) {
        if (hoverEvent == null) return;
        try {
            Minecraft minecraft = Minecraft.getMinecraft();
            switch (hoverEvent.action()) {
                case SHOW_TEXT ->
                        ChatHoverTooltipRenderer.render(fontRenderer, HoverEventTooltips.text(hoverEvent), mouseX, mouseY, screenWidth, screenHeight);
                case SHOW_ITEM ->
                        HoverEventTooltips.item(hoverEvent).ifPresent(stack -> ChatHoverTooltipRenderer.render(fontRenderer,
                                HoverEventTooltips.itemLines(stack, minecraft), mouseX, mouseY, screenWidth, screenHeight));
                case SHOW_ENTITY -> {
                    if (minecraft.gameSettings.advancedItemTooltips) {
                        HoverEventTooltips.entity(hoverEvent).ifPresent(lines -> ChatHoverTooltipRenderer.render(fontRenderer,
                                lines.stream().map(MiteTextComponentAdapter::toFormattedString).toList(), mouseX, mouseY, screenWidth, screenHeight));
                    }
                }
            }
        } catch (RuntimeException ignored) {
            // Invalid hover payloads do not affect chat rendering.
        }
    }
}

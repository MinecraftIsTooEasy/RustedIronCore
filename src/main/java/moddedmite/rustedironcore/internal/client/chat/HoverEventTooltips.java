package moddedmite.rustedironcore.internal.client.chat;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import moddedmite.rustedironcore.api.advancement.Advancements;
import moddedmite.rustedironcore.api.chat.TextComponent;
import moddedmite.rustedironcore.api.chat.TextComponentSerializer;
import moddedmite.rustedironcore.api.chat.TextHoverEvent;
import moddedmite.rustedironcore.internal.advancement.AdvancementAdapters;
import moddedmite.rustedironcore.internal.advancement.AdvancementJson;
import moddedmite.rustedironcore.internal.advancement.AdvancementStacks;
import moddedmite.rustedironcore.internal.chat.NbtPathEvaluator;
import net.minecraft.EntityList;
import net.minecraft.EntityListEntry;
import net.minecraft.Item;
import net.minecraft.ItemStack;
import net.minecraft.Minecraft;
import net.minecraft.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Native tooltip data for the three Minecraft 1.21.1 hover actions.
 */
public final class HoverEventTooltips {

    private static final Map<TextHoverEvent, Optional<ItemStack>> items = new WeakHashMap<>();
    private static final Map<TextHoverEvent, Optional<List<TextComponent>>> entities = new WeakHashMap<>();

    public static TextComponent text(TextHoverEvent event) {
        return TextComponentSerializer.fromJson(event.contents());
    }

    public static Optional<ItemStack> item(TextHoverEvent event) {
        return items.computeIfAbsent(event, HoverEventTooltips::readItem);
    }

    public static List<String> itemLines(ItemStack stack, Minecraft minecraft) {
        List<String> lines = new ArrayList<>();
        for (Object line : stack.getTooltip(minecraft.thePlayer, minecraft.gameSettings.advancedItemTooltips, null)) {
            lines.add((String) line);
        }
        return lines;
    }

    private static Optional<ItemStack> readItem(TextHoverEvent event) {
        if (event.contents().isJsonPrimitive()) {
            return Optional.ofNullable(Advancements.resolveItem(event.contents().getAsString()));
        }
        JsonObject contents = new JsonParser().parse(event.contents().toString()).getAsJsonObject();
        if (contents.has("tag")) {
            contents.add("nbt", contents.remove("tag"));
        }
        ItemStack stack;
        if (contents.get("id").isJsonPrimitive() && contents.getAsJsonPrimitive("id").isNumber()) {
            int id = AdvancementJson.integer(contents.get("id"), 0, Item.itemsList.length - 1);
            if (Item.itemsList[id] == null) return Optional.empty();
            stack = new ItemStack(Item.itemsList[id]);
            if (contents.has("count")) stack.stackSize = AdvancementJson.integer(contents.get("count"), 1, 99);
            if (contents.has("data")) stack.setItemSubtype(AdvancementJson.integer(contents.get("data"), 0, 32767));
            if (contents.has("nbt"))
                stack.setTagCompound(NbtPathEvaluator.parseCompound(contents.get("nbt").getAsString()));
            if (contents.has("components")) AdvancementStacks.apply(contents.getAsJsonObject("components"), stack);
        } else {
            if (contents.has("count")) AdvancementJson.integer(contents.get("count"), 1, 99);
            stack = AdvancementStacks.create(contents);
        }
        return Optional.of(stack);
    }

    public static Optional<List<TextComponent>> entity(TextHoverEvent event) {
        return entities.computeIfAbsent(event, HoverEventTooltips::readEntity);
    }

    private static Optional<List<TextComponent>> readEntity(TextHoverEvent event) {
        JsonObject contents = event.contents().getAsJsonObject();
        String type = contents.get("type").getAsString();
        ResourceLocation id = AdvancementJson.id(type);
        String legacyName = null;
        for (Object object : EntityList.entries) {
            EntityListEntry entry = (EntityListEntry) object;
            String registered = entry.name.contains(":") ? entry.name : AdvancementAdapters.entityTypeId(entry.name);
            if (registered.equals(id.toString())) {
                legacyName = entry.name;
                break;
            }
        }
        if (legacyName == null && id.toString().equals("minecraft:player")) legacyName = "Player";
        if (legacyName == null) return Optional.empty();
        UUID uuid = UUID.fromString(contents.get("id").getAsString());
        List<TextComponent> lines = new ArrayList<>();
        if (contents.has("name") && !contents.get("name").isJsonNull()) {
            lines.add(TextComponentSerializer.fromJson(contents.get("name")));
        }
        lines.add(TextComponent.translatable("gui.entity_tooltip.type",
                TextComponent.translatable("entity." + legacyName + ".name", type, List.of())));
        lines.add(TextComponent.literal(uuid.toString()));
        return Optional.of(List.copyOf(lines));
    }

    public static void clear() {
        items.clear();
        entities.clear();
    }
}

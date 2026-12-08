package moddedmite.rustedironcore.internal.chat;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import moddedmite.rustedironcore.api.advancement.Advancements;
import moddedmite.rustedironcore.api.chat.TextComponent;
import moddedmite.rustedironcore.api.chat.TextComponentSerializer;
import moddedmite.rustedironcore.api.chat.TextHoverEvent;
import net.minecraft.ItemStack;
import net.minecraft.NBTTagCompound;
import net.minecraft.NBTTagString;

/**
 * Minecraft's legacy hover-event text/SNBT representation.
 */
public final class LegacyHoverEvent {

    public static JsonElement contents(TextHoverEvent.Action action, JsonElement value) {
        if (action == TextHoverEvent.Action.SHOW_TEXT) return value;
        NBTTagCompound tag = NbtPathEvaluator.parseCompound(literalText(TextComponentSerializer.fromJson(value)));
        JsonObject contents = new JsonObject();
        if (action == TextHoverEvent.Action.SHOW_ITEM) {
            if (tag.getTag("id") instanceof NBTTagString id) contents.addProperty("id", id.data);
            else contents.addProperty("id", (int) tag.getShort("id"));
            NBTTagCompound nativeTag = (NBTTagCompound) tag.copy();
            if (tag.getTag("id") instanceof NBTTagString id) {
                ItemStack resolved = Advancements.resolveItem(id.data);
                if (resolved == null) throw new IllegalArgumentException("Unknown hover item: " + id.data);
                nativeTag.setShort("id", (short) resolved.itemID);
            }
            if (!nativeTag.hasKey("Count")) nativeTag.setByte("Count", (byte) 1);
            ItemStack stack = ItemStack.loadItemStackFromNBT(nativeTag);
            if (stack == null) throw new IllegalArgumentException("Invalid legacy hover item: " + tag);
            contents.addProperty("count", stack.stackSize);
            contents.addProperty("data", stack.getItemSubtype());
            if (stack.isItemStackDamageable()) {
                JsonObject components = new JsonObject();
                components.addProperty("minecraft:damage", stack.getItemDamage());
                contents.add("components", components);
            }
            if (stack.hasTagCompound()) contents.addProperty("nbt", NbtPathEvaluator.toSnbt(stack.stackTagCompound));
        } else {
            contents.addProperty("type", tag.getString("type"));
            contents.addProperty("id", tag.getString("id"));
            if (tag.hasKey("name")) contents.add("name", new JsonParser().parse(tag.getString("name")));
        }
        return contents;
    }

    private static String literalText(TextComponent component) {
        if (!(component.getContent() instanceof TextComponent.Literal literal)) {
            throw new IllegalArgumentException("Legacy hover data requires literal SNBT");
        }
        StringBuilder text = new StringBuilder(literal.text());
        for (TextComponent sibling : component.getSiblings()) text.append(literalText(sibling));
        return text.toString();
    }
}

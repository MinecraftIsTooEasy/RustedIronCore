package moddedmite.rustedironcore.internal.client.render;

import com.google.gson.JsonObject;

import moddedmite.rustedironcore.api.advancement.Advancements;
import moddedmite.rustedironcore.api.chat.TextComponentSerializer;
import moddedmite.rustedironcore.api.model.JsonBlockModelManager;
import moddedmite.rustedironcore.api.model.JsonBlockModelRenderer;
import moddedmite.rustedironcore.api.model.JsonModelDisplayContext;
import moddedmite.rustedironcore.api.model.JsonModernHeldItemRenderer;
import moddedmite.rustedironcore.api.model.animatedjava.DisplayBlockState;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchAppearance;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchNode;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchPose;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchVector;
import moddedmite.rustedironcore.internal.client.chat.TextLineSplitter;
import moddedmite.rustedironcore.mixin.accessor.OpenGlHelperAccessor;

import net.minecraft.Block;
import net.minecraft.FontRenderer;
import net.minecraft.ItemStack;
import net.minecraft.Minecraft;
import net.minecraft.OpenGlHelper;
import net.minecraft.RenderBlocks;
import net.minecraft.Tessellator;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

import java.nio.DoubleBuffer;
import java.util.List;
import java.util.Set;

/**
 * Built-in AJ item/block/text displays, using DisplayRenderer's actual geometry contracts.
 */
public final class AnimatedJavaDisplayRenderer {

    private static final Set<String> PREFIXES = Set.of("animated_java", "animated-java");
    private static final RenderBlocks BLOCKS = new RenderBlocks();

    public static boolean supports(String type) {
        int colon = type.indexOf(':');
        if (colon < 0 || !PREFIXES.contains(type.substring(0, colon))) return false;
        return Set.of("vanilla_item_display", "vanilla_block_display", "text_display")
                .contains(type.substring(colon + 1));
    }

    public static void render(
            BlockbenchNode node,
            BlockbenchPose pose,
            BlockbenchAppearance appearance,
            int packedLight) {
        GL11.glPushMatrix();
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        float oldBlock = OpenGlHelperAccessor.ric$getBlockLight(),
                oldSky = OpenGlHelperAccessor.ric$getSkyLight();
        try {
            double[] matrix = pose.matrix(node.id()).values();
            for (int i = 12; i < 15; i++) matrix[i] /= 16;
            DoubleBuffer buffer = BufferUtils.createDoubleBuffer(16);
            buffer.put(matrix).flip();
            GL11.glMultMatrix(buffer);
            JsonObject data = node.data();
            BlockbenchVector position = node.origin(), pivot = vector(data, "pivotOffset");
            GL11.glTranslated(
                    (position.x() + pivot.x()) / 16,
                    (position.y() + pivot.y()) / 16,
                    (position.z() + pivot.z()) / 16);
            int light = appearance.packedLight(node, packedLight);
            OpenGlHelper.setLightmapTextureCoords(
                    OpenGlHelper.lightmapTexUnit, light & 65535, light >>> 16);
            String type = node.type().substring(node.type().indexOf(':') + 1);
            switch (type) {
                case "vanilla_item_display" -> item(data);
                case "vanilla_block_display" -> block(data);
                case "text_display" -> text(data, light);
                default -> throw new IllegalArgumentException(
                        "Unknown Animated Java display type: " + type);
            }
        } finally {
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, oldBlock, oldSky);
            GL11.glPopAttrib();
            GL11.glPopMatrix();
        }
    }

    private static BlockbenchVector vector(JsonObject data, String key) {
        if (!data.has(key)) return BlockbenchVector.ZERO;
        var a = data.getAsJsonArray(key);
        return new BlockbenchVector(
                a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble());
    }

    private static void item(JsonObject data) {
        String id = string(data, "item", "minecraft:diamond");
        ItemStack stack = Advancements.resolveItem(id);
        if (stack == null) throw new IllegalArgumentException("Unknown display item: " + id);
        String transform = string(data, "itemDisplay", "none");
        JsonModelDisplayContext context = null;
        for (JsonModelDisplayContext candidate : JsonModelDisplayContext.values())
            if (candidate.getJsonName().equals(transform)) context = candidate;
        if (context == null)
            throw new IllegalArgumentException("Unknown item display transform: " + transform);
        GL11.glRotatef(180, 0, 1, 0);
        Minecraft client = Minecraft.getMinecraft();
        JsonModernHeldItemRenderer.render(
                client.entityRenderer.itemRenderer, client.thePlayer, stack, context);
    }

    private static void block(JsonObject data) {
        DisplayBlockState state = DisplayBlockState.parse(string(data, "block", "minecraft:stone"));
        ItemStack stack = Advancements.resolveItem(state.block().toString());
        if (stack == null || !stack.isBlock())
            throw new IllegalArgumentException("Unknown display block: " + state.block());
        Block block = Block.blocksList[stack.itemID];
        var selections =
                JsonBlockModelManager.INSTANCE.getBlockModelSelections(
                        state.block(), state.properties());
        if (!selections.isEmpty()) {
            for (var selection : selections)
                JsonBlockModelRenderer.renderBlockAsItemGeometry(
                        selection.model(), selection.variant(), block, stack, 1);
        } else {
            if (!state.properties().isEmpty())
                throw new IllegalArgumentException(
                        "Display block state resource is missing: "
                                + state.block()
                                + state.properties());
            GL11.glTranslated(0.5, 0.5, 0.5);
            BLOCKS.renderBlockAsItem(block, stack.getItemSubtype(), 1);
        }
    }

    private static void text(JsonObject data, int packedLight) {
        FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        TextLineSplitter splitter = new TextLineSplitter(font::getStringWidth);
        List<String> lines =
                splitter.splitLines(
                        TextComponentSerializer.fromJson(string(data, "text", "\"Hello World!\"")),
                        data.has("lineWidth") ? data.get("lineWidth").getAsInt() : 200);
        int width = lines.stream().mapToInt(splitter::stringWidth).max().orElse(0),
                height = lines.size() * 10;
        GL11.glRotatef(180, 0, 1, 0);
        GL11.glScalef(-0.025F, -0.025F, -0.025F);
        GL11.glTranslatef(1 - width / 2F, -height, 0);
        boolean through = data.has("seeThrough") && data.get("seeThrough").getAsBoolean();
        if (through) {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
        } else {
            GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
            GL11.glPolygonOffset(-1, -10);
        }
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glEnable(GL11.GL_BLEND);
        GL14.glBlendFuncSeparate(
                GL11.GL_SRC_ALPHA,
                GL11.GL_ONE_MINUS_SRC_ALPHA,
                GL11.GL_ONE,
                GL11.GL_ONE_MINUS_SRC_ALPHA);
        int background = backgroundColor(string(data, "backgroundColor", "#00000040"));
        if (background != 0) {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            OutlinePipeline.textured(false);
            Tessellator t = Tessellator.instance;
            t.startDrawingQuads();
            t.setBrightness(packedLight);
            t.setColorRGBA_I(background & 0xFFFFFF, background >>> 24);
            t.addVertex(-1, -1, 0);
            t.addVertex(-1, height, 0);
            t.addVertex(width, height, 0);
            t.addVertex(width, -1, 0);
            t.draw();
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            OutlinePipeline.textured(true);
        }
        String align = string(data, "align", "center");
        boolean shadow = data.has("shadow") && data.get("shadow").getAsBoolean();
        int opacity = data.has("textOpacity") ? data.get("textOpacity").getAsInt() & 255 : 255;
        for (int i = 0; i < lines.size(); i++) {
            int lineWidth = splitter.stringWidth(lines.get(i));
            float x =
                    switch (align) {
                        case "left" -> 0;
                        case "right" -> width - lineWidth;
                        case "center" -> (width - lineWidth) / 2F;
                        default -> throw new IllegalArgumentException(
                                "Unknown text display alignment: " + align);
                    };
            GL11.glPushMatrix();
            GL11.glTranslatef(x, i * 10, 0);
            font.drawString(lines.get(i), 0, 0, opacity << 24 | 0xFFFFFF, shadow);
            GL11.glPopMatrix();
        }
    }

    public static int backgroundColor(String value) {
        String hex = value.startsWith("#") ? value.substring(1) : value;
        if (hex.length() == 6) return 0xFF000000 | Integer.parseInt(hex, 16);
        if (hex.length() != 8)
            throw new IllegalArgumentException("Expected #RRGGBB or #RRGGBBAA: " + value);
        long rgba = Long.parseLong(hex, 16);
        return (int) ((rgba & 255) << 24 | rgba >>> 8);
    }

    private static String string(JsonObject data, String field, String fallback) {
        return data.has(field) ? data.get(field).getAsString() : fallback;
    }
}

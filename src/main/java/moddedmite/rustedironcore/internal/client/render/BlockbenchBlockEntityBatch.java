package moddedmite.rustedironcore.internal.client.render;

import moddedmite.rustedironcore.api.model.JsonModelRenderType;
import moddedmite.rustedironcore.api.model.blockbench.BatchedBlockEntityRenderer;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchAppearance;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchGeometryContext;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchModel;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchNode;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchPose;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchTextureResolver;
import moddedmite.rustedironcore.internal.client.texture.TextureSamplingState;

import net.minecraft.Tessellator;
import net.minecraft.TileEntitySpecialRenderer;

import org.lwjgl.opengl.GL11;

import java.util.function.IntUnaryOperator;

/** Shared native buffer for consecutive opt-in world renderers; never reorders block entities. */
public final class BlockbenchBlockEntityBatch {

    private static boolean accepting;
    private static JsonModelRenderType material;
    private static BlockbenchRenderBatch batch;

    public static void beforeRenderer(TileEntitySpecialRenderer renderer) {
        accepting = renderer instanceof BatchedBlockEntityRenderer;
        if (!accepting) flush();
    }

    public static void afterRenderer() {
        accepting = false;
    }

    public static boolean render(
            BlockbenchModel model, BlockbenchPose pose, BlockbenchTextureResolver textures,
            JsonModelRenderType material, int packedLight, IntUnaryOperator tint,
            BlockbenchAppearance appearance, double x, double y, double z) {
        if (!accepting || material.isTranslucent()) return false;
        // Check the whole model before appending anything: special nodes keep immediate semantics.
        for (BlockbenchNode node : model.nodes().values()) {
            if (!visible(node, pose, appearance)) continue;
            if ((!node.type().equals("cube") && !node.type().equals("mesh"))
                    || !appearance.billboard(node).equals("fixed")
                    || appearance.isEnchanted(node) || appearance.isGlowing(node)) return false;
        }
        if (batch == null || BlockbenchBlockEntityBatch.material != material) {
            flush();
            Tessellator tessellator = Tessellator.instance;
            if (tessellator.isDrawing)
                throw new IllegalStateException("Blockbench block rendering requires an idle Tessellator");
            GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT
                    | GL11.GL_CURRENT_BIT | GL11.GL_TEXTURE_BIT | GL11.GL_DEPTH_BUFFER_BIT
                    | GL11.GL_LIGHTING_BIT);
            TextureSamplingState.push(material.isItemMipmapped());
            GL11.glEnable(GL11.GL_NORMALIZE);
            if (material == JsonModelRenderType.SOLID) GL11.glDisable(GL11.GL_ALPHA_TEST);
            else {
                GL11.glEnable(GL11.GL_ALPHA_TEST);
                GL11.glAlphaFunc(GL11.GL_GEQUAL, 0.1F);
            }
            GL11.glDisable(GL11.GL_BLEND);
            batch = new BlockbenchRenderBatch(tessellator, textures, tint, -1);
            BlockbenchBlockEntityBatch.material = material;
        }
        for (BlockbenchNode node : model.nodes().values()) {
            if (!visible(node, pose, appearance)) continue;
            int light = appearance.packedLight(node, packedLight);
            batch.append(model, pose, node, BlockbenchGeometryContext.DEFAULT,
                    appearance, light, textures, tint, -1, x, y, z);
        }
        return true;
    }

    private static boolean visible(
            BlockbenchNode node, BlockbenchPose pose, BlockbenchAppearance appearance) {
        if (!pose.isVisible(node.id()) || !appearance.isVisible(node) || node.isInteraction()) return false;
        return switch (node.type()) {
            case "group", "armature", "armature_bone", "locator", "null_object", "bounding_box" -> false;
            default -> true;
        };
    }

    public static void flush() {
        if (batch == null) return;
        BlockbenchRenderBatch pending = batch;
        batch = null;
        material = null;
        try {
            pending.close();
        } finally {
            try {
                TextureSamplingState.pop();
            } finally {
                GL11.glPopAttrib();
            }
        }
    }
}

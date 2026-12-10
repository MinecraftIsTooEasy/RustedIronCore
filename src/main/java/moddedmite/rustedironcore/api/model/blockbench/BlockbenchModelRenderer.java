package moddedmite.rustedironcore.api.model.blockbench;

import moddedmite.rustedironcore.api.math.Matrix4;
import moddedmite.rustedironcore.api.math.Quaternion;
import moddedmite.rustedironcore.api.math.Vector3;

import moddedmite.rustedironcore.api.model.JsonModelRenderType;
import moddedmite.rustedironcore.internal.client.render.AnimatedJavaDisplayRenderer;
import moddedmite.rustedironcore.internal.client.render.BlockbenchBlockEntityBatch;
import moddedmite.rustedironcore.internal.client.render.BlockbenchRenderBatch;
import moddedmite.rustedironcore.internal.client.render.DisplayShadowRenderer;
import moddedmite.rustedironcore.internal.client.render.GlintPipeline;
import moddedmite.rustedironcore.internal.client.render.OutlinePipeline;
import moddedmite.rustedironcore.internal.client.texture.TextureSamplingState;

import net.minecraft.Entity;
import net.minecraft.Minecraft;
import net.minecraft.Tessellator;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

import java.nio.DoubleBuffer;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.IntUnaryOperator;

/**
 * Client render-thread draw API for block entities, entities and builtin/entity item callbacks.
 * The caller supplies the model-to-scene matrix and lighting. An idle native Tessellator is
 * required; never invoke this from inside an unfinished terrain tessellation batch.
 */
public final class BlockbenchModelRenderer {

    private static final Map<String, BlockbenchNodeRenderer> NODE_RENDERERS = new HashMap<>();

    /**
     * Registers/replaces a client renderer for a visible custom node type during client setup.
     */
    public static void registerNodeRenderer(String type, BlockbenchNodeRenderer renderer) {
        NODE_RENDERERS.put(type, renderer);
    }

    /**
     * Submits a block model at a native camera-relative block entity position. Call on the client
     * render thread from a {@link BatchedBlockEntityRenderer}, without pushing/translating GL
     * matrices. Fixed cube/mesh geometry using opaque/cutout materials shares the native buffer
     * with consecutive compatible block entities. Geometry, light and tint are consumed now;
     * GPU submission occurs at a rendering boundary or before the world lightmap is disabled.
     *
     * <p>Special nodes, translucent materials and calls outside that world loop use the immediate
     * renderer with the supplied translation and preserve the caller's existing scene matrix.
     * All parameters are non-null; the pose must belong to the supplied model.
     *
     * @param model shared project definition
     * @param pose evaluated model state; may be changed after return
     * @param textures shared texture resolver; reuse it to allow batching between instances
     * @param material alpha/blend and texture-sampling contract
     * @param packedLight native packed sky/block light for this block
     * @param tint RGB multiplier for each tint index
     * @param appearance node visibility, textures and light overrides
     * @param x camera-relative block origin X, in blocks
     * @param y camera-relative block origin Y, in blocks
     * @param z camera-relative block origin Z, in blocks
     * @throws IllegalStateException if an unrelated Tessellator batch is already open
     */
    public static void renderBlock(
            BlockbenchModel model, BlockbenchPose pose, BlockbenchTextureResolver textures,
            JsonModelRenderType material, int packedLight, IntUnaryOperator tint,
            BlockbenchAppearance appearance, double x, double y, double z) {
        if (BlockbenchBlockEntityBatch.render(
                model, pose, textures, material, packedLight, tint, appearance, x, y, z)) return;
        BlockbenchBlockEntityBatch.flush();
        GL11.glPushMatrix();
        try {
            GL11.glTranslated(x, y, z);
            render(model, pose, textures, material, packedLight, tint, appearance);
        } finally {
            GL11.glPopMatrix();
        }
    }

    /**
     * Draws with default appearance and the current client camera orientation.
     */
    public static void render(
            BlockbenchModel model,
            BlockbenchPose pose,
            BlockbenchTextureResolver textures,
            JsonModelRenderType material,
            int packedLight,
            IntUnaryOperator tint) {
        render(model, pose, textures, material, packedLight, tint, BlockbenchAppearance.DEFAULT);
    }

    public static void render(
            BlockbenchModel model,
            BlockbenchPose pose,
            BlockbenchTextureResolver textures,
            JsonModelRenderType material,
            int packedLight,
            IntUnaryOperator tint,
            BlockbenchAppearance appearance) {
        Entity camera = Minecraft.getMinecraft().renderViewEntity;
        render(
                model,
                pose,
                textures,
                material,
                packedLight,
                tint,
                appearance,
                camera == null
                        ? BlockbenchRenderContext.DEFAULT
                        : new BlockbenchRenderContext(
                        0, 0, camera.rotationYaw, camera.rotationPitch));
    }

    public static void render(
            BlockbenchModel model,
            BlockbenchPose pose,
            BlockbenchTextureResolver textures,
            JsonModelRenderType material,
            int packedLight,
            IntUnaryOperator tint,
            BlockbenchAppearance appearance,
            BlockbenchRenderContext context) {
        render(model, pose, textures, material, packedLight, tint, appearance, context, -1);
    }

    /**
     * Draws the evaluated pose, restoring GL attributes and internal matrix pushes before return.
     *
     * @param model       shared project definition
     * @param pose        evaluated state belonging to the same model
     * @param textures    binds each ordered texture batch; texture UV mapping follows each bind
     * @param material    alpha/blend and texture-sampling contract
     * @param packedLight native packed sky/block light, for example {@code 0xF000F0} for full light
     * @param tint        RGB color for a tint index; no alpha channel
     * @param appearance  visibility, texture and display appearance overrides
     * @param context     camera/root orientation and optional world context for ground shadows
     * @param color       ARGB multiplier, including opacity/hurt color; {@code 0xFFFFFFFF} is neutral
     * @throws IllegalStateException if the shared Tessellator is already drawing
     */
    public static void render(
            BlockbenchModel model,
            BlockbenchPose pose,
            BlockbenchTextureResolver textures,
            JsonModelRenderType material,
            int packedLight,
            IntUnaryOperator tint,
            BlockbenchAppearance appearance,
            BlockbenchRenderContext context,
            int color) {
        BlockbenchBlockEntityBatch.flush();
        Tessellator tessellator = Tessellator.instance;
        if (tessellator.isDrawing)
            throw new IllegalStateException(
                    "Blockbench model rendering requires an idle Tessellator");
        GL11.glPushAttrib(
                GL11.GL_ENABLE_BIT
                        | GL11.GL_COLOR_BUFFER_BIT
                        | GL11.GL_CURRENT_BIT
                        | GL11.GL_TEXTURE_BIT
                        | GL11.GL_DEPTH_BUFFER_BIT
                        | GL11.GL_LIGHTING_BIT);
        TextureSamplingState.push(material.isItemMipmapped());
        try {
            GL11.glEnable(GL11.GL_NORMALIZE);
            if (!GlintPipeline.isRendering() && !OutlinePipeline.isCapturing()) {
                if (material == JsonModelRenderType.SOLID) GL11.glDisable(GL11.GL_ALPHA_TEST);
                else {
                    GL11.glEnable(GL11.GL_ALPHA_TEST);
                    GL11.glAlphaFunc(GL11.GL_GEQUAL, 0.1F);
                }
                if (material.isTranslucent()) {
                    GL11.glEnable(GL11.GL_BLEND);
                    GL14.glBlendFuncSeparate(
                            GL11.GL_SRC_ALPHA,
                            GL11.GL_ONE_MINUS_SRC_ALPHA,
                            GL11.GL_ONE,
                            GL11.GL_ONE_MINUS_SRC_ALPHA);
                } else GL11.glDisable(GL11.GL_BLEND);
            }
            try (BlockbenchRenderBatch batch = new BlockbenchRenderBatch(tessellator, textures, tint, color)) {
                for (BlockbenchNode node : model.nodes().values()) {
                    if (!pose.isVisible(node.id())
                            || !appearance.isVisible(node)
                            || node.type().equals("group")
                            || node.type().equals("armature")
                            || node.type().equals("armature_bone")
                            || node.type().equals("locator")
                            || node.type().equals("null_object")
                            || node.type().equals("bounding_box")
                            || node.isInteraction()) continue;
                    if ((node.type().equals("cube") || node.type().equals("mesh"))
                            && appearance.billboard(node).equals("fixed")
                            && !appearance.isEnchanted(node)
                            && !appearance.isGlowing(node)) {
                        appendGeometry(
                                model, node, pose, appearance, packedLight,
                                BlockbenchGeometryContext.DEFAULT, batch);
                        continue;
                    }
                    batch.flush();
                    GL11.glPushMatrix();
                    GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
                    try {
                        applyBillboard(appearance.billboard(node), context);
                        drawNode(
                                model,
                                node,
                                pose,
                                textures,
                                packedLight,
                                tint,
                                appearance,
                                context,
                                color);
                        if (appearance.isEnchanted(node))
                            GlintPipeline.render(
                                    false,
                                    () ->
                                            drawNode(
                                                    model,
                                                    node,
                                                    pose,
                                                    textures,
                                                    packedLight,
                                                    tint,
                                                    appearance,
                                                    context,
                                                    color));
                        if (appearance.isGlowing(node))
                            OutlinePipeline.capture(
                                    appearance.glowColor(node),
                                    () ->
                                            drawNode(
                                                    model,
                                                    node,
                                                    pose,
                                                    textures,
                                                    packedLight,
                                                    tint,
                                                    appearance,
                                                    context,
                                                    color));
                    } finally {
                        GL11.glPopAttrib();
                        GL11.glPopMatrix();
                    }
                }
            }
            if (context.worldContext() != null) {
                Set<String> shadows = new HashSet<>();
                for (BlockbenchNode node : model.nodes().values())
                    if (pose.isVisible(node.id())
                            && appearance.isVisible(node)
                            && shadows.add(appearance.shadowOwner(node))) {
                        BlockbenchNode owner = model.nodes().get(appearance.shadowOwner(node));
                        DisplayShadowRenderer.render(
                                context.worldContext(),
                                context.worldContext()
                                        .nodeMatrix(pose, owner)
                                        .transform(Vector3.ZERO),
                                appearance.shadowRadius(node),
                                appearance.shadowStrength(node));
                    }
            }
        } finally {
            TextureSamplingState.pop();
            GL11.glPopAttrib();
        }
        OutlinePipeline.finishModel();
    }

    private static void drawNode(
            BlockbenchModel model,
            BlockbenchNode node,
            BlockbenchPose pose,
            BlockbenchTextureResolver textures,
            int packedLight,
            IntUnaryOperator tint,
            BlockbenchAppearance appearance,
            BlockbenchRenderContext context,
            int color) {
        Tessellator tessellator = Tessellator.instance;
        if (AnimatedJavaDisplayRenderer.supports(node.type())) {
            AnimatedJavaDisplayRenderer.render(node, pose, appearance, packedLight);
            return;
        }
        if (!Set.of(
                        "cube",
                        "mesh",
                        "billboard",
                        "texture_mesh",
                        "generated_item_mesh",
                        "spline",
                        "spline_mesh")
                .contains(node.type())) {
            BlockbenchNodeRenderer renderer = NODE_RENDERERS.get(node.type());
            if (renderer == null)
                throw new IllegalArgumentException(
                        "No renderer registered for Blockbench node type: " + node.type());
            renderer.render(model, node, pose);
            return;
        }
        BlockbenchGeometryContext geometryContext = BlockbenchGeometryContext.DEFAULT;
        if (node.type().equals("billboard")) {
            DoubleBuffer view = BufferUtils.createDoubleBuffer(16);
            GL11.glGetDouble(GL11.GL_MODELVIEW_MATRIX, view);
            double[] values = new double[16];
            view.get(values);
            Matrix4 camera = Matrix4.of(values).inverse();
            geometryContext = new BlockbenchGeometryContext(
                    camera.transform(Vector3.ZERO).multiply(16),
                    camera.rotation(),
                    context.worldContext() == null
                            ? Quaternion.IDENTITY
                            : context.worldContext().modelToWorld().get().rotation(),
                    BlockbenchModels.INSTANCE::image);
        } else if (node.type().equals("texture_mesh") || node.type().equals("generated_item_mesh")) {
            geometryContext = new BlockbenchGeometryContext(
                    BlockbenchGeometryContext.DEFAULT.cameraPosition(),
                    Quaternion.IDENTITY, Quaternion.IDENTITY,
                    BlockbenchModels.INSTANCE::image);
        }
        if (node.type().equals("billboard")) GL11.glDisable(GL11.GL_CULL_FACE);
        try (BlockbenchRenderBatch batch = new BlockbenchRenderBatch(tessellator, textures, tint, color)) {
            appendGeometry(model, node, pose, appearance, packedLight, geometryContext, batch);
        }
    }

    private static void appendGeometry(
            BlockbenchModel model, BlockbenchNode node, BlockbenchPose pose,
            BlockbenchAppearance appearance, int packedLight,
            BlockbenchGeometryContext context, BlockbenchRenderBatch batch) {
        int light = appearance.packedLight(node, packedLight);
        batch.append(model, pose, node, context, appearance, light);
    }

    private static void applyBillboard(String mode, BlockbenchRenderContext context) {
        if (mode.equals("fixed")) return;
        if (!Set.of("vertical", "horizontal", "center").contains(mode))
            throw new IllegalArgumentException("Unknown display billboard mode: " + mode);
        Quaternion delta =
                context.orientation("fixed").inverse().multiply(context.orientation(mode));
        DoubleBuffer matrix = BufferUtils.createDoubleBuffer(16);
        matrix.put(
                        Matrix4.transform(
                                        Vector3.ZERO,
                                        Vector3.ZERO,
                                        delta,
                                        Vector3.ONE)
                                .values())
                .flip();
        GL11.glMultMatrix(matrix);
    }
}

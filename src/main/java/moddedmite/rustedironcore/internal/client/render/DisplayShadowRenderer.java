package moddedmite.rustedironcore.internal.client.render;

import moddedmite.rustedironcore.api.model.blockbench.BlockbenchAnimationContext;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchMatrix;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchVector;

import net.minecraft.AxisAlignedBB;
import net.minecraft.Block;
import net.minecraft.Minecraft;
import net.minecraft.ResourceLocation;
import net.minecraft.Tessellator;
import net.minecraft.World;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

import java.nio.DoubleBuffer;
import java.util.Arrays;
import java.util.List;
import java.util.TreeSet;

/**
 * EntityRenderDispatcher.renderShadow/renderBlockShadow, using MITE's actual collision/light
 * queries.
 */
public final class DisplayShadowRenderer {

    private static final ResourceLocation SHADOW = new ResourceLocation("textures/misc/shadow.png");

    public static void render(
            BlockbenchAnimationContext context,
            BlockbenchVector center,
            float radius,
            float strength) {
        if (radius <= 0 || strength <= 0) return;
        radius = Math.min(radius, 32);
        BlockbenchMatrix worldMatrix = context.modelToWorld().get(),
                inverse = worldMatrix.inverse();
        BlockbenchVector camera = ClientMolangQueries.cameraPosition();
        double distance = center.subtract(camera).dot(center.subtract(camera));
        float weight = (float) (1 - distance / 256) * strength;
        if (weight <= 0) return;
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glPushMatrix();
        try {
            // VIEW_OFFSET_Z_LAYERING scales the complete view-space position, including
            // translation.
            DoubleBuffer view = BufferUtils.createDoubleBuffer(16);
            GL11.glGetDouble(GL11.GL_MODELVIEW_MATRIX, view);
            for (int i = 0; i < 16; i++) if (i % 4 < 3) view.put(i, view.get(i) * 0.99975586);
            GL11.glLoadMatrix(view);
            Minecraft.getMinecraft().getTextureManager().bindTexture(SHADOW);
            GL11.glEnable(GL11.GL_BLEND);
            GL14.glBlendFuncSeparate(
                    GL11.GL_SRC_ALPHA,
                    GL11.GL_ONE_MINUS_SRC_ALPHA,
                    GL11.GL_ONE,
                    GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthFunc(GL11.GL_LEQUAL);
            GL11.glDepthMask(false);
            GL11.glEnable(GL11.GL_CULL_FACE);
            float reach = Math.min(weight / 0.5F, radius);
            World world = context.world();
            for (int z = floor(center.z() - radius); z <= floor(center.z() + radius); z++)
                for (int x = floor(center.x() - radius); x <= floor(center.x() + radius); x++)
                    for (int y = floor(center.y() - reach); y <= floor(center.y()); y++)
                        block(
                                world,
                                x,
                                y,
                                z,
                                center,
                                radius,
                                weight - (float) (center.y() - y) * 0.5F,
                                inverse);
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    private static void block(
            World world,
            int x,
            int y,
            int z,
            BlockbenchVector center,
            float radius,
            float weight,
            BlockbenchMatrix inverse) {
        if (!world.blockExists(x, y - 1, z) || world.getBlockLightValue(x, y, z) <= 3) return;
        Block block = world.getBlock(x, y - 1, z);
        if (block == null
                || block.getRenderType() == -1
                || !fullCollision(block.getCollisionBounds(world, x, y - 1, z, null), x, y - 1, z))
            return;
        float alpha = Math.min(1, weight * 0.5F * world.getLightBrightness(x, y, z));
        if (alpha < 0) return;
        int metadata = world.getBlockMetadata(x, y - 1, z);
        double minX = x + block.getBlockBoundsMinX(metadata),
                maxX = x + block.getBlockBoundsMaxX(metadata);
        double height = y + block.getBlockBoundsMinY(metadata);
        double minZ = z + block.getBlockBoundsMinZ(metadata),
                maxZ = z + block.getBlockBoundsMaxZ(metadata);
        Tessellator t = Tessellator.instance;
        int oldLight = t.brightness;
        boolean hadLight = t.hasBrightness;
        t.startDrawingQuads();
        t.setBrightness(15728880);
        t.setColorRGBA(255, 255, 255, (int) Math.floor(alpha * 255));
        t.setNormal(0, 1, 0);
        for (double[] vertex :
                new double[][]{
                        {minX, height, minZ},
                        {minX, height, maxZ},
                        {maxX, height, maxZ},
                        {maxX, height, minZ}
                }) {
            BlockbenchVector local =
                    inverse.transform(new BlockbenchVector(vertex[0], vertex[1], vertex[2]));
            t.addVertexWithUV(
                    local.x(),
                    local.y(),
                    local.z(),
                    -(vertex[0] - center.x()) / (2 * radius) + 0.5,
                    -(vertex[2] - center.z()) / (2 * radius) + 0.5);
        }
        try {
            t.draw();
        } finally {
            t.brightness = oldLight;
            t.hasBrightness = hadLight;
        }
    }

    private static boolean fullCollision(Object collision, int blockX, int blockY, int blockZ) {
        List<AxisAlignedBB> boxes =
                collision instanceof AxisAlignedBB box
                        ? List.of(box)
                        : collision instanceof AxisAlignedBB[] multiple
                          ? Arrays.asList(multiple)
                          : List.of();
        if (boxes.isEmpty()) return false;
        // MITE collision bounds use world coordinates; modern VoxelShape uses block-local ones.
        TreeSet<Double> xs = new TreeSet<>(List.of((double) blockX, blockX + 1D)),
                ys = new TreeSet<>(List.of((double) blockY, blockY + 1D)),
                zs = new TreeSet<>(List.of((double) blockZ, blockZ + 1D));
        for (AxisAlignedBB box : boxes) {
            if (box.minX < blockX
                    || box.minY < blockY
                    || box.minZ < blockZ
                    || box.maxX > blockX + 1
                    || box.maxY > blockY + 1
                    || box.maxZ > blockZ + 1) return false;
            xs.add(box.minX);
            xs.add(box.maxX);
            ys.add(box.minY);
            ys.add(box.maxY);
            zs.add(box.minZ);
            zs.add(box.maxZ);
        }
        Double[] x = xs.toArray(Double[]::new),
                y = ys.toArray(Double[]::new),
                z = zs.toArray(Double[]::new);
        for (int i = 1; i < x.length; i++)
            for (int j = 1; j < y.length; j++)
                for (int k = 1; k < z.length; k++) {
                    double cx = (x[i - 1] + x[i]) / 2,
                            cy = (y[j - 1] + y[j]) / 2,
                            cz = (z[k - 1] + z[k]) / 2;
                    if (boxes.stream()
                            .noneMatch(
                                    box ->
                                            cx >= box.minX
                                                    && cx <= box.maxX
                                                    && cy >= box.minY
                                                    && cy <= box.maxY
                                                    && cz >= box.minZ
                                                    && cz <= box.maxZ)) return false;
                }
        return true;
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }
}

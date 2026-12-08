package moddedmite.rustedironcore.internal.client.render;

import moddedmite.rustedironcore.api.model.BlockModelSelection;
import moddedmite.rustedironcore.api.model.JsonBlockModelManager;
import moddedmite.rustedironcore.api.model.JsonBlockModelRenderer;
import moddedmite.rustedironcore.api.model.JsonModelRenderType;
import moddedmite.rustedironcore.api.model.TerrainRenderLayer;
import moddedmite.rustedironcore.mixin.accessor.BlockAccessor;

import net.minecraft.Block;
import net.minecraft.RenderBlocks;
import net.minecraft.Tessellator;

import org.lwjgl.opengl.GL11;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.BooleanSupplier;

public final class TerrainSection implements AutoCloseable {

    private static TerrainBufferBuilderPack builders;
    private final Map<TerrainRenderLayer, TerrainMesh> meshes =
            new EnumMap<>(TerrainRenderLayer.class);
    private int x, y, z;

    public static void clearBuildBuffers() {
        builders = null;
        QuadSortState.clearScratch();
        RenderUploadBuffer.clear();
    }

    public void begin(int x, int y, int z) {
        this.close();
        if (builders == null) builders = new TerrainBufferBuilderPack();
        builders.clear();
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public void add(RenderBlocks renderer, Block block, int x, int y, int z) {
        int metadata = renderer.blockAccess.getBlockMetadata(x, y, z);
        var selections =
                JsonBlockModelManager.INSTANCE.getBlockModelSelections(
                        block, renderer.blockAccess, x, y, z, metadata);
        if (selections.stream().noneMatch(selection -> !selection.model().getElements().isEmpty()))
            return;
        int tint = block.colorMultiplier(renderer.blockAccess, x, y, z);
        float red = (tint >> 16 & 255) / 255.0F,
                green = (tint >> 8 & 255) / 255.0F,
                blue = (tint & 255) / 255.0F;
        for (BlockModelSelection selection : selections) {
            if (selection.model().getElements().isEmpty()) continue;
            JsonModelRenderType type = selection.model().getRenderType();
            TerrainRenderLayer layer =
                    type != null
                            ? type.getTerrainLayer()
                            : block.getRenderBlockPass() == 1
                              ? TerrainRenderLayer.TRANSLUCENT
                              : ((BlockAccessor) (Object) block).ric$isTreeLeaves()
                                ? TerrainRenderLayer.CUTOUT_MIPPED
                                : block.isOpaqueStandardFormCube(
                            renderer.blockAccess, x, y, z)
                                  ? TerrainRenderLayer.SOLID
                                  : TerrainRenderLayer.CUTOUT;
            TerrainBufferBuilder buffer = builders.begin(layer, this.x, this.y, this.z);
            try {
                JsonBlockModelRenderer.renderBlock(
                        buffer,
                        selection.model(),
                        selection.variant(),
                        renderer,
                        block,
                        x,
                        y,
                        z,
                        metadata,
                        red,
                        green,
                        blue);
            } finally {
                builders.end(layer);
            }
        }
    }

    /**
     * Native translucent geometry must share the same sorted section mesh as JSON glass; MITE's
     * water depth prepass would otherwise hide geometry behind it.
     */
    public boolean addNative(BooleanSupplier render) {
        Tessellator previous = Tessellator.instance;
        TerrainBufferBuilder buffer =
                builders.begin(TerrainRenderLayer.TRANSLUCENT, this.x, this.y, this.z);
        try {
            Tessellator.instance = buffer;
            return render.getAsBoolean();
        } finally {
            Tessellator.instance = previous;
            builders.end(TerrainRenderLayer.TRANSLUCENT);
        }
    }

    public void finish() {
        for (TerrainRenderLayer layer : TerrainRenderLayer.values()) {
            int[] vertices = builders.build(layer);
            if (vertices != null) this.meshes.put(layer, new TerrainMesh(vertices));
        }
        builders.clear();
    }

    public boolean isEmpty() {
        return this.meshes.isEmpty();
    }

    public void draw(TerrainRenderLayer layer, double cameraX, double cameraY, double cameraZ) {
        TerrainMesh mesh = this.meshes.get(layer);
        if (mesh == null) return;
        GL11.glPushMatrix();
        try {
            GL11.glTranslated(this.x - cameraX, this.y - cameraY, this.z - cameraZ);
            mesh.draw(
                    layer.isTranslucent(),
                    layer == TerrainRenderLayer.TRANSLUCENT,
                    cameraX - this.x,
                    cameraY - this.y,
                    cameraZ - this.z);
        } finally {
            GL11.glPopMatrix();
        }
    }

    @Override
    public void close() {
        this.meshes.values().forEach(TerrainMesh::close);
        this.meshes.clear();
    }
}

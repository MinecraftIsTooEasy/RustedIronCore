package moddedmite.rustedironcore.internal.client.render;

import moddedmite.rustedironcore.api.model.blockbench.BlockbenchAppearance;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchGeometryContext;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchModel;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchNode;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchPose;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchTexture;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchTextureResolver;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchVector;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchUvTransform;
import moddedmite.rustedironcore.internal.client.texture.TextureSamplingState;

import net.minecraft.Tessellator;
import net.minecraft.TessellatorMITE;
import net.minecraft.RenderingScheme;

import org.lwjgl.opengl.GL11;

import java.util.function.IntUnaryOperator;

/** Consecutive primitives only: texture, topology and lighting boundaries retain their original order. */
public final class BlockbenchRenderBatch implements AutoCloseable {

    private final Tessellator tessellator;
    private final BlockbenchTextureResolver textures;
    private final IntUnaryOperator tint;
    private final int color;
    private final int originalBrightness;
    private final boolean originalHasBrightness;
    private final boolean originalLighting;
    private BlockbenchTexture texture;
    private BlockbenchTextureResolver boundTextures;
    private Object textureKey;
    private BlockbenchUvTransform uvTransform;
    private int mode;
    private boolean shade;
    private boolean drawing;

    public BlockbenchRenderBatch(
            Tessellator tessellator, BlockbenchTextureResolver textures,
            IntUnaryOperator tint, int color) {
        this.tessellator = tessellator;
        this.textures = textures;
        this.tint = tint;
        this.color = color;
        this.originalBrightness = tessellator.brightness;
        this.originalHasBrightness = tessellator.hasBrightness;
        this.originalLighting = GL11.glIsEnabled(GL11.GL_LIGHTING);
    }

    public void append(
            BlockbenchModel model, BlockbenchPose pose, BlockbenchNode node,
            BlockbenchGeometryContext context, BlockbenchAppearance appearance, int packedLight) {
        append(model, pose, node, context, appearance, packedLight,
                this.textures, this.tint, this.color, 0, 0, 0);
    }

    public void append(
            BlockbenchModel model, BlockbenchPose pose, BlockbenchNode node,
            BlockbenchGeometryContext context, BlockbenchAppearance appearance, int packedLight,
            BlockbenchTextureResolver textures, IntUnaryOperator tint, int color,
            double x, double y, double z) {
        for (BlockbenchVertexData vertices : BlockbenchVertexData.forNode(model, pose, node, context)) {
            BlockbenchTexture texture = appearance.texture(node, model.textures().get(vertices.textureIndex));
            if (!textures.isVisible(texture)) continue;
            begin(vertices, texture, textures);
            int faceColor = vertices.tintIndex < 0 ? 0xFFFFFF : tint.applyAsInt(vertices.tintIndex);
            this.tessellator.setColorRGBA(
                    (faceColor >> 16 & 255) * (color >> 16 & 255) / 255,
                    (faceColor >> 8 & 255) * (color >> 8 & 255) / 255,
                    (faceColor & 255) * (color & 255) / 255, color >>> 24);
            this.tessellator.setBrightness(
                    Math.max(packedLight & 65535, vertices.emission)
                            | Math.max(packedLight >>> 16 & 65535, vertices.emission) << 16);
            if (this.uvTransform != null && this.tessellator.getClass() == TessellatorMITE.class
                    && RenderingScheme.current != 102) {
                putBulk(vertices, x, y, z);
            } else putVertices(vertices, texture, textures, x, y, z);
        }
    }

    private void begin(
            BlockbenchVertexData vertices, BlockbenchTexture texture, BlockbenchTextureResolver textures) {
        Object key = textures.textureKey(texture);
        if (this.drawing && (!key.equals(this.textureKey) || this.boundTextures != textures
                || this.mode != vertices.mode || this.shade != vertices.shade))
            flush();
        boolean bind = !this.drawing || this.texture != texture || this.boundTextures != textures;
        if (bind) {
            textures.bind(texture);
            this.uvTransform = textures.uvTransform(texture);
            this.texture = texture;
            this.boundTextures = textures;
        }
        if (!this.drawing) {
            this.textureKey = key;
            this.mode = vertices.mode;
            this.shade = vertices.shade;
            TextureSamplingState.apply();
            if (!this.shade) GL11.glDisable(GL11.GL_LIGHTING);
            this.tessellator.startDrawing(this.mode);
            this.drawing = true;
        }
    }

    private void putBulk(BlockbenchVertexData vertices, double x, double y, double z) {
        Tessellator target = this.tessellator;
        int[] uv = vertices.uv(this.uvTransform);
        target.hasTexture = target.hasNormals = true;
        int capacity = Math.min(target.rawBuffer.length, Tessellator.buffer_size_minus_32);
        int primitiveSize = this.mode == GL11.GL_TRIANGLES ? 3 : 4;
        for (int from = 0; from < vertices.normals.length;) {
            int count = Math.min(vertices.normals.length - from, (capacity - target.rawBufferIndex) / 8);
            count -= count % primitiveSize;
            if (count == 0) {
                target.draw();
                target.isDrawing = true;
                continue;
            }
            int index = target.rawBufferIndex;
            int[] buffer = target.rawBuffer;
            for (int vertex = from; vertex < from + count; vertex++, index += 8) {
                buffer[index] = Float.floatToRawIntBits((float) ((vertices.positions[vertex * 3] + x) + target.xOffset));
                buffer[index + 1] = Float.floatToRawIntBits((float) ((vertices.positions[vertex * 3 + 1] + y) + target.yOffset));
                buffer[index + 2] = Float.floatToRawIntBits((float) ((vertices.positions[vertex * 3 + 2] + z) + target.zOffset));
                buffer[index + 3] = uv[vertex * 2];
                buffer[index + 4] = uv[vertex * 2 + 1];
                buffer[index + 5] = target.color;
                buffer[index + 6] = vertices.normals[vertex];
                buffer[index + 7] = target.brightness;
            }
            target.rawBufferIndex = index;
            target.vertexCount += count;
            target.addedVertices += count;
            from += count;
        }
        int last = vertices.uv.length - 1;
        target.normal = vertices.normals[last];
        target.textureU = this.uvTransform.u(vertices.uv[last].x());
        target.textureV = this.uvTransform.v(vertices.uv[last].y());
    }

    private void putVertices(
            BlockbenchVertexData vertices, BlockbenchTexture texture, BlockbenchTextureResolver textures,
            double x, double y, double z) {
        this.tessellator.hasNormals = true;
        for (int i = 0; i < vertices.normals.length; i++) {
            this.tessellator.normal = vertices.normals[i];
            BlockbenchVector uv = textures.mapUv(texture, vertices.uv[i]);
            this.tessellator.addVertexWithUV(
                    vertices.positions[i * 3] + x, vertices.positions[i * 3 + 1] + y,
                    vertices.positions[i * 3 + 2] + z, uv.x(), uv.y());
        }
    }

    public void flush() {
        if (!this.drawing) return;
        try {
            this.tessellator.draw();
        } finally {
            this.drawing = false;
            this.tessellator.brightness = this.originalBrightness;
            this.tessellator.hasBrightness = this.originalHasBrightness;
            if (this.originalLighting) GL11.glEnable(GL11.GL_LIGHTING);
        }
    }

    @Override
    public void close() {
        flush();
    }
}

package moddedmite.rustedironcore.internal.client.render;

import moddedmite.rustedironcore.api.model.blockbench.BlockbenchGeometry;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchGeometryContext;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchModel;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchNode;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchPose;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchPrimitive;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchUvTransform;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchVector;

import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Pose-owned packed attributes; cache values never retain their weak pose key. Render thread only. */
public final class BlockbenchVertexData {

    private static final Map<BlockbenchPose, Map<String, List<BlockbenchVertexData>>> CACHE = new WeakHashMap<>();

    final int textureIndex, mode, tintIndex, emission;
    final boolean shade;
    final double[] positions;
    final BlockbenchVector[] uv;
    final int[] normals;
    private final int[] identityUv;
    private BlockbenchUvTransform lastTransform;
    private int[] transformedUv;

    private BlockbenchVertexData(List<? extends BlockbenchPrimitive> faces) {
        BlockbenchPrimitive first = faces.get(0);
        this.textureIndex = first.textureIndex();
        this.mode = first.vertices().size() == 3 ? GL11.GL_TRIANGLES : GL11.GL_QUADS;
        this.tintIndex = first.tintIndex();
        this.emission = first.lightEmission() << 4;
        this.shade = first.shade();
        int count = faces.size() * first.vertices().size();
        this.positions = new double[count * 3];
        this.uv = new BlockbenchVector[count];
        this.normals = new int[count];
        this.identityUv = new int[count * 2];
        int vertex = 0;
        for (BlockbenchPrimitive face : faces) {
            List<BlockbenchVector> normals = face.normals();
            for (int i = 0; i < face.vertices().size(); i++, vertex++) {
                BlockbenchVector position = face.vertices().get(i);
                this.positions[vertex * 3] = position.x();
                this.positions[vertex * 3 + 1] = position.y();
                this.positions[vertex * 3 + 2] = position.z();
                BlockbenchVector normal = normals.get(i);
                this.normals[vertex] = ((byte) ((float) normal.x() * 127) & 255)
                        | ((byte) ((float) normal.y() * 127) & 255) << 8
                        | ((byte) ((float) normal.z() * 127) & 255) << 16;
                BlockbenchVector uv = face.uv().get(i);
                this.uv[vertex] = uv;
                this.identityUv[vertex * 2] = Float.floatToRawIntBits((float) uv.x());
                this.identityUv[vertex * 2 + 1] = Float.floatToRawIntBits((float) uv.y());
            }
        }
    }

    public static List<BlockbenchVertexData> forNode(
            BlockbenchModel model, BlockbenchPose pose, BlockbenchNode node,
            BlockbenchGeometryContext context) {
        if (node.type().equals("cube") || node.type().equals("mesh")) {
            Map<String, List<BlockbenchVertexData>> nodes = CACHE.get(pose);
            if (nodes == null) {
                nodes = new HashMap<>();
                CACHE.put(pose, nodes);
            }
            List<BlockbenchVertexData> data = nodes.get(node.id());
            if (data == null) {
                data = pack(BlockbenchGeometry.bakeNode(model, pose, node, context));
                nodes.put(node.id(), data);
            }
            return data;
        }
        return pack(BlockbenchGeometry.bakeNode(model, pose, node, context));
    }

    private static List<BlockbenchVertexData> pack(List<? extends BlockbenchPrimitive> primitives) {
        List<BlockbenchVertexData> result = new ArrayList<>();
        for (int from = 0; from < primitives.size();) {
            BlockbenchPrimitive first = primitives.get(from);
            int to = from + 1;
            while (to < primitives.size() && compatible(first, primitives.get(to))) to++;
            result.add(new BlockbenchVertexData(primitives.subList(from, to)));
            from = to;
        }
        return List.copyOf(result);
    }

    private static boolean compatible(BlockbenchPrimitive first, BlockbenchPrimitive next) {
        return first.textureIndex() == next.textureIndex()
                && first.vertices().size() == next.vertices().size()
                && first.tintIndex() == next.tintIndex() && first.shade() == next.shade()
                && first.lightEmission() == next.lightEmission();
    }

    int[] uv(BlockbenchUvTransform transform) {
        if (transform.equals(BlockbenchUvTransform.IDENTITY)) return this.identityUv;
        if (!transform.equals(this.lastTransform)) {
            if (this.transformedUv == null) this.transformedUv = new int[this.identityUv.length];
            for (int i = 0; i < this.uv.length; i++) {
                this.transformedUv[i * 2] = Float.floatToRawIntBits((float) transform.u(this.uv[i].x()));
                this.transformedUv[i * 2 + 1] = Float.floatToRawIntBits((float) transform.v(this.uv[i].y()));
            }
            this.lastTransform = transform;
        }
        return this.transformedUv;
    }

    public static void clear() {
        CACHE.clear();
    }
}

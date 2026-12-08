package moddedmite.rustedironcore.api.model.blockbench;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Blockbench MeshFace ordering, triangulation, UVs and flat/smooth normals.
 */
public final class BlockbenchMesh {

    public static List<BlockbenchTriangle> bake(
            BlockbenchModel model, BlockbenchPose pose, BlockbenchNode node) {
        JsonObject mesh = node.source();
        Map<String, BlockbenchVector> vertices = new LinkedHashMap<>();
        for (var entry : mesh.getAsJsonObject("vertices").entrySet()) {
            var p = entry.getValue().getAsJsonArray();
            vertices.put(
                    entry.getKey(),
                    new BlockbenchVector(
                            p.get(0).getAsDouble(),
                            p.get(1).getAsDouble(),
                            p.get(2).getAsDouble()));
        }
        Map<String, BlockbenchVector> normalSums = new HashMap<>();
        Map<String, Integer> normalCounts = new HashMap<>();
        JsonObject faces = mesh.getAsJsonObject("faces");
        for (var entry : faces.entrySet()) {
            List<String> keys = keys(entry.getValue().getAsJsonObject());
            if (keys.size() < 3) continue;
            BlockbenchVector normal = normal(vertices, keys);
            for (String key : keys) {
                normalSums.merge(key, normal, BlockbenchVector::add);
                normalCounts.merge(key, 1, Integer::sum);
            }
        }
        boolean smooth = BlockbenchModelLoader.string(mesh, "shading", "flat").equals("smooth");
        Map<String, BlockbenchMatrix> skinning =
                BlockbenchSkinning.transforms(model, pose, node, vertices.keySet());
        List<BlockbenchTriangle> result = new ArrayList<>();
        BlockbenchMatrix matrix = pose.matrix(node.id());
        for (var entry : faces.entrySet()) {
            JsonObject face = entry.getValue().getAsJsonObject();
            List<String> keys = keys(face);
            if (keys.size() < 3 || !face.has("texture") || face.get("texture").isJsonNull())
                continue;
            if (keys.size() > 4)
                throw new IllegalArgumentException(
                        "Blockbench mesh faces support three or four vertices");
            BlockbenchVector flat = normal(vertices, keys);
            keys = sorted(vertices, keys);
            int texture =
                    BlockbenchGeometry.resolveTexture(model, face.get("texture").getAsString());
            BlockbenchTexture tex = model.textures().get(texture);
            for (int t = 1; t < keys.size() - 1; t++) {
                List<BlockbenchVector> positions = new ArrayList<>(),
                        uvs = new ArrayList<>(),
                        normals = new ArrayList<>();
                for (int index : new int[]{0, t, t + 1}) {
                    String key = keys.get(index);
                    BlockbenchMatrix skin = skinning.getOrDefault(key, BlockbenchMatrix.IDENTITY);
                    positions.add(
                            matrix.transform(skin.transform(vertices.get(key)).add(node.origin()))
                                    .multiply(1.0 / 16));
                    var uv = face.getAsJsonObject("uv").getAsJsonArray(key);
                    uvs.add(
                            new BlockbenchVector(
                                    uv.get(0).getAsDouble() / tex.uvWidth(),
                                    uv.get(1).getAsDouble() / tex.uvHeight(),
                                    0));
                    normals.add(
                            matrix.transformNormal(
                                    skin.transformDirection(
                                            smooth
                                                    ? normalSums
                                                    .get(key)
                                                    .multiply(1.0 / normalCounts.get(key))
                                                    : flat)));
                }
                result.add(new BlockbenchTriangle(node.id(), texture, positions, uvs, normals));
            }
        }
        return List.copyOf(result);
    }

    private static List<String> keys(JsonObject face) {
        List<String> keys = new ArrayList<>();
        for (JsonElement key : face.getAsJsonArray("vertices")) keys.add(key.getAsString());
        return keys;
    }

    private static BlockbenchVector normal(
            Map<String, BlockbenchVector> vertices, List<String> keys) {
        keys = sorted(vertices, keys);
        return vertices.get(keys.get(1))
                .subtract(vertices.get(keys.get(0)))
                .cross(vertices.get(keys.get(2)).subtract(vertices.get(keys.get(0))))
                .normalize();
    }

    private static List<String> sorted(Map<String, BlockbenchVector> vertices, List<String> keys) {
        if (keys.size() < 4) return keys;
        BlockbenchVector a = vertices.get(keys.get(0)),
                b = vertices.get(keys.get(1)),
                c = vertices.get(keys.get(2)),
                d = vertices.get(keys.get(3));
        if (opposite(b, c, a, d))
            return List.of(keys.get(2), keys.get(0), keys.get(1), keys.get(3));
        if (opposite(a, b, c, d))
            return List.of(keys.get(0), keys.get(2), keys.get(1), keys.get(3));
        return keys;
    }

    private static boolean opposite(
            BlockbenchVector a, BlockbenchVector b, BlockbenchVector top, BlockbenchVector check) {
        BlockbenchVector line = b.subtract(a);
        double length = line.dot(line);
        BlockbenchVector closest =
                length == 0 ? a : a.add(line.multiply(top.subtract(a).dot(line) / length));
        return closest.subtract(top).dot(check.subtract(b)) > 0;
    }
}

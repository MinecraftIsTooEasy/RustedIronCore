package moddedmite.rustedironcore.api.model.blockbench;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import moddedmite.rustedironcore.api.model.JsonModelDirection;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * CPU geometry queries. Emitted primitive vertices use block units; poses remain in pixels.
 */
public final class BlockbenchGeometry {

    /**
     * Bakes visible built-in geometry with the default camera/image context; does not draw it.
     */
    public static List<BlockbenchPrimitive> bake(BlockbenchModel model, BlockbenchPose pose) {
        return bake(model, pose, BlockbenchGeometryContext.DEFAULT);
    }

    /**
     * Bakes with camera/image inputs required by billboards and texture-derived geometry.
     */
    public static List<BlockbenchPrimitive> bake(
            BlockbenchModel model, BlockbenchPose pose, BlockbenchGeometryContext context) {
        List<BlockbenchPrimitive> result = new ArrayList<>();
        for (BlockbenchNode node : model.nodes().values()) {
            if (!pose.isVisible(node.id())
                    || node.type().equals("group")
                    || node.type().equals("locator")
                    || node.type().equals("null_object")
                    || node.type().equals("armature")
                    || node.type().equals("armature_bone")
                    || node.type().equals("bounding_box")
                    || node.isInteraction()) continue;
            result.addAll(bakeNode(model, pose, node, context));
        }
        return List.copyOf(result);
    }

    public static List<? extends BlockbenchPrimitive> bakeNode(
            BlockbenchModel model,
            BlockbenchPose pose,
            BlockbenchNode node,
            BlockbenchGeometryContext context) {
        return switch (node.type()) {
            case "cube" -> pose.cachedGeometry(node, () -> bakeCube(model, pose, node));
            case "mesh" -> pose.cachedGeometry(node, () -> BlockbenchMesh.bake(model, pose, node));
            case "billboard" -> BlockbenchBillboard.bake(model, pose, node, context);
            case "texture_mesh", "generated_item_mesh" ->
                    BlockbenchTextureMesh.bake(model, pose, node, context.images());
            case "spline", "spline_mesh" -> BlockbenchSpline.bake(model, pose, node);
            default -> throw new IllegalArgumentException(
                    "Use a node renderer for Blockbench node type: " + node.type());
        };
    }

    static List<BlockbenchPrimitive> transformBindGeometry(
            BlockbenchModel model,
            BlockbenchPose pose,
            BlockbenchNode node,
            List<? extends BlockbenchPrimitive> baked) {
        if (pose == model.bindPose()) return List.copyOf(baked);
        double[] values =
                pose.matrix(node.id())
                        .multiply(model.bindPose().matrix(node.id()).inverse())
                        .values();
        for (int i = 12; i < 15; i++) values[i] /= 16;
        BlockbenchMatrix transform = BlockbenchMatrix.of(values);
        List<BlockbenchPrimitive> result = new ArrayList<>();
        for (BlockbenchPrimitive primitive : baked) {
            List<BlockbenchVector> vertices =
                    primitive.vertices().stream().map(transform::transform).toList();
            if (primitive instanceof BlockbenchQuad quad)
                result.add(
                        new BlockbenchQuad(
                                quad.nodeId(),
                                quad.textureIndex(),
                                vertices,
                                quad.uv(),
                                transform.transformNormal(quad.normal()),
                                quad.tintIndex(),
                                quad.shade(),
                                quad.lightEmission()));
            else
                result.add(
                        new BlockbenchTriangle(
                                primitive.nodeId(),
                                primitive.textureIndex(),
                                vertices,
                                primitive.uv(),
                                primitive.normals().stream()
                                        .map(transform::transformNormal)
                                        .toList()));
        }
        return List.copyOf(result);
    }

    /**
     * Block-local bounds, with parent animation retained. Supply null to request every function.
     */
    public static List<BlockbenchBoundingBox> boundingBoxes(
            BlockbenchModel model, BlockbenchPose pose, String function) {
        List<BlockbenchBoundingBox> boxes = new ArrayList<>();
        for (BlockbenchNode node : model.nodes().values()) {
            if (!node.type().equals("bounding_box") || !pose.isVisible(node.id())) continue;
            Set<String> functions = new HashSet<>();
            if (node.source().has("function"))
                for (var value : node.source().getAsJsonArray("function"))
                    functions.add(value.getAsString());
            if (function != null && !functions.contains(function)) continue;
            BlockbenchVector
                    from =
                    BlockbenchModelLoader.vector(
                                    node.source(), "from", BlockbenchVector.ZERO)
                            .multiply(1.0 / 16),
                    to =
                            BlockbenchModelLoader.vector(node.source(), "to", BlockbenchVector.ZERO)
                                    .multiply(1.0 / 16);
            double[] matrix = pose.matrix(node.id()).values();
            for (int i = 12; i < 15; i++) matrix[i] /= 16;
            boxes.add(
                    new BlockbenchBoundingBox(
                            node.id(), from, to, functions, BlockbenchMatrix.of(matrix)));
        }
        return List.copyOf(boxes);
    }

    public static List<BlockbenchQuad> bakeCube(
            BlockbenchModel model, BlockbenchPose pose, BlockbenchNode node) {
        // CubePreviewController keeps its geometry/UV buffers separate from Object3D transforms.
        List<? extends BlockbenchPrimitive> local = model.cachedGeometry(
                node.id(), node.source(), () -> bakeCubeGeometry(model, node));
        BlockbenchMatrix matrix = pose.matrix(node.id());
        List<BlockbenchQuad> result = new ArrayList<>(local.size());
        for (BlockbenchPrimitive primitive : local) {
            BlockbenchQuad quad = (BlockbenchQuad) primitive;
            List<BlockbenchVector> vertices = quad.vertices().stream()
                    .map(point -> matrix.transform(point).multiply(1.0 / 16)).toList();
            BlockbenchVector normal = vertices.get(1).subtract(vertices.get(0))
                    .cross(vertices.get(2).subtract(vertices.get(0)));
            if (normal.length() == 0) continue;
            result.add(new BlockbenchQuad(
                    quad.nodeId(), quad.textureIndex(), vertices, quad.uv(), normal.normalize(),
                    quad.tintIndex(), quad.shade(), quad.lightEmission()));
        }
        return result;
    }

    private static List<BlockbenchQuad> bakeCubeGeometry(BlockbenchModel model, BlockbenchNode node) {
        JsonObject cube = node.source();
        BlockbenchVector from = BlockbenchModelLoader.vector(cube, "from", BlockbenchVector.ZERO),
                to = BlockbenchModelLoader.vector(cube, "to", BlockbenchVector.ZERO);
        double inflate = cube.has("inflate") ? cube.get("inflate").getAsDouble() : 0;
        BlockbenchVector half = to.add(from.multiply(-1)).multiply(0.5), center = from.add(half);
        BlockbenchVector stretch =
                BlockbenchModelLoader.vector(cube, "stretch", BlockbenchVector.ONE);
        BlockbenchVector size = half.add(BlockbenchVector.ONE.multiply(inflate)).multiply(stretch);
        from = center.add(size.multiply(-1));
        to = center.add(size);
        boolean shade = !cube.has("shade") || cube.get("shade").getAsBoolean();
        int emission = cube.has("light_emission") ? cube.get("light_emission").getAsInt() : 0;
        if (emission < 0 || emission > 15)
            throw new IllegalArgumentException("Invalid cube light_emission");
        boolean box = cube.has("box_uv") && cube.get("box_uv").getAsBoolean();
        JsonObject faces = cube.has("faces") ? cube.getAsJsonObject("faces") : new JsonObject();
        List<BlockbenchQuad> quads = new ArrayList<>();
        for (JsonModelDirection direction : JsonModelDirection.values()) {
            String name = direction.name().toLowerCase(Locale.ROOT);
            if (!faces.has(name)) continue;
            JsonObject face = faces.getAsJsonObject(name);
            if (!face.has("texture") || face.get("texture").isJsonNull()) continue;
            int texture = resolveTexture(model, face.get("texture").getAsString());
            BlockbenchTexture tex = model.textures().get(texture);
            JsonArray uv = box ? boxUv(cube, direction) : face.getAsJsonArray("uv");
            if (uv == null || uv.size() != 4)
                throw new IllegalArgumentException(
                        "Missing cube face UV: " + node.id() + "/" + name);
            List<BlockbenchVector> vertices =
                    vertices(from, to, direction);
            BlockbenchVector a = vertices.get(1).add(vertices.get(0).multiply(-1)),
                    b = vertices.get(2).add(vertices.get(0).multiply(-1));
            BlockbenchVector normal =
                    new BlockbenchVector(
                            a.y() * b.z() - a.z() * b.y(),
                            a.z() * b.x() - a.x() * b.z(),
                            a.x() * b.y() - a.y() * b.x());
            double length =
                    Math.sqrt(
                            normal.x() * normal.x()
                                    + normal.y() * normal.y()
                                    + normal.z() * normal.z());
            if (length == 0) continue;
            normal = normal.multiply(1 / length);
            int rotation = face.has("rotation") ? face.get("rotation").getAsInt() : 0;
            if (rotation % 90 != 0)
                throw new IllegalArgumentException(
                        "Cube face UV rotation must be a multiple of 90");
            List<BlockbenchVector> coords = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                int corner = Math.floorMod(i + rotation / 90, 4);
                double u = uv.get(corner < 2 ? 0 : 2).getAsDouble() / tex.uvWidth();
                double v =
                        uv.get(corner == 0 || corner == 3 ? 1 : 3).getAsDouble() / tex.uvHeight();
                coords.add(new BlockbenchVector(u, v, 0));
            }
            int tint =
                    face.has("tint")
                            ? face.get("tint").getAsInt()
                            : face.has("tintindex") ? face.get("tintindex").getAsInt() : -1;
            quads.add(
                    new BlockbenchQuad(
                            node.id(), texture, vertices, coords, normal, tint, shade, emission));
        }
        return quads;
    }

    static int resolveTexture(BlockbenchModel model, String reference) {
        for (BlockbenchTexture texture : model.textures())
            if (texture.uuid().equals(reference)) return texture.index();
        try {
            int index = Integer.parseInt(reference);
            if (index >= 0 && index < model.textures().size()) return index;
        } catch (NumberFormatException ignored) {
        }
        throw new IllegalArgumentException("Unknown cube face texture: " + reference);
    }

    private static JsonArray boxUv(JsonObject cube, JsonModelDirection direction) {
        BlockbenchVector from = BlockbenchModelLoader.vector(cube, "from", BlockbenchVector.ZERO),
                to = BlockbenchModelLoader.vector(cube, "to", BlockbenchVector.ZERO);
        double w = Math.floor(to.x() - from.x() + 1E-7),
                h = Math.floor(to.y() - from.y() + 1E-7),
                d = Math.floor(to.z() - from.z() + 1E-7);
        boolean mirror = cube.has("mirror_uv") && cube.get("mirror_uv").getAsBoolean();
        if (mirror && direction == JsonModelDirection.EAST) direction = JsonModelDirection.WEST;
        else if (mirror && direction == JsonModelDirection.WEST)
            direction = JsonModelDirection.EAST;
        JsonArray offset = cube.getAsJsonArray("uv_offset");
        double u = offset == null ? 0 : offset.get(0).getAsDouble(),
                v = offset == null ? 0 : offset.get(1).getAsDouble();
        double[] bounds =
                switch (direction) {
                    case NORTH -> new double[]{u + d, v + d, u + d + w, v + d + h};
                    case SOUTH -> new double[]{u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h};
                    case WEST -> new double[]{u + d + w, v + d, u + 2 * d + w, v + d + h};
                    case EAST -> new double[]{u, v + d, u + d, v + d + h};
                    case UP -> new double[]{u + d + w, v + d, u + d, v};
                    case DOWN -> new double[]{u + d + 2 * w, v, u + d + w, v + d};
                };
        if (mirror) {
            double swap = bounds[0];
            bounds[0] = bounds[2];
            bounds[2] = swap;
        }
        for (int axis = 0; axis < 2; axis++) {
            double margin = bounds[axis] > bounds[axis + 2] ? -1.0 / 64 : 1.0 / 64;
            bounds[axis] += margin;
            bounds[axis + 2] -= margin;
        }
        JsonArray uv = new JsonArray();
        for (double value : bounds) uv.add(new JsonPrimitive(value));
        return uv;
    }

    private static List<BlockbenchVector> vertices(
            BlockbenchVector f, BlockbenchVector t, JsonModelDirection direction) {
        double x = f.x(), y = f.y(), z = f.z(), X = t.x(), Y = t.y(), Z = t.z();
        double[][] vertices =
                switch (direction) {
                    case DOWN -> new double[][]{{x, y, Z}, {x, y, z}, {X, y, z}, {X, y, Z}};
                    case UP -> new double[][]{{x, Y, z}, {x, Y, Z}, {X, Y, Z}, {X, Y, z}};
                    case NORTH -> new double[][]{{X, Y, z}, {X, y, z}, {x, y, z}, {x, Y, z}};
                    case SOUTH -> new double[][]{{x, Y, Z}, {x, y, Z}, {X, y, Z}, {X, Y, Z}};
                    case WEST -> new double[][]{{x, Y, z}, {x, y, z}, {x, y, Z}, {x, Y, Z}};
                    case EAST -> new double[][]{{X, Y, Z}, {X, y, Z}, {X, y, z}, {X, Y, z}};
                };
        List<BlockbenchVector> result = new ArrayList<>();
        for (double[] p : vertices) result.add(new BlockbenchVector(p[0], p[1], p[2]));
        return result;
    }
}

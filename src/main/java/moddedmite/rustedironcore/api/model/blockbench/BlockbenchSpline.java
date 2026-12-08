package moddedmite.rustedironcore.api.model.blockbench;

import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * SplineMesh.getBezierPath/getTubeGeo: cubic curves, transported frames, seams and native UV modes.
 */
public final class BlockbenchSpline {

    public static List<? extends BlockbenchPrimitive> bake(
            BlockbenchModel model, BlockbenchPose pose, BlockbenchNode node) {
        var baked =
                model.cachedGeometry(
                        node.id(), node, () -> bakeUncached(model, model.bindPose(), node));
        return BlockbenchGeometry.transformBindGeometry(model, pose, node, baked);
    }

    private static List<BlockbenchTriangle> bakeUncached(
            BlockbenchModel model, BlockbenchPose pose, BlockbenchNode node) {
        JsonObject data = node.source();
        if (!BlockbenchModelLoader.string(
                        data,
                        "render_mode",
                        data.has("render_mesh") && !data.get("render_mesh").getAsBoolean()
                                ? "path"
                                : "mesh")
                .equals("mesh")) return List.of();
        if (!data.has("texture")
                || data.get("texture").isJsonNull()
                || data.get("texture").getAsString().equals("false")) return List.of();
        int texture = BlockbenchGeometry.resolveTexture(model, data.get("texture").getAsString());
        int radial = number(data, "radial_resolution", 6),
                tubular = number(data, "tubular_resolution", 12);
        double radius = decimal(data, "radius_multiplier", 1);
        if (data.has("resolution")) {
            radial = data.getAsJsonArray("resolution").get(0).getAsInt();
            tubular = data.getAsJsonArray("resolution").get(1).getAsInt();
            if (data.getAsJsonArray("resolution").size() > 2)
                radius = data.getAsJsonArray("resolution").get(2).getAsDouble();
        }
        if (radial < 3 || tubular < 1 || radius < 0)
            throw new IllegalArgumentException("Invalid spline resolution/radius: " + node.id());
        String mode = BlockbenchModelLoader.string(data, "uv_mode", "length_accurate");
        if (!List.of("length_accurate", "uniform", "per_segment").contains(mode))
            throw new IllegalArgumentException("Unknown spline UV mode: " + mode);
        Path path = path(data, tubular, mode.equals("per_segment"));
        if (path.points.size() < 2) return List.of();
        boolean smooth = BlockbenchModelLoader.string(data, "shading", "flat").equals("smooth");
        if (data.has("render_options"))
            smooth =
                    data.getAsJsonObject("render_options").has("shade_smooth")
                            && data.getAsJsonObject("render_options")
                            .get("shade_smooth")
                            .getAsBoolean();
        List<BlockbenchVector> vertices = new ArrayList<>(),
                normals = new ArrayList<>(),
                uvs = new ArrayList<>();
        for (int ring = 0; ring < path.points.size(); ring++) {
            Point point = path.points.get(ring);
            BlockbenchVector binormal = point.tangent.cross(point.normal).normalize();
            for (int edge = 0; edge <= radial; edge++) {
                double angle = (double) edge / radial * Math.PI * 2,
                        cos = -Math.cos(angle),
                        sin = Math.sin(angle);
                vertices.add(
                        point.position
                                .add(point.normal.multiply(cos * radius * point.size))
                                .add(binormal.multiply(sin * radius * point.size)));
                normals.add(point.normal.multiply(cos).add(binormal.multiply(sin)).normalize());
                double u =
                        switch (mode) {
                            case "length_accurate" -> path.length == 0 ? 0 : path.distances.get(ring) / path.length;
                            case "uniform" -> (double) ring / (path.points.size() - 1);
                            default -> (double) (ring % (tubular + 1)) / tubular;
                        };
                // THREE texture V starts at the bottom; RIC image V starts at the top.
                uvs.add(new BlockbenchVector(u, 1 - (double) edge / radial, 0));
            }
        }
        List<BlockbenchTriangle> result = new ArrayList<>();
        for (int ring = 1; ring < path.points.size(); ring++) {
            if (!path.points.get(ring).connect) continue;
            for (int edge = 1; edge <= radial; edge++) {
                int a = (radial + 1) * (ring - 1) + edge - 1,
                        b = (radial + 1) * ring + edge - 1,
                        c = b + 1,
                        d = a + 1;
                BlockbenchVector flat =
                        vertices.get(b)
                                .subtract(vertices.get(a))
                                .cross(vertices.get(c).subtract(vertices.get(a)))
                                .normalize();
                for (int[] triangle : List.of(new int[]{a, b, c}, new int[]{a, c, d})) {
                    List<BlockbenchVector> v = new ArrayList<>(),
                            n = new ArrayList<>(),
                            uv = new ArrayList<>();
                    for (int index : triangle) {
                        v.add(
                                pose.matrix(node.id())
                                        .transform(vertices.get(index).add(node.origin()))
                                        .multiply(1.0 / 16));
                        n.add(
                                pose.matrix(node.id())
                                        .transformNormal(smooth ? normals.get(index) : flat));
                        uv.add(uvs.get(index));
                    }
                    result.add(new BlockbenchTriangle(node.id(), texture, v, uv, n));
                }
            }
        }
        return List.copyOf(result);
    }

    /**
     * Actual sampled path, also exposed for path-only spline consumers; editor guides are not
     * geometry.
     */
    public static List<BlockbenchVector> samplePath(BlockbenchNode node) {
        return path(node.source(), number(node.source(), "tubular_resolution", 12), false)
                .points
                .stream()
                .map(p -> p.position)
                .toList();
    }

    private static Path path(JsonObject data, int segments, boolean keepDoubles) {
        Map<String, BlockbenchVector> vertices = new LinkedHashMap<>();
        if (!data.has("vertices") || !data.has("handles") || !data.has("curves"))
            return new Path(List.of(), List.of(), 0);
        for (var entry : data.getAsJsonObject("vertices").entrySet()) {
            var v = entry.getValue().getAsJsonArray();
            vertices.put(
                    entry.getKey(),
                    new BlockbenchVector(
                            v.get(0).getAsDouble(),
                            v.get(1).getAsDouble(),
                            v.get(2).getAsDouble()));
        }
        Map<String, Handle> handles = new LinkedHashMap<>();
        for (var entry : data.getAsJsonObject("handles").entrySet()) {
            JsonObject h = entry.getValue().getAsJsonObject();
            handles.put(
                    entry.getKey(),
                    new Handle(
                            text(h, "joint"),
                            text(h, "control1"),
                            text(h, "control2"),
                            decimal(h, "tilt", 0),
                            decimal(h, "size", 1)));
        }
        List<Point> points = new ArrayList<>();
        String previousCurve = null;
        BlockbenchVector previousTangent = null, previousNormal = null;
        Handle previousEnd = null;
        boolean connect = true;
        for (var entry : data.getAsJsonObject("curves").entrySet()) {
            JsonObject c = entry.getValue().getAsJsonObject();
            Handle start = handle(c, "start_handle", "start", handles),
                    end = handle(c, "end_handle", "end", handles);
            if (previousEnd != null) connect = previousEnd.joint.equals(start.joint);
            BlockbenchVector
                    p0 = vertex(vertices, BlockbenchModelLoader.string(c, "start", start.joint)),
                    p1 =
                            vertex(
                                    vertices,
                                    BlockbenchModelLoader.string(c, "start_ctrl", start.control2)),
                    p2 =
                            vertex(
                                    vertices,
                                    BlockbenchModelLoader.string(c, "end_ctrl", end.control1)),
                    p3 = vertex(vertices, BlockbenchModelLoader.string(c, "end", end.joint));
            for (int step = 0; step <= segments; step++) {
                double t = (double) step / segments,
                        tilt = start.tilt + (end.tilt - start.tilt) * t,
                        size = start.size + (end.size - start.size) * t;
                BlockbenchVector tangent = tangent(t, p0, p1, p2, p3),
                        normal = normal(tangent, previousNormal);
                if (previousCurve != null && !previousCurve.equals(entry.getKey()) && connect) {
                    tangent = tangent.add(previousTangent).multiply(0.5).normalize();
                    normal = normal.add(previousNormal).multiply(0.5).normalize();
                    Point old = points.get(points.size() - 1);
                    points.set(
                            points.size() - 1,
                            new Point(
                                    old.position,
                                    tangent,
                                    rotate(normal, tangent, tilt),
                                    old.size,
                                    old.connect));
                    previousTangent = tangent;
                    previousNormal = normal;
                    previousCurve = entry.getKey();
                    if (!keepDoubles) continue;
                }
                points.add(
                        new Point(
                                cubic(t, p0, p1, p2, p3),
                                tangent,
                                rotate(normal, tangent, tilt),
                                size,
                                step == 0 ? connect : true));
                previousTangent = tangent;
                previousNormal = normal;
                previousCurve = entry.getKey();
            }
            previousEnd = end;
        }
        if (!points.isEmpty()
                && data.has("cyclic")
                && data.get("cyclic").getAsBoolean()
                && connect) {
            Handle first = handles.values().iterator().next(),
                    last = new ArrayList<>(handles.values()).get(handles.size() - 1);
            BlockbenchVector firstNormal = points.get(0).normal,
                    lastNormal = points.get(points.size() - 1).normal;
            BlockbenchVector p0 = vertex(vertices, last.joint),
                    p1 = vertex(vertices, last.control2),
                    p2 = vertex(vertices, first.control1),
                    p3 = vertex(vertices, first.joint);
            for (int step = 0; step <= segments; step++) {
                double t = (double) step / segments,
                        tilt = last.tilt + (first.tilt - last.tilt) * t,
                        size = last.size + (first.size - last.size) * t;
                BlockbenchVector tangent = tangent(t, p0, p1, p2, p3),
                        normal = normal(tangent, lastNormal.lerp(firstNormal, t).normalize());
                BlockbenchVector position = cubic(t, p0, p1, p2, p3);
                if (step == 0) {
                    tangent = tangent.add(previousTangent).multiply(0.5).normalize();
                    normal = normal.add(previousNormal).multiply(0.5).normalize();
                    Point old = points.get(points.size() - 1);
                    points.set(
                            points.size() - 1,
                            new Point(
                                    old.position,
                                    tangent,
                                    rotate(normal, tangent, tilt),
                                    old.size,
                                    old.connect));
                    if (keepDoubles)
                        points.add(
                                new Point(
                                        position,
                                        tangent,
                                        rotate(normal, tangent, tilt),
                                        size,
                                        true));
                } else if (step == segments) {
                    tangent = points.get(0).tangent.add(tangent).multiply(0.5).normalize();
                    normal = firstNormal.add(normal).multiply(0.5).normalize();
                    Point old = points.get(0);
                    points.set(0, new Point(old.position, tangent, normal, old.size, old.connect));
                    points.add(new Point(position, tangent, normal, size, true));
                } else points.add(new Point(position, tangent, normal, size, true));
            }
        }
        List<Double> distances = new ArrayList<>();
        double length = 0;
        for (int i = 0; i < points.size(); i++) {
            if (i > 0)
                length += points.get(i).position.subtract(points.get(i - 1).position).length();
            distances.add(length);
        }
        return new Path(points, distances, length);
    }

    private static Handle handle(
            JsonObject curve, String handleKey, String vertexKey, Map<String, Handle> handles) {
        if (curve.has(handleKey) && handles.containsKey(curve.get(handleKey).getAsString()))
            return handles.get(curve.get(handleKey).getAsString());
        String key = text(curve, vertexKey);
        return handles.values().stream()
                .filter(
                        h ->
                                h.joint.equals(key)
                                        || h.control1.equals(key)
                                        || h.control2.equals(key))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Missing spline handle: " + key));
    }

    private static BlockbenchVector vertex(Map<String, BlockbenchVector> vertices, String key) {
        BlockbenchVector result = vertices.get(key);
        if (result == null) throw new IllegalArgumentException("Missing spline vertex: " + key);
        return result;
    }

    private static BlockbenchVector normal(BlockbenchVector tangent, BlockbenchVector up) {
        if (up == null)
            up = tangent.y() == 1 ? new BlockbenchVector(1, 0, 0) : new BlockbenchVector(0, 1, 0);
        return tangent.cross(up).normalize().cross(tangent).normalize();
    }

    private static BlockbenchVector rotate(
            BlockbenchVector v, BlockbenchVector axis, double degrees) {
        double angle = Math.toRadians(degrees), sin = Math.sin(angle), cos = Math.cos(angle);
        return v.multiply(cos)
                .add(axis.cross(v).multiply(sin))
                .add(axis.multiply(axis.dot(v) * (1 - cos)));
    }

    private static BlockbenchVector cubic(
            double t,
            BlockbenchVector a,
            BlockbenchVector b,
            BlockbenchVector c,
            BlockbenchVector d) {
        double u = 1 - t;
        return a.multiply(u * u * u)
                .add(b.multiply(3 * t * u * u))
                .add(c.multiply(3 * t * t * u))
                .add(d.multiply(t * t * t));
    }

    private static BlockbenchVector tangent(
            double t,
            BlockbenchVector a,
            BlockbenchVector b,
            BlockbenchVector c,
            BlockbenchVector d) {
        double u = 1 - t;
        return b.subtract(a)
                .multiply(3 * u * u)
                .add(c.subtract(b).multiply(6 * t * u))
                .add(d.subtract(c).multiply(3 * t * t))
                .normalize();
    }

    private static int number(JsonObject o, String key, int fallback) {
        return o.has(key) ? o.get(key).getAsInt() : fallback;
    }

    private static double decimal(JsonObject o, String key, double fallback) {
        return o.has(key) ? o.get(key).getAsDouble() : fallback;
    }

    private static String text(JsonObject o, String key) {
        return BlockbenchModelLoader.string(o, key, "");
    }

    private record Handle(
            String joint, String control1, String control2, double tilt, double size) {
    }

    private record Point(
            BlockbenchVector position,
            BlockbenchVector tangent,
            BlockbenchVector normal,
            double size,
            boolean connect) {
    }

    private record Path(List<Point> points, List<Double> distances, double length) {
    }
}

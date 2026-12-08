package moddedmite.rustedironcore.api.model.blockbench;

import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Billboard.preview_controller geometry, UVs and Object3D.lookAt/camera orientation modes.
 */
public final class BlockbenchBillboard {

    public static List<BlockbenchQuad> bake(
            BlockbenchModel model,
            BlockbenchPose pose,
            BlockbenchNode node,
            BlockbenchGeometryContext context) {
        JsonObject data = node.source();
        if (!data.has("faces") || !data.getAsJsonObject("faces").has("front")) return List.of();
        JsonObject face = data.getAsJsonObject("faces").getAsJsonObject("front");
        if (!face.has("texture")
                || face.get("texture").isJsonNull()
                || face.get("texture").getAsString().equals("false")) return List.of();
        int index = BlockbenchGeometry.resolveTexture(model, face.get("texture").getAsString());
        BlockbenchTexture texture = model.textures().get(index);
        double width = component(data, "size", 0, 2), height = component(data, "size", 1, 2);
        double ox = component(data, "offset", 0, 0), oy = component(data, "offset", 1, 0);
        BlockbenchVector position = pose.objectMatrix(node).transform(BlockbenchVector.ZERO);
        String mode = BlockbenchModelLoader.string(data, "facing_mode", "lookat");
        BlockbenchQuaternion orientation;
        if (mode.equals("rotate")) orientation = context.cameraRotation();
        else if (mode.equals("rotate_y")) {
            // THREE.Euler.setFromRotationMatrix(order=YXZ): retain yaw, clear pitch and roll.
            BlockbenchQuaternion worldCamera =
                    context.worldRotation().multiply(context.cameraRotation());
            double[] m =
                    BlockbenchMatrix.transform(
                                    BlockbenchVector.ZERO,
                                    BlockbenchVector.ZERO,
                                    worldCamera,
                                    BlockbenchVector.ONE)
                            .values();
            double yaw =
                    Math.abs(m[9]) < 0.9999999 ? Math.atan2(m[8], m[10]) : Math.atan2(-m[2], m[0]);
            orientation =
                    context.worldRotation()
                            .inverse()
                            .multiply(
                                    BlockbenchQuaternion.fromEuler(
                                            new BlockbenchVector(0, Math.toDegrees(yaw), 0)));
        } else {
            BlockbenchVector target = context.cameraPosition();
            BlockbenchVector up =
                    context.worldRotation().inverse().transform(new BlockbenchVector(0, 1, 0));
            if (mode.equals("lookat_y")) {
                BlockbenchVector delta = target.subtract(position);
                target = position.add(delta.subtract(up.multiply(delta.dot(up))));
            } else if (!mode.equals("lookat"))
                throw new IllegalArgumentException("Unknown billboard facing mode: " + mode);
            BlockbenchVector z = target.subtract(position).normalize();
            if (z.length() == 0) z = new BlockbenchVector(0, 0, 1);
            BlockbenchVector x = up.cross(z);
            if (x.length() == 0) {
                // Matrix4.lookAt perturbs parallel forward/up by its native 0.0001 constant.
                z =
                        z.add(
                                        Math.abs(up.z()) == 1
                                                ? new BlockbenchVector(0.0001, 0, 0)
                                                : new BlockbenchVector(0, 0, 0.0001))
                                .normalize();
                x = up.cross(z);
            }
            x = x.normalize();
            BlockbenchVector y = z.cross(x);
            orientation =
                    BlockbenchMatrix.of(
                                    new double[]{
                                            x.x(), x.y(), x.z(), 0, y.x(), y.y(), y.z(), 0, z.x(),
                                            z.y(), z.z(), 0, 0, 0, 0, 1
                                    })
                            .rotation();
        }
        double[] posed = pose.matrix(node.id()).values();
        BlockbenchVector scale =
                new BlockbenchVector(
                        new BlockbenchVector(posed[0], posed[1], posed[2]).length(),
                        new BlockbenchVector(posed[4], posed[5], posed[6]).length(),
                        new BlockbenchVector(posed[8], posed[9], posed[10]).length());
        BlockbenchMatrix matrix =
                BlockbenchMatrix.transform(BlockbenchVector.ZERO, position, orientation, scale);
        List<BlockbenchVector> vertices =
                List.of(
                                new BlockbenchVector(ox - width / 2, oy + height / 2, 0),
                                new BlockbenchVector(ox - width / 2, oy - height / 2, 0),
                                new BlockbenchVector(ox + width / 2, oy - height / 2, 0),
                                new BlockbenchVector(ox + width / 2, oy + height / 2, 0))
                        .stream()
                        .map(p -> matrix.transform(p).multiply(1.0 / 16))
                        .toList();
        int rotation = face.has("rotation") ? face.get("rotation").getAsInt() : 0;
        if (rotation % 90 != 0)
            throw new IllegalArgumentException("Billboard UV rotation must be a multiple of 90");
        double u0 = component(face, "uv", 0, 0) / texture.uvWidth(),
                v0 = component(face, "uv", 1, 0) / texture.uvHeight();
        double u1 = component(face, "uv", 2, texture.uvWidth()) / texture.uvWidth(),
                v1 = component(face, "uv", 3, texture.uvHeight()) / texture.uvHeight();
        List<BlockbenchVector> corners =
                List.of(
                        new BlockbenchVector(u0, v0, 0),
                        new BlockbenchVector(u0, v1, 0),
                        new BlockbenchVector(u1, v1, 0),
                        new BlockbenchVector(u1, v0, 0));
        List<BlockbenchVector> uv = new ArrayList<>();
        for (int i = 0; i < 4; i++) uv.add(corners.get(Math.floorMod(i + rotation / 90, 4)));
        return List.of(
                new BlockbenchQuad(
                        node.id(),
                        index,
                        vertices,
                        uv,
                        orientation.transform(new BlockbenchVector(0, 0, 1)),
                        -1,
                        true,
                        0));
    }

    private static double component(JsonObject data, String field, int index, double fallback) {
        return data.has(field) ? data.getAsJsonArray(field).get(index).getAsDouble() : fallback;
    }
}

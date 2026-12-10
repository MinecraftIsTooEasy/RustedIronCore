package moddedmite.rustedironcore.api.model.blockbench;

import moddedmite.rustedironcore.api.math.Vector3;

import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

/**
 * TextureMesh.preview_controller: one-pixel extrusion and per-frame alpha boundary signatures.
 */
public final class BlockbenchTextureMesh {

    public static List<? extends BlockbenchPrimitive> bake(
            BlockbenchModel model,
            BlockbenchPose pose,
            BlockbenchNode node,
            BlockbenchImageProvider images) {
        if (model.textures().isEmpty()) return List.of();
        String name = BlockbenchModelLoader.string(node.source(), "texture_name", "");
        BlockbenchTexture texture =
                model.textures().stream()
                        .filter(t -> t.name().equals(name))
                        .findFirst()
                        .orElse(model.textures().get(0));
        // Color images own silhouettes even when a normal/height channel is selected in the editor.
        JsonObject project = model.data();
        JsonObject selected =
                project.getAsJsonArray("textures").get(texture.index()).getAsJsonObject();
        if (selected.has("group")
                && !BlockbenchModelLoader.string(selected, "pbr_channel", "color").equals("color"))
            for (BlockbenchTexture candidate : model.textures()) {
                JsonObject data =
                        project.getAsJsonArray("textures").get(candidate.index()).getAsJsonObject();
                if (selected.get("group").equals(data.get("group"))
                        && BlockbenchModelLoader.string(data, "pbr_channel", "color")
                        .equals("color")) {
                    texture = candidate;
                    break;
                }
            }
        BlockbenchImage image = images.load(texture);
        BlockbenchTexture selectedTexture = texture;
        var baked =
                model.cachedGeometry(
                        node.id(),
                        image,
                        () -> build(model, model.bindPose(), node, selectedTexture, image));
        return BlockbenchGeometry.transformBindGeometry(model, pose, node, baked);
    }

    private static List<BlockbenchQuad> build(
            BlockbenchModel model,
            BlockbenchPose pose,
            BlockbenchNode node,
            BlockbenchTexture texture,
            BlockbenchImage image) {
        JsonObject project = model.data();
        int frames =
                BlockbenchModelFormats.resolve(model.modelFormat(), project).animatedTextures()
                        ? Math.max(
                        1,
                        (int)
                                Math.ceil(
                                        (double) texture.uvWidth()
                                        * image.height()
                                        / (texture.uvHeight()
                                           * image.width())
                                        - 0.05))
                        : 1;
        double frameHeight = (double) image.height() / frames;
        List<BlockbenchQuad> quads = new ArrayList<>();
        Vector3[] top = {
                new Vector3(-texture.uvWidth(), 0, 0),
                new Vector3(-texture.uvWidth(), 0, texture.uvHeight()),
                new Vector3(0, 0, texture.uvHeight()),
                Vector3.ZERO
        };
        List<Vector3> uv =
                List.of(
                        new Vector3(1, 0, 0),
                        new Vector3(1, 1, 0),
                        new Vector3(0, 1, 0),
                        Vector3.ZERO);
        emit(quads, node, pose, texture, List.of(top), uv, new Vector3(0, 1, 0), false);
        List<Vector3> bottom =
                List.of(top).stream().map(v -> v.add(new Vector3(0, -1, 0))).toList();
        emit(quads, node, pose, texture, bottom, uv, new Vector3(0, -1, 0), true);
        List<String> signatures = new ArrayList<>();
        for (int i = 0; i < image.width() * frameHeight; i++) {
            StringBuilder key = new StringBuilder();
            for (int frame = 0; frame < frames; frame++) {
                double pixel = i + frame * image.width() * frameHeight;
                int alpha =
                        pixel == Math.floor(pixel) && pixel < image.width() * image.height()
                                ? image.alpha(
                                (int) pixel % image.width(), (int) pixel / image.width())
                                : 0;
                key.append(alpha > 140 ? '1' : '0');
            }
            signatures.add(key.indexOf("1") >= 0 ? key.toString() : "");
        }
        for (int y = 0; y < frameHeight; y++)
            for (int x = 0; x <= image.width(); x++) {
                String left = x == 0 ? "" : signature(signatures, y * image.width() + x - 1);
                String right =
                        x == image.width() ? "" : signature(signatures, y * image.width() + x);
                if (!left.equals(right)) {
                    if (!left.isEmpty())
                        side(quads, node, pose, texture, image, frameHeight, x, y, x, y + 1, 1);
                    if (!right.isEmpty())
                        side(quads, node, pose, texture, image, frameHeight, x, y, x, y + 1, -1);
                }
            }
        for (int x = 0; x < image.width(); x++)
            for (int y = 0; y <= frameHeight; y++) {
                String before = y == 0 ? "" : signature(signatures, (y - 1) * image.width() + x);
                String after = y == frameHeight ? "" : signature(signatures, y * image.width() + x);
                if (!before.equals(after)) {
                    if (!before.isEmpty())
                        side(quads, node, pose, texture, image, frameHeight, x, y, x + 1, y, -1);
                    if (!after.isEmpty())
                        side(quads, node, pose, texture, image, frameHeight, x, y, x + 1, y, 1);
                }
            }
        return List.copyOf(quads);
    }

    private static String signature(List<String> signatures, int i) {
        return i < 0 || i >= signatures.size() ? "" : signatures.get(i);
    }

    private static void side(
            List<BlockbenchQuad> out,
            BlockbenchNode node,
            BlockbenchPose pose,
            BlockbenchTexture texture,
            BlockbenchImage image,
            double frameHeight,
            double sx,
            double sy,
            double ex,
            double ey,
            int direction) {
        List<Vector3> vertices =
                List.of(
                        point(sx, sy, 0, texture, image, frameHeight),
                        point(sx, sy, -1, texture, image, frameHeight),
                        point(ex, ey, -1, texture, image, frameHeight),
                        point(ex, ey, 0, texture, image, frameHeight));
        Vector3 normal;
        if (sx == ex) {
            sx += 0.1 * -direction;
            ex += 0.4 * -direction;
            sy += 0.1;
            ey -= 0.1;
            normal = new Vector3(-direction, 0, 0);
        } else {
            sy += 0.1 * direction;
            ey += 0.4 * direction;
            sx += 0.1;
            ex -= 0.1;
            normal = new Vector3(0, 0, -direction);
        }
        List<Vector3> uv =
                List.of(
                        new Vector3(ex / image.width(), sy / frameHeight, 0),
                        new Vector3(ex / image.width(), ey / frameHeight, 0),
                        new Vector3(sx / image.width(), ey / frameHeight, 0),
                        new Vector3(sx / image.width(), sy / frameHeight, 0));
        emit(out, node, pose, texture, vertices, uv, normal, direction != 1);
    }

    private static Vector3 point(
            double x,
            double z,
            double y,
            BlockbenchTexture texture,
            BlockbenchImage image,
            double frameHeight) {
        return new Vector3(
                -x * texture.uvWidth() / image.width(), y, z * texture.uvHeight() / frameHeight);
    }

    private static void emit(
            List<BlockbenchQuad> out,
            BlockbenchNode node,
            BlockbenchPose pose,
            BlockbenchTexture texture,
            List<Vector3> vertices,
            List<Vector3> uv,
            Vector3 normal,
            boolean reverse) {
        Vector3 scale =
                BlockbenchModelLoader.vector(node.source(), "scale", Vector3.ONE);
        Vector3 pivot =
                BlockbenchModelLoader.vector(node.source(), "local_pivot", Vector3.ZERO);
        List<Vector3> positions = new ArrayList<>(), coords = new ArrayList<>();
        for (int index : reverse ? new int[]{0, 3, 2, 1} : new int[]{0, 1, 2, 3}) {
            positions.add(
                    pose.matrix(node.id())
                            .transform(
                                    vertices.get(index)
                                            .multiply(scale)
                                            .add(pivot)
                                            .add(node.origin()))
                            .multiply(1.0 / 16));
            coords.add(uv.get(index));
        }
        out.add(
                new BlockbenchQuad(
                        node.id(),
                        texture.index(),
                        positions,
                        coords,
                        pose.matrix(node.id()).transformNormal(normal),
                        -1,
                        true,
                        0));
    }
}

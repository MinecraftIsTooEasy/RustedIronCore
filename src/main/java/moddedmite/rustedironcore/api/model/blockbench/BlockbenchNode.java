package moddedmite.rustedironcore.api.model.blockbench;

import com.google.gson.JsonObject;

/**
 * A version-normalized node. Plugin-owned fields are retained for registered adapters.
 */
public final class BlockbenchNode {

    private final String id, parent, type, name;
    private final BlockbenchVector origin, rotation;
    private final boolean visible;
    private final JsonObject data;
    private final BlockbenchTransform restTransform;

    BlockbenchNode(String id, String parent, String type, JsonObject data) {
        this.id = id;
        this.parent = parent;
        this.type = type;
        this.data = BlockbenchModelLoader.copy(data);
        this.name = BlockbenchModelLoader.string(data, "name", id);
        this.origin =
                BlockbenchModelLoader.vector(
                        data,
                        "origin",
                        BlockbenchModelLoader.vector(
                                data,
                                "position",
                                type.equals("locator") || type.equals("null_object")
                                        ? BlockbenchModelLoader.vector(
                                        data, "from", BlockbenchVector.ZERO)
                                        : BlockbenchVector.ZERO));
        this.rotation = BlockbenchModelLoader.vector(data, "rotation", BlockbenchVector.ZERO);
        this.visible =
                (!data.has("visibility") || data.get("visibility").getAsBoolean())
                        && (!data.has("export") || data.get("export").getAsBoolean());
        this.restTransform = new BlockbenchTransform(
                BlockbenchVector.ZERO, BlockbenchQuaternion.fromEuler(this.rotation),
                calculateRestScale(), false);
    }

    public String id() {
        return id;
    }

    public String parent() {
        return parent;
    }

    public String type() {
        return type;
    }

    public boolean isInteraction() {
        return type.equals("animated_java:interaction") || type.equals("animated-java:interaction");
    }

    public String name() {
        return name;
    }

    public BlockbenchVector origin() {
        return origin;
    }

    public BlockbenchVector rotation() {
        return rotation;
    }

    public boolean visible() {
        return visible;
    }

    public JsonObject data() {
        return BlockbenchModelLoader.copy(data);
    }

    JsonObject source() {
        return data;
    }

    BlockbenchVector restScale() {
        return this.restTransform.scale();
    }

    BlockbenchTransform restTransform() {
        return this.restTransform;
    }

    private BlockbenchVector calculateRestScale() {
        if (type.equals("texture_mesh") || type.equals("generated_item_mesh"))
            return BlockbenchVector.ONE;
        if (!type.equals("cube"))
            return BlockbenchModelLoader.vector(data, "scale", BlockbenchVector.ONE);
        if (!data.has("rescale") || !data.get("rescale").getAsBoolean())
            return BlockbenchVector.ONE;
        double a = rescale(rotation.x()), b = rescale(rotation.y()), c = rescale(rotation.z());
        return new BlockbenchVector(b * c, a * c, a * b);
    }

    private static double rescale(double angle) {
        angle = Math.abs(angle);
        if (angle > 45) angle = 90 - angle;
        return 1 / Math.cos(Math.toRadians(angle));
    }
}

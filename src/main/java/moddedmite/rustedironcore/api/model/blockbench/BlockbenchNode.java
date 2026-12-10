package moddedmite.rustedironcore.api.model.blockbench;

import moddedmite.rustedironcore.api.math.Quaternion;
import moddedmite.rustedironcore.api.math.Vector3;

import com.google.gson.JsonObject;

/**
 * A version-normalized node. Plugin-owned fields are retained for registered adapters.
 */
public final class BlockbenchNode {

    private final String id, parent, type, name;
    private final Vector3 origin, rotation;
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
                                        data, "from", Vector3.ZERO)
                                        : Vector3.ZERO));
        this.rotation = BlockbenchModelLoader.vector(data, "rotation", Vector3.ZERO);
        this.visible =
                (!data.has("visibility") || data.get("visibility").getAsBoolean())
                        && (!data.has("export") || data.get("export").getAsBoolean());
        this.restTransform = new BlockbenchTransform(
                Vector3.ZERO, Quaternion.fromEuler(this.rotation),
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

    public Vector3 origin() {
        return origin;
    }

    public Vector3 rotation() {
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

    Vector3 restScale() {
        return this.restTransform.scale();
    }

    BlockbenchTransform restTransform() {
        return this.restTransform;
    }

    private Vector3 calculateRestScale() {
        if (type.equals("texture_mesh") || type.equals("generated_item_mesh"))
            return Vector3.ONE;
        if (!type.equals("cube"))
            return BlockbenchModelLoader.vector(data, "scale", Vector3.ONE);
        if (!data.has("rescale") || !data.get("rescale").getAsBoolean())
            return Vector3.ONE;
        double a = rescale(rotation.x()), b = rescale(rotation.y()), c = rescale(rotation.z());
        return new Vector3(b * c, a * c, a * b);
    }

    private static double rescale(double angle) {
        angle = Math.abs(angle);
        if (angle > 45) angle = 90 - angle;
        return 1 / Math.cos(Math.toRadians(angle));
    }
}

package moddedmite.rustedironcore.internal.client.render;

import moddedmite.rustedironcore.api.math.Matrix4;
import moddedmite.rustedironcore.api.math.Vector3;

import moddedmite.rustedironcore.api.model.blockbench.MolangRuntime;

import net.minecraft.Entity;
import net.minecraft.Minecraft;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.DoubleBuffer;

/**
 * Captures the real third/first-person camera position after vanilla's camera setup.
 */
public final class ClientMolangQueries {

    private static Vector3 camera = Vector3.ZERO;
    private static float yaw, pitch;

    public static void update(float partialTick) {
        Entity view = Minecraft.getMinecraft().renderViewEntity;
        DoubleBuffer buffer = BufferUtils.createDoubleBuffer(16);
        GL11.glGetDouble(GL11.GL_MODELVIEW_MATRIX, buffer);
        double[] values = new double[16];
        buffer.get(values);
        Vector3 offset =
                Matrix4.of(values).inverseTransform(Vector3.ZERO);
        camera =
                new Vector3(
                        view.lastTickPosX + (view.posX - view.lastTickPosX) * partialTick,
                        view.lastTickPosY + (view.posY - view.lastTickPosY) * partialTick,
                        view.lastTickPosZ + (view.posZ - view.lastTickPosZ) * partialTick)
                        .add(offset);
        boolean front = Minecraft.getMinecraft().gameSettings.thirdPersonView == 2;
        yaw =
                view.prevRotationYaw
                        + (view.rotationYaw - view.prevRotationYaw) * partialTick
                        + (front ? 180 : 0);
        pitch =
                (view.prevRotationPitch
                        + (view.rotationPitch - view.prevRotationPitch) * partialTick)
                        * (front ? -1 : 1);
    }

    public static Vector3 cameraPosition() {
        return camera;
    }

    public static float cameraYaw() {
        return yaw;
    }

    public static float cameraPitch() {
        return pitch;
    }

    public static void bind(MolangRuntime runtime, Entity entity) {
        runtime.bind("query.distance_from_camera", () -> distance(entity));
        runtime.bind("query.is_first_person", () -> firstPerson(entity));
        runtime.bind("context.is_first_person", () -> firstPerson(entity));
        runtime.function(
                "query.camera_rotation",
                args -> {
                    return ((Number) args.get(0)).intValue() == 0 ? pitch : yaw;
                });
        runtime.function(
                "query.rotation_to_camera",
                args -> {
                    Vector3 difference =
                            camera.subtract(
                                    new Vector3(entity.posX, entity.posY, entity.posZ));
                    return ((Number) args.get(0)).intValue() == 0
                            ? -Math.toDegrees(
                            Math.atan2(
                                    difference.y(),
                                    Math.hypot(difference.x(), difference.z())))
                            : Math.toDegrees(Math.atan2(-difference.x(), difference.z()));
                });
        runtime.function(
                "query.camera_distance_range_lerp",
                args ->
                        Math.max(
                                0,
                                Math.min(
                                        1,
                                        (distance(entity) - ((Number) args.get(0)).doubleValue())
                                                / (((Number) args.get(1)).doubleValue()
                                                - ((Number) args.get(0)).doubleValue()))));
        runtime.function(
                "query.lod_index",
                args ->
                        args.stream()
                                .mapToDouble(value -> ((Number) value).doubleValue())
                                .sorted()
                                .filter(threshold -> distance(entity) >= threshold)
                                .count());
    }

    private static double distance(Entity entity) {
        return camera.subtract(new Vector3(entity.posX, entity.posY, entity.posZ))
                .length();
    }

    private static boolean firstPerson(Entity entity) {
        Minecraft client = Minecraft.getMinecraft();
        return client.renderViewEntity == entity && client.gameSettings.thirdPersonView == 0;
    }
}

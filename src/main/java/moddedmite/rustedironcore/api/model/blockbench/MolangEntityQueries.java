package moddedmite.rustedironcore.api.model.blockbench;

import net.minecraft.Entity;
import net.minecraft.EntityLivingBase;

import java.util.function.BooleanSupplier;

/**
 * Live game values, evaluated when Molang reads a query rather than copied at model load.
 */
public final class MolangEntityQueries {

    public static void bind(MolangRuntime runtime, Entity entity) {
        runtime.bind("query.life_time", () -> entity.ticksExisted / 20.0);
        runtime.bind("query.time_stamp", () -> entity.ticksExisted);
        runtime.bind("query.is_alive", entity::isEntityAlive);
        runtime.bind("query.is_on_ground", () -> entity.onGround);
        runtime.bind("query.is_on_fire", entity::isBurning);
        runtime.bind("query.is_in_water", entity::isInWater);
        runtime.bind("query.is_in_water_or_rain", () -> entity.isInWater() || entity.isInRain());
        runtime.bind("query.is_sneaking", entity::isSneaking);
        runtime.bind("query.is_sprinting", entity::isSprinting);
        runtime.bind("query.is_invisible", entity::isInvisible);
        runtime.bind("query.is_riding", entity::isRiding);
        runtime.bind("query.has_rider", () -> entity.riddenByEntity != null);
        runtime.bind("query.vertical_speed", () -> entity.motionY * 20);
        runtime.bind("query.ground_speed", () -> Math.hypot(entity.motionX, entity.motionZ) * 20);
        runtime.bind("query.body_x_rotation", () -> entity.rotationPitch);
        runtime.bind("query.body_y_rotation", () -> entity.rotationYaw);
        runtime.bind("query.head_x_rotation", () -> entity.rotationPitch);
        runtime.bind("query.head_y_rotation", entity::getRotationYawHead);
        runtime.function(
                "query.position",
                args -> component(entity.posX, entity.posY, entity.posZ, args.get(0)));
        runtime.function(
                "query.position_delta",
                args ->
                        component(
                                entity.posX - entity.lastTickPosX,
                                entity.posY - entity.lastTickPosY,
                                entity.posZ - entity.lastTickPosZ,
                                args.get(0)));
        if (entity instanceof EntityLivingBase living) {
            runtime.bind("query.health", living::getHealth);
            runtime.bind("query.max_health", living::getMaxHealth);
            runtime.bind("query.is_baby", living::isChild);
            runtime.bind("query.is_climbing", living::isOnLadder);
            runtime.bind("query.is_swinging", () -> living.isSwingInProgress);
            runtime.bind("query.body_y_rotation", () -> living.renderYawOffset);
        }
    }

    public static void bindCamera(
            MolangRuntime runtime, Entity entity, Entity camera, BooleanSupplier firstPerson) {
        runtime.bind("query.distance_from_camera", () -> distance(entity, camera));
        runtime.bind("query.is_first_person", firstPerson::getAsBoolean);
        runtime.bind("context.is_first_person", firstPerson::getAsBoolean);
        runtime.function(
                "query.camera_rotation",
                args ->
                        ((Number) args.get(0)).intValue() == 0
                                ? camera.rotationPitch
                                : camera.rotationYaw);
        runtime.function(
                "query.rotation_to_camera",
                args -> {
                    double dx = camera.posX - entity.posX,
                            dy = camera.posY - entity.posY,
                            dz = camera.posZ - entity.posZ;
                    return ((Number) args.get(0)).intValue() == 0
                            ? -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)))
                            : Math.toDegrees(Math.atan2(-dx, dz));
                });
        runtime.function(
                "query.camera_distance_range_lerp",
                args -> {
                    double a = ((Number) args.get(0)).doubleValue(),
                            b = ((Number) args.get(1)).doubleValue();
                    return Math.max(0, Math.min(1, (distance(entity, camera) - a) / (b - a)));
                });
        runtime.function(
                "query.lod_index",
                args -> {
                    double distance = distance(entity, camera);
                    return args.stream()
                            .mapToDouble(v -> ((Number) v).doubleValue())
                            .sorted()
                            .filter(v -> distance >= v)
                            .count();
                });
    }

    private static double distance(Entity a, Entity b) {
        return Math.sqrt(
                Math.pow(a.posX - b.posX, 2)
                        + Math.pow(a.posY - b.posY, 2)
                        + Math.pow(a.posZ - b.posZ, 2));
    }

    private static double component(double x, double y, double z, Object axis) {
        return switch (((Number) axis).intValue()) {
            case 0 -> x;
            case 1 -> y;
            case 2 -> z;
            default -> 0;
        };
    }
}

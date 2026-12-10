package moddedmite.rustedironcore.api.model;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.lwjgl.opengl.GL11;

/**
 * Applies and reverses the resolved {@code display} transform of a JSON model.
 */
@Environment(EnvType.CLIENT)
public final class JsonModelTransforms {

    private static final float PIXEL_SCALE = 1.0F / 16.0F;

    /**
     * Applies resolved display positioning on the client render thread, including official left-hand
     * mirroring. The caller owns the current GL matrix and must restore it after drawing.
     * @param model resolved model; non-null
     * @param context item display context; non-null
     */
    public static void apply(JsonBlockModel model, JsonModelDisplayContext context) {
        JsonDisplayTransform transform = model.getDisplayTransform(context);
        if (transform == null) {
            return;
        }

        apply(transform, context == JsonModelDisplayContext.FIRST_PERSON_LEFT_HAND
                || context == JsonModelDisplayContext.THIRD_PERSON_LEFT_HAND);
    }

    /**
     * Applies a resolved transform, including the standard fallback parent transforms.
     * Client render thread; uses right-hand semantics and changes the current GL matrix.
     * @param transform resolved transform; non-null
     */
    public static void apply(JsonDisplayTransform transform) {
        apply(transform, false);
    }

    /**
     * Applies ItemTransform.apply's handedness rule; the same transform may be reused for either hand.
     * @param transform resolved JSON display transform; non-null
     * @param leftHand mirrors translation X and rotation Y/Z when true
     */
    public static void apply(JsonDisplayTransform transform, boolean leftHand) {
        float sign = leftHand ? -1 : 1;
        float[] translation = transform.getTranslation();
        GL11.glTranslatef(
                sign * translation[0] * PIXEL_SCALE,
                translation[1] * PIXEL_SCALE,
                translation[2] * PIXEL_SCALE);

        applyRotation(transform.getRotation(), sign);

        float[] scale = transform.getScale();
        GL11.glScalef(scale[0], scale[1], scale[2]);

        applyRotation(transform.getRightRotation(), sign);
    }

    /**
     * Applies the exact inverse of {@link #apply(JsonBlockModel, JsonModelDisplayContext)}.
     * Client render thread; changes the current GL matrix and includes left-hand mirroring.
     * @param model resolved model; non-null
     * @param context item display context; non-null
     * @throws IllegalArgumentException if the selected transform has a zero scale component
     */
    public static void applyInverse(JsonBlockModel model, JsonModelDisplayContext context) {
        JsonDisplayTransform transform = model.getDisplayTransform(context);
        if (transform == null) {
            return;
        }

        float[] scale = transform.getScale();
        if (scale[0] == 0.0F || scale[1] == 0.0F || scale[2] == 0.0F) {
            throw new IllegalArgumentException("Cannot invert a JSON display transform with a zero scale component");
        }

        float sign = context == JsonModelDisplayContext.FIRST_PERSON_LEFT_HAND
                || context == JsonModelDisplayContext.THIRD_PERSON_LEFT_HAND ? -1 : 1;
        applyInverseRotation(transform.getRightRotation(), sign);
        GL11.glScalef(1.0F / scale[0], 1.0F / scale[1], 1.0F / scale[2]);
        applyInverseRotation(transform.getRotation(), sign);

        float[] translation = transform.getTranslation();
        GL11.glTranslatef(
                -sign * translation[0] * PIXEL_SCALE,
                -translation[1] * PIXEL_SCALE,
                -translation[2] * PIXEL_SCALE);
    }

    private static void applyRotation(float[] rotation, float sign) {
        GL11.glRotatef(rotation[0], 1.0F, 0.0F, 0.0F);
        GL11.glRotatef(sign * rotation[1], 0.0F, 1.0F, 0.0F);
        GL11.glRotatef(sign * rotation[2], 0.0F, 0.0F, 1.0F);
    }

    private static void applyInverseRotation(float[] rotation, float sign) {
        GL11.glRotatef(-sign * rotation[2], 0.0F, 0.0F, 1.0F);
        GL11.glRotatef(-sign * rotation[1], 0.0F, 1.0F, 0.0F);
        GL11.glRotatef(-rotation[0], 1.0F, 0.0F, 0.0F);
    }
}


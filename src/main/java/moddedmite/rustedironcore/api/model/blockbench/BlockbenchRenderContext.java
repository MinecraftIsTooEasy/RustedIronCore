package moddedmite.rustedironcore.api.model.blockbench;

/**
 * The root orientation supplied by the caller, and the active camera orientation (degrees).
 */
public record BlockbenchRenderContext(
        float entityYaw,
        float entityPitch,
        float cameraYaw,
        float cameraPitch,
        BlockbenchAnimationContext worldContext) {

    public BlockbenchRenderContext(
            float entityYaw, float entityPitch, float cameraYaw, float cameraPitch) {
        this(entityYaw, entityPitch, cameraYaw, cameraPitch, null);
    }

    public static final BlockbenchRenderContext DEFAULT = new BlockbenchRenderContext(0, 0, 0, 0);

    /**
     * DisplayRenderer.calculateOrientation's YXZ rotations.
     */
    public BlockbenchQuaternion orientation(String billboard) {
        double yaw =
                switch (billboard) {
                    case "vertical", "center" -> cameraYaw - 180;
                    default -> entityYaw;
                };
        double pitch =
                switch (billboard) {
                    case "horizontal", "center" -> -cameraPitch;
                    default -> entityPitch;
                };
        BlockbenchQuaternion y = BlockbenchQuaternion.fromEuler(new BlockbenchVector(0, -yaw, 0));
        BlockbenchQuaternion x = BlockbenchQuaternion.fromEuler(new BlockbenchVector(pitch, 0, 0));
        return y.multiply(x);
    }
}

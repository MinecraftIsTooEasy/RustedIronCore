package moddedmite.rustedironcore.api.model.blockbench;

/**
 * Camera and world orientation expressed in model pixels, including the host's root transform.
 */
public record BlockbenchGeometryContext(
        BlockbenchVector cameraPosition,
        BlockbenchQuaternion cameraRotation,
        BlockbenchQuaternion worldRotation,
        BlockbenchImageProvider images) {

    public static final BlockbenchGeometryContext DEFAULT =
            new BlockbenchGeometryContext(
                    new BlockbenchVector(0, 0, 256),
                    BlockbenchQuaternion.IDENTITY,
                    BlockbenchQuaternion.IDENTITY,
                    BlockbenchImageProvider.EMBEDDED);
}

package moddedmite.rustedironcore.api.model.blockbench;

import moddedmite.rustedironcore.api.math.Quaternion;
import moddedmite.rustedironcore.api.math.Vector3;

/**
 * Camera and world orientation expressed in model pixels, including the host's root transform.
 */
public record BlockbenchGeometryContext(
        Vector3 cameraPosition,
        Quaternion cameraRotation,
        Quaternion worldRotation,
        BlockbenchImageProvider images) {

    public static final BlockbenchGeometryContext DEFAULT =
            new BlockbenchGeometryContext(
                    new Vector3(0, 0, 256),
                    Quaternion.IDENTITY,
                    Quaternion.IDENTITY,
                    BlockbenchImageProvider.EMBEDDED);
}

package moddedmite.rustedironcore.api.model.blockbench;

import moddedmite.rustedironcore.api.math.Quaternion;
import moddedmite.rustedironcore.api.math.Vector3;

public record BlockbenchTransform(
        Vector3 position,
        Quaternion rotation,
        Vector3 scale,
        boolean globalRotation) {

}

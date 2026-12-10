package moddedmite.rustedironcore.api.model.blockbench;

import moddedmite.rustedironcore.api.math.Vector3;

import java.util.List;

/**
 * A baked polygon; triangles remain triangles rather than padded, degenerate quads.
 */
public interface BlockbenchPrimitive {

    String nodeId();

    int textureIndex();

    List<Vector3> vertices();

    List<Vector3> uv();

    List<Vector3> normals();

    default int tintIndex() {
        return -1;
    }

    default boolean shade() {
        return true;
    }

    default int lightEmission() {
        return 0;
    }
}

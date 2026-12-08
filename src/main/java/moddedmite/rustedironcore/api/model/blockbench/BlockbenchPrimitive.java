package moddedmite.rustedironcore.api.model.blockbench;

import java.util.List;

/**
 * A baked polygon; triangles remain triangles rather than padded, degenerate quads.
 */
public interface BlockbenchPrimitive {

    String nodeId();

    int textureIndex();

    List<BlockbenchVector> vertices();

    List<BlockbenchVector> uv();

    List<BlockbenchVector> normals();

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

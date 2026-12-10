package moddedmite.rustedironcore.api.model.blockbench;

import moddedmite.rustedironcore.api.math.Vector3;

import java.util.Collections;
import java.util.List;

/**
 * Positions in blocks; UVs normalized against this face's texture UV dimensions.
 */
public record BlockbenchQuad(
        String nodeId,
        int textureIndex,
        List<Vector3> vertices,
        List<Vector3> uv,
        Vector3 normal,
        int tintIndex,
        boolean shade,
        int lightEmission)
        implements BlockbenchPrimitive {

    public BlockbenchQuad {
        vertices = List.copyOf(vertices);
        uv = List.copyOf(uv);
        if (vertices.size() != 4 || uv.size() != 4)
            throw new IllegalArgumentException("A model quad requires four vertices/UVs");
    }

    @Override
    public List<Vector3> normals() {
        return Collections.nCopies(4, normal);
    }
}

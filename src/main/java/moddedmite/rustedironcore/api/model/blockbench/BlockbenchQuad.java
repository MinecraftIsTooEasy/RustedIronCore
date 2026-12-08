package moddedmite.rustedironcore.api.model.blockbench;

import java.util.Collections;
import java.util.List;

/**
 * Positions in blocks; UVs normalized against this face's texture UV dimensions.
 */
public record BlockbenchQuad(
        String nodeId,
        int textureIndex,
        List<BlockbenchVector> vertices,
        List<BlockbenchVector> uv,
        BlockbenchVector normal,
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
    public List<BlockbenchVector> normals() {
        return Collections.nCopies(4, normal);
    }
}

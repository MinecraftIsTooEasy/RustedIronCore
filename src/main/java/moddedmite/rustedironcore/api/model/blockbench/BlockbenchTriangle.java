package moddedmite.rustedironcore.api.model.blockbench;

import java.util.List;

/**
 * A real triangle primitive, with independently transformed vertex normals.
 */
public record BlockbenchTriangle(
        String nodeId,
        int textureIndex,
        List<BlockbenchVector> vertices,
        List<BlockbenchVector> uv,
        List<BlockbenchVector> normals)
        implements BlockbenchPrimitive {

    public BlockbenchTriangle {
        vertices = List.copyOf(vertices);
        uv = List.copyOf(uv);
        normals = List.copyOf(normals);
        if (vertices.size() != 3 || uv.size() != 3 || normals.size() != 3)
            throw new IllegalArgumentException(
                    "A triangle requires three vertices, UVs and normals");
    }
}

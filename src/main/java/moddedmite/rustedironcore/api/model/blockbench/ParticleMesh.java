package moddedmite.rustedironcore.api.model.blockbench;

/**
 * Interleaved triangle vertices: x, y, z, u, v, r, g, b, a.
 */
public record ParticleMesh(String texture, int material, double[] vertices) {

    public ParticleMesh {
        vertices = vertices.clone();
    }

    @Override
    public double[] vertices() {
        return vertices.clone();
    }
}

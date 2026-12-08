package moddedmite.rustedironcore.internal.client.render;

/**
 * MeshData.SortState keeps quad centers after the uploaded vertex data is released.
 */
final class QuadSortState {

    private final float[] centroids;
    private final int[] order;
    private static float[] distances = new float[0];
    private static int[] scratch = new int[0];

    static void clearScratch() {
        distances = new float[0];
        scratch = new int[0];
    }

    QuadSortState(int[] vertices) {
        this.centroids = QuadSorting.unpackQuadCentroids(vertices);
        this.order = new int[this.centroids.length / 3];
    }

    int[] sort(float x, float y, float z) {
        int count = this.centroids.length / 3;
        if (distances.length < count) {
            distances = new float[count];
            scratch = new int[count];
        }
        QuadSorting.sort(this.centroids, x, y, z, distances, order, scratch);
        return order;
    }
}

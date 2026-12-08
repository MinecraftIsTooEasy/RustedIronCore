package moddedmite.rustedironcore.internal.client.render;

import java.nio.IntBuffer;

/**
 * MeshData.unpackQuadCentroids + VertexSorting.byDistance from Minecraft 1.21.1.
 */
public final class QuadSorting {

    public static int[] sort(int[] vertices, float x, float y, float z) {
        float[] centroids = unpackQuadCentroids(vertices);
        int count = centroids.length / 3;
        int[] order = new int[count];
        sort(centroids, x, y, z, new float[count], order, new int[count]);
        return order;
    }

    static float[] unpackQuadCentroids(int[] vertices) {
        if (vertices.length % 32 != 0)
            throw new IllegalArgumentException("Incomplete terrain quad");
        int count = vertices.length / 32;
        float[] centroids = new float[count * 3];
        for (int i = 0; i < count; i++) {
            int offset = i * 32;
            centroids[i * 3] =
                    (Float.intBitsToFloat(vertices[offset])
                            + Float.intBitsToFloat(vertices[offset + 16]))
                            * 0.5F;
            centroids[i * 3 + 1] =
                    (Float.intBitsToFloat(vertices[offset + 1])
                            + Float.intBitsToFloat(vertices[offset + 17]))
                            * 0.5F;
            centroids[i * 3 + 2] =
                    (Float.intBitsToFloat(vertices[offset + 2])
                            + Float.intBitsToFloat(vertices[offset + 18]))
                            * 0.5F;
        }
        return centroids;
    }

    static void sort(
            float[] centroids,
            float x,
            float y,
            float z,
            float[] distance,
            int[] order,
            int[] scratch) {
        for (int i = 0; i < order.length; i++) {
            float dx = centroids[i * 3] - x;
            float dy = centroids[i * 3 + 1] - y;
            float dz = centroids[i * 3 + 2] - z;
            distance[i] = dx * dx + dy * dy + dz * dz;
            order[i] = i;
        }
        mergeSort(order, scratch, distance, 0, order.length);
    }

    private static void mergeSort(int[] order, int[] scratch, float[] distance, int from, int to) {
        if (to - from < 2) return;
        int middle = (from + to) >>> 1;
        mergeSort(order, scratch, distance, from, middle);
        mergeSort(order, scratch, distance, middle, to);
        int left = from, right = middle;
        for (int i = from; i < to; i++) {
            scratch[i] =
                    right == to
                            || left < middle
                            && Float.compare(
                            distance[order[left]],
                            distance[order[right]])
                            >= 0
                            ? order[left++]
                            : order[right++];
        }
        System.arraycopy(scratch, from, order, from, to - from);
    }

    public static int[] indices(int[] order) {
        int[] indices = new int[order.length * 6];
        writeIndices(order, IntBuffer.wrap(indices));
        return indices;
    }

    static void writeIndices(int[] order, IntBuffer indices) {
        for (int i = 0; i < order.length; i++) {
            int vertex = order[i] * 4;
            indices.put(vertex)
                    .put(vertex + 1)
                    .put(vertex + 2)
                    .put(vertex + 2)
                    .put(vertex + 3)
                    .put(vertex);
        }
    }
}

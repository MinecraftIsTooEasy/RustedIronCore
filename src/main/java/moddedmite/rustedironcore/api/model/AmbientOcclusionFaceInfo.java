package moddedmite.rustedironcore.api.model;

/**
 * 1.21.1 ModelBlockRenderer's AdjacencyInfo and AmbientVertexRemap tables.
 */
enum AmbientOcclusionFaceInfo {

    DOWN(
            new JsonModelDirection[]{
                    JsonModelDirection.WEST,
                    JsonModelDirection.EAST,
                    JsonModelDirection.NORTH,
                    JsonModelDirection.SOUTH
            },
            new int[]{0, 1, 2, 3},
            new int[][]{
                    {10, 3, 10, 9, 4, 9, 4, 3}, {10, 2, 10, 8, 4, 8, 4, 2},
                    {11, 2, 11, 8, 5, 8, 5, 2}, {11, 3, 11, 9, 5, 9, 5, 3}
            }),
    UP(
            new JsonModelDirection[]{
                    JsonModelDirection.EAST,
                    JsonModelDirection.WEST,
                    JsonModelDirection.NORTH,
                    JsonModelDirection.SOUTH
            },
            new int[]{2, 3, 0, 1},
            new int[][]{
                    {5, 3, 5, 9, 11, 9, 11, 3}, {5, 2, 5, 8, 11, 8, 11, 2},
                    {4, 2, 4, 8, 10, 8, 10, 2}, {4, 3, 4, 9, 10, 9, 10, 3}
            }),
    NORTH(
            new JsonModelDirection[]{
                    JsonModelDirection.UP,
                    JsonModelDirection.DOWN,
                    JsonModelDirection.EAST,
                    JsonModelDirection.WEST
            },
            new int[]{3, 0, 1, 2},
            new int[][]{
                    {1, 10, 1, 4, 7, 4, 7, 10}, {1, 11, 1, 5, 7, 5, 7, 11},
                    {0, 11, 0, 5, 6, 5, 6, 11}, {0, 10, 0, 4, 6, 4, 6, 10}
            }),
    SOUTH(
            new JsonModelDirection[]{
                    JsonModelDirection.WEST,
                    JsonModelDirection.EAST,
                    JsonModelDirection.DOWN,
                    JsonModelDirection.UP
            },
            new int[]{0, 1, 2, 3},
            new int[][]{
                    {1, 10, 7, 10, 7, 4, 1, 4}, {0, 10, 6, 10, 6, 4, 0, 4},
                    {0, 11, 6, 11, 6, 5, 0, 5}, {1, 11, 7, 11, 7, 5, 1, 5}
            }),
    WEST(
            new JsonModelDirection[]{
                    JsonModelDirection.UP,
                    JsonModelDirection.DOWN,
                    JsonModelDirection.NORTH,
                    JsonModelDirection.SOUTH
            },
            new int[]{3, 0, 1, 2},
            new int[][]{
                    {1, 3, 1, 9, 7, 9, 7, 3}, {1, 2, 1, 8, 7, 8, 7, 2},
                    {0, 2, 0, 8, 6, 8, 6, 2}, {0, 3, 0, 9, 6, 9, 6, 3}
            }),
    EAST(
            new JsonModelDirection[]{
                    JsonModelDirection.DOWN,
                    JsonModelDirection.UP,
                    JsonModelDirection.NORTH,
                    JsonModelDirection.SOUTH
            },
            new int[]{1, 2, 3, 0},
            new int[][]{
                    {6, 3, 6, 9, 0, 9, 0, 3}, {6, 2, 6, 8, 0, 8, 0, 2},
                    {7, 2, 7, 8, 1, 8, 1, 2}, {7, 3, 7, 9, 1, 9, 1, 3}
            });

    final JsonModelDirection[] corners;
    final int[] vertexRemap;
    // Shape slots 0..5 are DOWN/UP/NORTH/SOUTH/WEST/EAST;
    // slots 6..11 contain their complements, exactly as vanilla SizeInfo.
    final int[][] weights;

    AmbientOcclusionFaceInfo(JsonModelDirection[] corners, int[] vertexRemap, int[][] weights) {
        this.corners = corners;
        this.vertexRemap = vertexRemap;
        this.weights = weights;
    }

    static AmbientOcclusionFaceInfo fromFacing(JsonModelDirection facing) {
        return values()[facing.getSide()];
    }
}

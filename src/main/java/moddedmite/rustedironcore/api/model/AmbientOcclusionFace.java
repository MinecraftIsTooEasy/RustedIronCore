package moddedmite.rustedironcore.api.model;

/**
 * 1.21.1 ModelBlockRenderer face lighting, with MITE's world queries supplied separately.
 */
final class AmbientOcclusionFace {

    final float[] brightness = new float[4];
    final int[] lightmap = new int[4];
    private final float[] shape = new float[12];

    void calculate(
            AmbientOcclusionAccess level,
            double[][] vertices,
            JsonModelDirection facing,
            int x,
            int y,
            int z) {
        this.calculateShape(vertices, x, y, z);
        int axis = axis(facing);
        float min = this.shape[axis * 2];
        float max = this.shape[axis * 2 + 1];
        boolean negative =
                facing == JsonModelDirection.DOWN
                        || facing == JsonModelDirection.NORTH
                        || facing == JsonModelDirection.WEST;
        boolean offset =
                min == max
                        && ((negative ? min < 1.0E-4F : max > 0.9999F)
                        || level.isCollisionShapeFullBlock(x, y, z));
        boolean partial = this.isPartial(facing);
        int sx = x + (offset ? facing.getStepX() : 0);
        int sy = y + (offset ? facing.getStepY() : 0);
        int sz = z + (offset ? facing.getStepZ() : 0);
        AmbientOcclusionFaceInfo info = AmbientOcclusionFaceInfo.fromFacing(facing);
        int[] sideLight = new int[4];
        float[] sideAo = new float[4];
        boolean[] open = new boolean[4];
        for (int side = 0; side < 4; side++) {
            JsonModelDirection direction = info.corners[side];
            int px = sx + direction.getStepX();
            int py = sy + direction.getStepY();
            int pz = sz + direction.getStepZ();
            sideLight[side] = level.getLightColor(px, py, pz);
            sideAo[side] = level.getShadeBrightness(px, py, pz);
            // NeoForge's MC-43968 fix samples the edge itself, not one more
            // block in the face direction. Do not sample through an opaque corner.
            open[side] = !level.isViewBlocking(px, py, pz);
        }

        int[] diagonalLight = new int[4];
        float[] diagonalAo = new float[4];
        for (int corner = 0; corner < 4; corner++) {
            int first = corner / 2;
            int second = 2 + corner % 2;
            if (!open[first] && !open[second]) {
                diagonalLight[corner] = sideLight[0];
                diagonalAo[corner] = sideAo[0];
            } else {
                JsonModelDirection a = info.corners[first];
                JsonModelDirection b = info.corners[second];
                int px = sx + a.getStepX() + b.getStepX();
                int py = sy + a.getStepY() + b.getStepY();
                int pz = sz + a.getStepZ() + b.getStepZ();
                diagonalLight[corner] = level.getLightColor(px, py, pz);
                diagonalAo[corner] = level.getShadeBrightness(px, py, pz);
            }
        }

        int centerLight = level.getLightColor(x, y, z);
        int nx = x + facing.getStepX();
        int ny = y + facing.getStepY();
        int nz = z + facing.getStepZ();
        if (offset || !level.isSolidRender(nx, ny, nz)) {
            centerLight = level.getLightColor(nx, ny, nz);
        }
        float centerAo = level.getShadeBrightness(sx, sy, sz);
        float[] cornerAo = {
                (sideAo[3] + sideAo[0] + diagonalAo[1] + centerAo) * 0.25F,
                (sideAo[2] + sideAo[0] + diagonalAo[0] + centerAo) * 0.25F,
                (sideAo[2] + sideAo[1] + diagonalAo[2] + centerAo) * 0.25F,
                (sideAo[3] + sideAo[1] + diagonalAo[3] + centerAo) * 0.25F
        };
        int[] cornerLight = {
                blend(sideLight[3], sideLight[0], diagonalLight[1], centerLight),
                blend(sideLight[2], sideLight[0], diagonalLight[0], centerLight),
                blend(sideLight[2], sideLight[1], diagonalLight[2], centerLight),
                blend(sideLight[3], sideLight[1], diagonalLight[3], centerLight)
        };

        int[] vertexOrder = this.canonicalVertexOrder(vertices, facing, x, y, z);
        for (int vertex = 0; vertex < 4; vertex++) {
            int canonical = info.vertexRemap[vertex];
            int destination = vertexOrder != null ? vertexOrder[canonical] : canonical;
            if (!partial) {
                this.brightness[destination] = cornerAo[vertex];
                this.lightmap[destination] = cornerLight[vertex];
                continue;
            }
            int[] indices = info.weights[vertex];
            float w0 = this.shape[indices[0]] * this.shape[indices[1]];
            float w1 = this.shape[indices[2]] * this.shape[indices[3]];
            float w2 = this.shape[indices[4]] * this.shape[indices[5]];
            float w3 = this.shape[indices[6]] * this.shape[indices[7]];
            this.brightness[destination] =
                    cornerAo[0] * w0 + cornerAo[1] * w1 + cornerAo[2] * w2 + cornerAo[3] * w3;
            this.lightmap[destination] =
                    blend(
                            cornerLight[0],
                            cornerLight[1],
                            cornerLight[2],
                            cornerLight[3],
                            w0,
                            w1,
                            w2,
                            w3);
        }
    }

    private int[] canonicalVertexOrder(
            double[][] vertices, JsonModelDirection facing, int x, int y, int z) {
        // FaceBakery reorders axis-aligned quads after variant rotation. RIC
        // keeps their UV/vertex pairs in source order, so remap the light instead.
        // Sloped element faces retain vanilla's original vertex-order behavior.
        int a = facing == JsonModelDirection.WEST || facing == JsonModelDirection.EAST ? 2 : 0;
        int b = facing == JsonModelDirection.DOWN || facing == JsonModelDirection.UP ? 2 : 1;
        int minA = a == 0 ? 4 : 2;
        int minB = b == 1 ? 0 : 2;
        int normal = 3 - a - b;
        int minNormal = normal == 0 ? 4 : normal == 1 ? 0 : 2;
        if (this.shape[minNormal] != this.shape[minNormal + 1]) return null;
        int[] order = {-1, -1, -1, -1};
        for (int i = 0; i < 4; i++) {
            double va = vertices[i][a] - (a == 0 ? x : z);
            double vb = vertices[i][b] - (b == 1 ? y : z);
            boolean highA = Math.abs(va - this.shape[minA + 1]) < 1.0E-5D;
            boolean highB = Math.abs(vb - this.shape[minB + 1]) < 1.0E-5D;
            if ((!highA && Math.abs(va - this.shape[minA]) >= 1.0E-5D)
                    || (!highB && Math.abs(vb - this.shape[minB]) >= 1.0E-5D)) return null;
            int canonical =
                    switch (facing) {
                        case DOWN -> highA ? (highB ? 3 : 2) : (highB ? 0 : 1);
                        case UP -> highA ? (highB ? 2 : 3) : (highB ? 1 : 0);
                        case NORTH, EAST -> highA ? (highB ? 0 : 1) : (highB ? 3 : 2);
                        case SOUTH, WEST -> highA ? (highB ? 3 : 2) : (highB ? 0 : 1);
                    };
            if (order[canonical] != -1) return null;
            order[canonical] = i;
        }
        return order;
    }

    private void calculateShape(double[][] vertices, int x, int y, int z) {
        float minX = 32, minY = 32, minZ = 32;
        float maxX = -32, maxY = -32, maxZ = -32;
        for (double[] vertex : vertices) {
            float vx = (float) (vertex[0] - x);
            float vy = (float) (vertex[1] - y);
            float vz = (float) (vertex[2] - z);
            minX = Math.min(minX, vx);
            minY = Math.min(minY, vy);
            minZ = Math.min(minZ, vz);
            maxX = Math.max(maxX, vx);
            maxY = Math.max(maxY, vy);
            maxZ = Math.max(maxZ, vz);
        }
        this.shape[0] = minY;
        this.shape[1] = maxY;
        this.shape[2] = minZ;
        this.shape[3] = maxZ;
        this.shape[4] = minX;
        this.shape[5] = maxX;
        for (int i = 0; i < 6; i++) this.shape[i + 6] = 1.0F - this.shape[i];
    }

    private boolean isPartial(JsonModelDirection facing) {
        return switch (facing) {
            case DOWN, UP -> partial(4, 5) || partial(2, 3);
            case NORTH, SOUTH -> partial(4, 5) || partial(0, 1);
            case WEST, EAST -> partial(0, 1) || partial(2, 3);
        };
    }

    private boolean partial(int min, int max) {
        return this.shape[min] >= 1.0E-4F || this.shape[max] <= 0.9999F;
    }

    private static int axis(JsonModelDirection facing) {
        return switch (facing) {
            case DOWN, UP -> 0;
            case NORTH, SOUTH -> 1;
            case WEST, EAST -> 2;
        };
    }

    static int blend(int a, int b, int c, int center) {
        if (a == 0) a = center;
        if (b == 0) b = center;
        if (c == 0) c = center;
        return ((a + b + c + center) >> 2) & 0xFF00FF;
    }

    private static int blend(int a, int b, int c, int d, float wa, float wb, float wc, float wd) {
        int sky =
                (int)
                        ((a >> 16 & 255) * wa
                                + (b >> 16 & 255) * wb
                                + (c >> 16 & 255) * wc
                                + (d >> 16 & 255) * wd)
                        & 255;
        int block = (int) ((a & 255) * wa + (b & 255) * wb + (c & 255) * wc + (d & 255) * wd) & 255;
        return sky << 16 | block;
    }
}

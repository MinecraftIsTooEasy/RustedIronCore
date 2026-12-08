package moddedmite.rustedironcore.api.model.blockbench;

public final class BlockbenchMatrix {

    public static final BlockbenchMatrix IDENTITY =
            new BlockbenchMatrix(new double[]{1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1});
    private final double[] values;

    private BlockbenchMatrix(double[] values) {
        this.values = values;
    }

    public static BlockbenchMatrix of(double[] values) {
        if (values.length != 16)
            throw new IllegalArgumentException("A model matrix requires 16 values");
        for (double value : values)
            if (!Double.isFinite(value))
                throw new IllegalArgumentException("Non-finite model matrix");
        return new BlockbenchMatrix(values.clone());
    }

    public static BlockbenchMatrix transform(
            BlockbenchVector origin,
            BlockbenchVector translation,
            BlockbenchQuaternion q,
            BlockbenchVector scale) {
        double x = q.x(), y = q.y(), z = q.z(), w = q.w();
        double[] m = {
                (1 - 2 * (y * y + z * z)) * scale.x(),
                2 * (x * y + z * w) * scale.x(),
                2 * (x * z - y * w) * scale.x(),
                0,
                2 * (x * y - z * w) * scale.y(),
                (1 - 2 * (x * x + z * z)) * scale.y(),
                2 * (y * z + x * w) * scale.y(),
                0,
                2 * (x * z + y * w) * scale.z(),
                2 * (y * z - x * w) * scale.z(),
                (1 - 2 * (x * x + y * y)) * scale.z(),
                0,
                0,
                0,
                0,
                1
        };
        m[12] =
                origin.x()
                        + translation.x()
                        - m[0] * origin.x()
                        - m[4] * origin.y()
                        - m[8] * origin.z();
        m[13] =
                origin.y()
                        + translation.y()
                        - m[1] * origin.x()
                        - m[5] * origin.y()
                        - m[9] * origin.z();
        m[14] =
                origin.z()
                        + translation.z()
                        - m[2] * origin.x()
                        - m[6] * origin.y()
                        - m[10] * origin.z();
        return new BlockbenchMatrix(m);
    }

    public BlockbenchMatrix multiply(BlockbenchMatrix other) {
        double[] result = new double[16];
        for (int c = 0; c < 4; c++)
            for (int r = 0; r < 4; r++)
                for (int k = 0; k < 4; k++)
                    result[c * 4 + r] += values[k * 4 + r] * other.values[c * 4 + k];
        return new BlockbenchMatrix(result);
    }

    public BlockbenchVector transform(BlockbenchVector p) {
        return new BlockbenchVector(
                values[0] * p.x() + values[4] * p.y() + values[8] * p.z() + values[12],
                values[1] * p.x() + values[5] * p.y() + values[9] * p.z() + values[13],
                values[2] * p.x() + values[6] * p.y() + values[10] * p.z() + values[14]);
    }

    /**
     * Applies the linear transform (w=0), including the weighted skin normal transform.
     */
    public BlockbenchVector transformDirection(BlockbenchVector p) {
        return new BlockbenchVector(
                values[0] * p.x() + values[4] * p.y() + values[8] * p.z(),
                values[1] * p.x() + values[5] * p.y() + values[9] * p.z(),
                values[2] * p.x() + values[6] * p.y() + values[10] * p.z());
    }

    /**
     * Inverse transpose of the linear transform, as used by THREE's normal matrix.
     */
    public BlockbenchVector transformNormal(BlockbenchVector normal) {
        double[] m = values;
        BlockbenchVector a = new BlockbenchVector(m[0], m[1], m[2]);
        BlockbenchVector b = new BlockbenchVector(m[4], m[5], m[6]);
        BlockbenchVector c = new BlockbenchVector(m[8], m[9], m[10]);
        double determinant = a.dot(b.cross(c));
        if (determinant == 0) return BlockbenchVector.ZERO;
        return b.cross(c)
                .multiply(normal.x())
                .add(c.cross(a).multiply(normal.y()))
                .add(a.cross(b).multiply(normal.z()))
                .multiply(1 / determinant)
                .normalize();
    }

    public BlockbenchVector inverseTransform(BlockbenchVector point) {
        double[] m = values;
        BlockbenchVector a = new BlockbenchVector(m[0], m[1], m[2]);
        BlockbenchVector b = new BlockbenchVector(m[4], m[5], m[6]);
        BlockbenchVector c = new BlockbenchVector(m[8], m[9], m[10]);
        BlockbenchVector p = point.subtract(new BlockbenchVector(m[12], m[13], m[14]));
        double determinant = a.dot(b.cross(c));
        if (determinant == 0) throw new IllegalStateException("Singular model transform");
        return new BlockbenchVector(p.dot(b.cross(c)), p.dot(c.cross(a)), p.dot(a.cross(b)))
                .multiply(1 / determinant);
    }

    public double[] values() {
        return values.clone();
    }

    public BlockbenchMatrix inverse() {
        BlockbenchVector origin = inverseTransform(BlockbenchVector.ZERO);
        BlockbenchVector x = inverseTransform(new BlockbenchVector(1, 0, 0)).subtract(origin);
        BlockbenchVector y = inverseTransform(new BlockbenchVector(0, 1, 0)).subtract(origin);
        BlockbenchVector z = inverseTransform(new BlockbenchVector(0, 0, 1)).subtract(origin);
        return of(
                new double[]{
                        x.x(),
                        x.y(),
                        x.z(),
                        0,
                        y.x(),
                        y.y(),
                        y.z(),
                        0,
                        z.x(),
                        z.y(),
                        z.z(),
                        0,
                        origin.x(),
                        origin.y(),
                        origin.z(),
                        1
                });
    }

    /**
     * Object3D.getWorldQuaternion uses Matrix4.decompose, including parent scale.
     */
    public BlockbenchQuaternion rotation() {
        double[] m = values;
        double sx = Math.sqrt(m[0] * m[0] + m[1] * m[1] + m[2] * m[2]);
        double sy = Math.sqrt(m[4] * m[4] + m[5] * m[5] + m[6] * m[6]);
        double sz = Math.sqrt(m[8] * m[8] + m[9] * m[9] + m[10] * m[10]);
        if (m[0] * (m[5] * m[10] - m[9] * m[6])
                - m[4] * (m[1] * m[10] - m[9] * m[2])
                + m[8] * (m[1] * m[6] - m[5] * m[2])
                < 0) sx = -sx;
        double a = m[0] / sx,
                b = m[4] / sy,
                c = m[8] / sz,
                d = m[1] / sx,
                e = m[5] / sy,
                f = m[9] / sz,
                g = m[2] / sx,
                h = m[6] / sy,
                i = m[10] / sz;
        double trace = a + e + i, s;
        if (trace > 0) {
            s = 0.5 / Math.sqrt(trace + 1);
            return new BlockbenchQuaternion((h - f) * s, (c - g) * s, (d - b) * s, 0.25 / s);
        }
        if (a > e && a > i) {
            s = 2 * Math.sqrt(1 + a - e - i);
            return new BlockbenchQuaternion(0.25 * s, (b + d) / s, (c + g) / s, (h - f) / s);
        }
        if (e > i) {
            s = 2 * Math.sqrt(1 + e - a - i);
            return new BlockbenchQuaternion((b + d) / s, 0.25 * s, (f + h) / s, (c - g) / s);
        }
        s = 2 * Math.sqrt(1 + i - a - e);
        return new BlockbenchQuaternion((c + g) / s, (f + h) / s, 0.25 * s, (d - b) / s);
    }
}

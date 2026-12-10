package moddedmite.rustedironcore.api.math;

/**
 * Immutable double-precision 4-by-4 matrix in column-major storage, acting on column vectors.
 * Translation occupies indices 12, 13 and 14. Geometry operations assume an affine matrix with
 * bottom row (0, 0, 0, 1); they do not perform perspective division. Units and axes belong to the
 * caller, with no model coordinate conversion. Instances and their backing arrays are independent
 * of caller-owned arrays and can be shared across threads without a graphics context or registration.
 * Object arguments must be non-null, otherwise a {@link NullPointerException} is thrown.
 * Returned objects are never null. Non-finite vector results throw {@link IllegalArgumentException};
 * matrix multiplication and construction from transforms do not validate arithmetic overflow.
 */
public final class Matrix4 {

    /** The identity affine transform. */
    public static final Matrix4 IDENTITY =
            new Matrix4(new double[]{1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1});
    private final double[] values;

    private Matrix4(double[] values) {
        this.values = values;
    }

    /**
     * Copies 16 finite values in column-major order. The affine bottom row is not validated.
     * @param values non-null array; subsequent changes to it do not affect this matrix
     * @return independent matrix
     * @throws IllegalArgumentException if the array length is not 16 or a value is non-finite
     */
    public static Matrix4 of(double[] values) {
        if (values.length != 16)
            throw new IllegalArgumentException("A matrix requires 16 values");
        for (double value : values)
            if (!Double.isFinite(value))
                throw new IllegalArgumentException("Non-finite matrix");
        return new Matrix4(values.clone());
    }

    /**
     * Constructs T(origin + translation) * R(q) * S(scale) * T(-origin).
     * The supplied pivot therefore maps to origin + translation.
     * @param origin non-null pivot in the same units as translation and input points
     * @param translation non-null displacement
     * @param q non-null unit rotation quaternion
     * @param scale non-null axis scale; negative and zero components are allowed
     * @return affine pivoted rotation-scale-translation transform
     */
    public static Matrix4 transform(
            Vector3 origin,
            Vector3 translation,
            Quaternion q,
            Vector3 scale) {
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
        return new Matrix4(m);
    }

    /**
     * Multiplies all 16 entries without mutating either operand.
     * @param other non-null right operand
     * @return this * other; other is applied first to column vectors
     */
    public Matrix4 multiply(Matrix4 other) {
        double[] result = new double[16];
        for (int c = 0; c < 4; c++)
            for (int r = 0; r < 4; r++)
                for (int k = 0; k < 4; k++)
                    result[c * 4 + r] += values[k * 4 + r] * other.values[c * 4 + k];
        return new Matrix4(result);
    }

    /**
     * Applies an affine transform to a point with homogeneous w=1, including translation.
     * @param p non-null point in this matrix's input units
     * @return transformed point, without perspective division
     */
    public Vector3 transform(Vector3 p) {
        return new Vector3(
                values[0] * p.x() + values[4] * p.y() + values[8] * p.z() + values[12],
                values[1] * p.x() + values[5] * p.y() + values[9] * p.z() + values[13],
                values[2] * p.x() + values[6] * p.y() + values[10] * p.z() + values[14]);
    }

    /**
     * Applies the linear transform with w=0, ignoring translation and preserving scale.
     * @param p non-null direction
     * @return transformed direction, without normalization
     */
    public Vector3 transformDirection(Vector3 p) {
        return new Vector3(
                values[0] * p.x() + values[4] * p.y() + values[8] * p.z(),
                values[1] * p.x() + values[5] * p.y() + values[9] * p.z(),
                values[2] * p.x() + values[6] * p.y() + values[10] * p.z());
    }

    /**
     * Applies the inverse transpose of the affine linear part, as in THREE's normal matrix.
     * @param normal non-null input normal
     * @return normalized transformed normal, or {@link Vector3#ZERO} for a singular linear
     *         transform or a zero-length result
     */
    public Vector3 transformNormal(Vector3 normal) {
        double[] m = values;
        Vector3 a = new Vector3(m[0], m[1], m[2]);
        Vector3 b = new Vector3(m[4], m[5], m[6]);
        Vector3 c = new Vector3(m[8], m[9], m[10]);
        double determinant = a.dot(b.cross(c));
        if (determinant == 0) return Vector3.ZERO;
        return b.cross(c)
                .multiply(normal.x())
                .add(c.cross(a).multiply(normal.y()))
                .add(a.cross(b).multiply(normal.z()))
                .multiply(1 / determinant)
                .normalize();
    }

    /**
     * Transforms a point by the inverse of this affine matrix.
     * @param point non-null point in output coordinates
     * @return point in input coordinates
     * @throws IllegalStateException if the linear determinant is exactly zero
     */
    public Vector3 inverseTransform(Vector3 point) {
        double[] m = values;
        Vector3 a = new Vector3(m[0], m[1], m[2]);
        Vector3 b = new Vector3(m[4], m[5], m[6]);
        Vector3 c = new Vector3(m[8], m[9], m[10]);
        Vector3 p = point.subtract(new Vector3(m[12], m[13], m[14]));
        double determinant = a.dot(b.cross(c));
        if (determinant == 0) throw new IllegalStateException("Singular affine transform");
        return new Vector3(p.dot(b.cross(c)), p.dot(c.cross(a)), p.dot(a.cross(b)))
                .multiply(1 / determinant);
    }

    /**
     * Copies the matrix entries for consumers such as graphics APIs.
     * @return new 16-element column-major array; modifying it does not affect this matrix
     */
    public double[] values() {
        return values.clone();
    }

    /**
     * Computes an affine inverse; arbitrary projective matrices are unsupported.
     * @return inverse affine matrix
     * @throws IllegalStateException if the linear determinant is exactly zero
     * @throws IllegalArgumentException if inverse components are non-finite
     */
    public Matrix4 inverse() {
        Vector3 origin = inverseTransform(Vector3.ZERO);
        Vector3 x = inverseTransform(new Vector3(1, 0, 0)).subtract(origin);
        Vector3 y = inverseTransform(new Vector3(0, 1, 0)).subtract(origin);
        Vector3 z = inverseTransform(new Vector3(0, 0, 1)).subtract(origin);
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
     * Extracts rotation by removing column scales, using THREE.Matrix4.decompose's convention.
     * Requires nonzero scales and no shear; a reflection is assigned to the X scale.
     * @return rotation quaternion; degenerate inputs may produce non-finite components
     */
    public Quaternion rotation() {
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
            return new Quaternion((h - f) * s, (c - g) * s, (d - b) * s, 0.25 / s);
        }
        if (a > e && a > i) {
            s = 2 * Math.sqrt(1 + a - e - i);
            return new Quaternion(0.25 * s, (b + d) / s, (c + g) / s, (h - f) / s);
        }
        if (e > i) {
            s = 2 * Math.sqrt(1 + e - a - i);
            return new Quaternion((b + d) / s, 0.25 * s, (f + h) / s, (c - g) / s);
        }
        s = 2 * Math.sqrt(1 + i - a - e);
        return new Quaternion((c + g) / s, (f + h) / s, 0.25 * s, (d - b) / s);
    }
}

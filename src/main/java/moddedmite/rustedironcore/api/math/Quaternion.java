package moddedmite.rustedironcore.api.math;

/**
 * Immutable double-precision quaternion, stored as (x, y, z, w).
 * Rotation operations require finite, unit-length quaternions. The canonical constructor stores
 * components as supplied, without validation or normalization; invalid inputs may yield non-finite
 * results or cause vector creation to throw {@link IllegalArgumentException}.
 * Euler angles use degrees and right-handed ZYX order: column vectors are rotated about X, then Y,
 * then Z. No model coordinate conversion is applied. Instances are safe to share across threads
 * and require no registration or graphics context. Object arguments must be non-null, otherwise
 * a {@link NullPointerException} is thrown. Returned objects are never null.
 *
 * @param x X imaginary component, supplied unchanged
 * @param y Y imaginary component, supplied unchanged
 * @param z Z imaginary component, supplied unchanged
 * @param w real component, supplied unchanged
 */
public record Quaternion(double x, double y, double z, double w) {

    /** The unit quaternion with no rotation. */
    public static final Quaternion IDENTITY = new Quaternion(0, 0, 0, 1);

    /**
     * Converts ZYX Euler angles to a unit quaternion.
     * @param degrees non-null finite X/Y/Z angles in degrees
     * @return corresponding rotation; complete turns have the same orientation
     */
    public static Quaternion fromEuler(Vector3 degrees) {
        double hx = Math.toRadians(degrees.x()) * 0.5,
                hy = Math.toRadians(degrees.y()) * 0.5,
                hz = Math.toRadians(degrees.z()) * 0.5;
        double a = Math.cos(hx),
                b = Math.sin(hx),
                c = Math.cos(hy),
                d = Math.sin(hy),
                e = Math.cos(hz),
                f = Math.sin(hz);
        return new Quaternion(
                b * c * e - a * d * f,
                a * d * e + b * c * f,
                a * c * f - b * d * e,
                a * c * e + b * d * f);
    }

    /**
     * Computes the Hamilton product without normalizing it.
     * @param q non-null right operand
     * @return this * q; for unit operands, q is applied first and this second
     */
    public Quaternion multiply(Quaternion q) {
        return new Quaternion(
                w * q.x + x * q.w + y * q.z - z * q.y,
                w * q.y - x * q.z + y * q.w + z * q.x,
                w * q.z + x * q.y - y * q.x + z * q.w,
                w * q.w - x * q.x - y * q.y - z * q.z);
    }

    /**
     * Returns the conjugate, which is the inverse of a unit quaternion.
     * @return conjugate (-x, -y, -z, w); no length correction is applied
     */
    public Quaternion inverse() {
        return new Quaternion(-x, -y, -z, w);
    }

    /**
     * Rotates a vector using this unit quaternion.
     * @param vector non-null input vector, in any consistent units
     * @return rotated vector in the same units
     */
    public Vector3 transform(Vector3 vector) {
        Vector3 axis = new Vector3(x, y, z);
        Vector3 cross = axis.cross(vector).multiply(2);
        return vector.add(cross.multiply(w)).add(axis.cross(cross));
    }

    /**
     * Computes the shortest rotation between unit directions, including opposite directions.
     * Uses THREE.Quaternion.setFromUnitVectors' antiparallel branch.
     * @param from non-null normalized, nonzero source direction
     * @param to non-null normalized, nonzero destination direction
     * @return unit quaternion rotating from toward to
     */
    public static Quaternion fromUnitVectors(Vector3 from, Vector3 to) {
        double r = from.dot(to) + 1;
        Vector3 axis;
        if (r < 1E-7) {
            r = 0;
            axis =
                    Math.abs(from.x()) > Math.abs(from.z())
                            ? new Vector3(-from.y(), from.x(), 0)
                            : new Vector3(0, -from.z(), from.y());
        } else axis = from.cross(to);
        double length = Math.sqrt(axis.dot(axis) + r * r);
        return new Quaternion(
                axis.x() / length, axis.y() / length, axis.z() / length, r / length);
    }

    /**
     * Extracts ZYX Euler angles from this unit quaternion.
     * @return angles in degrees; X/Z in [-180, 180], Y in [-90, 90];
     *         X is set to zero at the gimbal-lock branch, and full turns are not preserved
     */
    public Vector3 toEuler() {
        double m31 = 2 * (x * z - y * w), ry = Math.asin(Math.max(-1, Math.min(1, -m31)));
        double rx =
                Math.abs(m31) < 0.9999999
                        ? Math.atan2(2 * (y * z + x * w), 1 - 2 * (x * x + y * y))
                        : 0;
        double rz =
                Math.abs(m31) < 0.9999999
                        ? Math.atan2(2 * (x * y + z * w), 1 - 2 * (y * y + z * z))
                        : Math.atan2(-2 * (x * y - z * w), 1 - 2 * (x * x + z * z));
        return new Vector3(Math.toDegrees(rx), Math.toDegrees(ry), Math.toDegrees(rz));
    }

    /**
     * Interpolates unit rotations along the shortest arc and normalizes the result.
     * Almost equal rotations use normalized linear interpolation.
     * @param other non-null unit endpoint
     * @param t finite interpolation fraction; not clamped, so extrapolation is allowed
     * @return normalized interpolated rotation
     */
    public Quaternion slerp(Quaternion other, double t) {
        double dot = x * other.x + y * other.y + z * other.z + w * other.w;
        double sign = dot < 0 ? -1 : 1;
        dot = Math.abs(dot);
        double a = 1 - t, b = t;
        if (dot < 0.999999) {
            double angle = Math.acos(Math.min(1, dot));
            a = Math.sin((1 - t) * angle) / Math.sin(angle);
            b = Math.sin(t * angle) / Math.sin(angle);
        }
        double nx = a * x + b * other.x * sign,
                ny = a * y + b * other.y * sign,
                nz = a * z + b * other.z * sign,
                nw = a * w + b * other.w * sign;
        double length = Math.sqrt(nx * nx + ny * ny + nz * nz + nw * nw);
        return new Quaternion(nx / length, ny / length, nz / length, nw / length);
    }
}

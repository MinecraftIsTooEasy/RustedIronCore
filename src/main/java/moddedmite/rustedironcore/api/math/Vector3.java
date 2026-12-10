package moddedmite.rustedironcore.api.math;

/**
 * Immutable three-component, double-precision vector with finite components.
 * Units and axis meanings belong to the caller; no model or game coordinate conversion is applied.
 * Instances can be shared across threads and require no registration or graphics context.
 * Operations never mutate either operand; operations producing a non-finite component throw
 * {@link IllegalArgumentException}. Vector arguments must be non-null, otherwise a
 * {@link NullPointerException} is thrown. Returned vectors are never null.
 *
 * @param x finite X component
 * @param y finite Y component
 * @param z finite Z component
 */
public record Vector3(double x, double y, double z) {

    /** The zero vector, also used for a zero-length normalized result. */
    public static final Vector3 ZERO = new Vector3(0, 0, 0);
    /** Unit scale along all three axes; this is not a unit-length direction. */
    public static final Vector3 ONE = new Vector3(1, 1, 1);

    /**
     * Creates a vector without changing its units or axes.
     * @param x finite X component
     * @param y finite Y component
     * @param z finite Z component
     * @throws IllegalArgumentException if any component is NaN or infinite
     */
    public Vector3 {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z))
            throw new IllegalArgumentException("Non-finite vector");
    }

    /**
     * Selects a component. The existing fallback for any index other than 0 or 1 is Z.
     * @param axis 0 for X, 1 for Y, otherwise Z (normally 2)
     * @return selected component
     */
    public double component(int axis) {
        return axis == 0 ? x : axis == 1 ? y : z;
    }

    /**
     * Adds corresponding components.
     * @param other non-null addend in the same units
     * @return vector sum
     */
    public Vector3 add(Vector3 other) {
        return new Vector3(x + other.x, y + other.y, z + other.z);
    }

    /**
     * Subtracts corresponding components.
     * @param other non-null subtrahend in the same units
     * @return this minus other
     */
    public Vector3 subtract(Vector3 other) {
        return add(other.multiply(-1));
    }

    /**
     * Computes the scalar dot product; floating-point overflow is not clamped.
     * @param other non-null vector
     * @return dot product
     */
    public double dot(Vector3 other) {
        return x * other.x + y * other.y + z * other.z;
    }

    /**
     * Computes the right-handed cross product.
     * @param other non-null vector
     * @return this cross other
     */
    public Vector3 cross(Vector3 other) {
        return new Vector3(
                y * other.z - z * other.y, z * other.x - x * other.z, x * other.y - y * other.x);
    }

    /**
     * Computes Euclidean length using double arithmetic without overflow compensation.
     * @return non-negative length, possibly infinite for very large components
     */
    public double length() {
        return Math.sqrt(dot(this));
    }

    /**
     * Divides by length without changing this vector.
     * @return normalized vector, or {@link #ZERO} when length is zero
     */
    public Vector3 normalize() {
        double length = length();
        return length == 0 ? ZERO : multiply(1 / length);
    }

    /**
     * Linearly interpolates, or extrapolates when amount is outside [0, 1].
     * @param other non-null endpoint in the same units
     * @param amount interpolation fraction; not clamped
     * @return interpolated vector
     */
    public Vector3 lerp(Vector3 other, double amount) {
        return add(other.subtract(this).multiply(amount));
    }

    /**
     * Multiplies each component by a scalar.
     * @param factor scalar multiplier
     * @return scaled vector
     */
    public Vector3 multiply(double factor) {
        return new Vector3(x * factor, y * factor, z * factor);
    }

    /**
     * Multiplies corresponding components, for example to apply an axis scale.
     * @param other non-null component multipliers
     * @return component-wise product
     */
    public Vector3 multiply(Vector3 other) {
        return new Vector3(x * other.x, y * other.y, z * other.z);
    }
}

package moddedmite.rustedironcore.api.model.blockbench;

public record BlockbenchVector(double x, double y, double z) {

    public static final BlockbenchVector ZERO = new BlockbenchVector(0, 0, 0);
    public static final BlockbenchVector ONE = new BlockbenchVector(1, 1, 1);

    public BlockbenchVector {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z))
            throw new IllegalArgumentException("Non-finite model vector");
    }

    public double component(int axis) {
        return axis == 0 ? x : axis == 1 ? y : z;
    }

    public BlockbenchVector add(BlockbenchVector other) {
        return new BlockbenchVector(x + other.x, y + other.y, z + other.z);
    }

    public BlockbenchVector subtract(BlockbenchVector other) {
        return add(other.multiply(-1));
    }

    public double dot(BlockbenchVector other) {
        return x * other.x + y * other.y + z * other.z;
    }

    public BlockbenchVector cross(BlockbenchVector other) {
        return new BlockbenchVector(
                y * other.z - z * other.y, z * other.x - x * other.z, x * other.y - y * other.x);
    }

    public double length() {
        return Math.sqrt(dot(this));
    }

    public BlockbenchVector normalize() {
        double length = length();
        return length == 0 ? ZERO : multiply(1 / length);
    }

    public BlockbenchVector lerp(BlockbenchVector other, double amount) {
        return add(other.subtract(this).multiply(amount));
    }

    public BlockbenchVector multiply(double factor) {
        return new BlockbenchVector(x * factor, y * factor, z * factor);
    }

    public BlockbenchVector multiply(BlockbenchVector other) {
        return new BlockbenchVector(x * other.x, y * other.y, z * other.z);
    }
}

package moddedmite.rustedironcore.api.model.blockbench;

public record BlockbenchQuaternion(double x, double y, double z, double w) {

    public static final BlockbenchQuaternion IDENTITY = new BlockbenchQuaternion(0, 0, 0, 1);

    public static BlockbenchQuaternion fromEuler(BlockbenchVector degrees) {
        // Blockbench's bone-rig Euler order is ZYX; angles remain unwrapped in
        // Euler interpolation, so a 0..360 spinner does not take a short path.
        double hx = Math.toRadians(degrees.x()) * 0.5,
                hy = Math.toRadians(degrees.y()) * 0.5,
                hz = Math.toRadians(degrees.z()) * 0.5;
        double a = Math.cos(hx),
                b = Math.sin(hx),
                c = Math.cos(hy),
                d = Math.sin(hy),
                e = Math.cos(hz),
                f = Math.sin(hz);
        return new BlockbenchQuaternion(
                b * c * e - a * d * f,
                a * d * e + b * c * f,
                a * c * f - b * d * e,
                a * c * e + b * d * f);
    }

    public BlockbenchQuaternion multiply(BlockbenchQuaternion q) {
        return new BlockbenchQuaternion(
                w * q.x + x * q.w + y * q.z - z * q.y,
                w * q.y - x * q.z + y * q.w + z * q.x,
                w * q.z + x * q.y - y * q.x + z * q.w,
                w * q.w - x * q.x - y * q.y - z * q.z);
    }

    public BlockbenchQuaternion inverse() {
        return new BlockbenchQuaternion(-x, -y, -z, w);
    }

    public BlockbenchVector transform(BlockbenchVector vector) {
        BlockbenchVector axis = new BlockbenchVector(x, y, z);
        BlockbenchVector cross = axis.cross(vector).multiply(2);
        return vector.add(cross.multiply(w)).add(axis.cross(cross));
    }

    /**
     * THREE.Quaternion.setFromUnitVectors, including its antiparallel branch.
     */
    public static BlockbenchQuaternion fromUnitVectors(BlockbenchVector from, BlockbenchVector to) {
        double r = from.dot(to) + 1;
        BlockbenchVector axis;
        if (r < 1E-7) {
            r = 0;
            axis =
                    Math.abs(from.x()) > Math.abs(from.z())
                            ? new BlockbenchVector(-from.y(), from.x(), 0)
                            : new BlockbenchVector(0, -from.z(), from.y());
        } else axis = from.cross(to);
        double length = Math.sqrt(axis.dot(axis) + r * r);
        return new BlockbenchQuaternion(
                axis.x() / length, axis.y() / length, axis.z() / length, r / length);
    }

    public BlockbenchVector toEuler() {
        double m31 = 2 * (x * z - y * w), ry = Math.asin(Math.max(-1, Math.min(1, -m31)));
        double rx =
                Math.abs(m31) < 0.9999999
                        ? Math.atan2(2 * (y * z + x * w), 1 - 2 * (x * x + y * y))
                        : 0;
        double rz =
                Math.abs(m31) < 0.9999999
                        ? Math.atan2(2 * (x * y + z * w), 1 - 2 * (y * y + z * z))
                        : Math.atan2(-2 * (x * y - z * w), 1 - 2 * (x * x + z * z));
        return new BlockbenchVector(Math.toDegrees(rx), Math.toDegrees(ry), Math.toDegrees(rz));
    }

    public BlockbenchQuaternion slerp(BlockbenchQuaternion other, double t) {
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
        return new BlockbenchQuaternion(nx / length, ny / length, nz / length, nw / length);
    }
}

package moddedmite.rustedironcore.api.model.blockbench;

import java.util.Set;

/**
 * BoundingBox's collision/hitbox data. Editor guide lines never become visible model faces.
 */
public record BlockbenchBoundingBox(
        String nodeId,
        BlockbenchVector from,
        BlockbenchVector to,
        Set<String> functions,
        BlockbenchMatrix transform) {

    public BlockbenchBoundingBox {
        functions = Set.copyOf(functions);
    }

    public boolean contains(BlockbenchVector point) {
        BlockbenchVector p = transform.inverseTransform(point);
        return p.x() >= from.x()
                && p.x() <= to.x()
                && p.y() >= from.y()
                && p.y() <= to.y()
                && p.z() >= from.z()
                && p.z() <= to.z();
    }

    /**
     * Returns segment fraction, or positive infinity on a miss; transforms retain rotated boxes.
     */
    public double intersect(BlockbenchVector start, BlockbenchVector end) {
        BlockbenchVector a = transform.inverseTransform(start),
                b = transform.inverseTransform(end),
                delta = b.subtract(a);
        double near = 0, far = 1;
        for (int axis = 0; axis < 3; axis++) {
            double origin = a.component(axis), direction = delta.component(axis);
            if (direction == 0) {
                if (origin < from.component(axis) || origin > to.component(axis))
                    return Double.POSITIVE_INFINITY;
                continue;
            }
            double first = (from.component(axis) - origin) / direction,
                    second = (to.component(axis) - origin) / direction;
            near = Math.max(near, Math.min(first, second));
            far = Math.min(far, Math.max(first, second));
            if (near > far) return Double.POSITIVE_INFINITY;
        }
        return near;
    }

    /**
     * Conservative AABB for broad-phase collision; exact hit tests use the original box above.
     */
    public BlockbenchBoundingBox bounds() {
        double[]
                min =
                {
                        Double.POSITIVE_INFINITY,
                        Double.POSITIVE_INFINITY,
                        Double.POSITIVE_INFINITY
                },
                max =
                        {
                                Double.NEGATIVE_INFINITY,
                                Double.NEGATIVE_INFINITY,
                                Double.NEGATIVE_INFINITY
                        };
        for (int i = 0; i < 8; i++) {
            BlockbenchVector p =
                    transform.transform(
                            new BlockbenchVector(
                                    (i & 1) == 0 ? from.x() : to.x(),
                                    (i & 2) == 0 ? from.y() : to.y(),
                                    (i & 4) == 0 ? from.z() : to.z()));
            for (int axis = 0; axis < 3; axis++) {
                min[axis] = Math.min(min[axis], p.component(axis));
                max[axis] = Math.max(max[axis], p.component(axis));
            }
        }
        return new BlockbenchBoundingBox(
                nodeId,
                new BlockbenchVector(min[0], min[1], min[2]),
                new BlockbenchVector(max[0], max[1], max[2]),
                functions,
                BlockbenchMatrix.IDENTITY);
    }
}

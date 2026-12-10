# Shared math types

[Simplified Chinese](../../zh-CN/core/math.md) | [Documentation index](../README.md)

`moddedmite.rustedironcore.api.math` provides immutable double-precision `Vector3`, `Quaternion`, and `Matrix4`. The package has no Minecraft, model-format, resource, or OpenGL dependency. Values can be shared across client/server threads without initialization; operations return results without mutating inputs.

## Conventions

| Type | Contract |
| --- | --- |
| `Vector3` | Three finite doubles; units and axis meanings belong to the caller. It can also hold UV or other three-component data. |
| `Quaternion` | `(x, y, z, w)` components. Rotation operations require finite unit quaternions; direct construction does not validate or normalize. |
| `Matrix4` | Column-major storage acting on column vectors; translation at indices 12-14. Geometry/inverse methods assume affine matrices with bottom row `(0, 0, 0, 1)`. |

Euler angles use degrees and right-handed ZYX order: X, then Y, then Z for column vectors. `left.multiply(right)` applies `right` first. Pivoted transform construction is `T(origin + translation) * R * S * T(-origin)`.

The math layer does not convert pixels, world units, or model axes. `HumanoidPose` uses native model pixels; the Blockbench adapter owns its conversion. For full-turn animation, interpolate unwrapped Euler angles before converting to a quaternion; shortest-arc `slerp` cannot retain revolution counts.

## Example

Save as `MathExample.java`. Run `main` from ordinary Java code without starting the game or a render thread:

```java
import moddedmite.rustedironcore.api.math.Matrix4;
import moddedmite.rustedironcore.api.math.Quaternion;
import moddedmite.rustedironcore.api.math.Vector3;

public final class MathExample {

    public static void main(String[] args) {
        Vector3 pivot = new Vector3(0, 8, 0);
        Matrix4 matrix = Matrix4.transform(pivot, new Vector3(2, 0, 0),
                Quaternion.fromEuler(new Vector3(0, 0, 90)), Vector3.ONE);

        Vector3 point = new Vector3(1, 8, 0);
        Vector3 transformed = matrix.transform(point); // approximately (2, 9, 0)
        Vector3 restored = matrix.inverseTransform(transformed); // approximately (1, 8, 0)
        Vector3 normal = matrix.transformNormal(new Vector3(1, 0, 0)); // approximately (0, 1, 0)
        System.out.println(transformed);
        System.out.println(restored);
        System.out.println(normal);
    }
}
```

## Limits and exceptions

- Object inputs must be non-null (`NullPointerException` otherwise); returned objects are non-null.
- `Vector3` rejects NaN/infinite components and non-finite vector results with `IllegalArgumentException`. Normalizing a zero vector returns `ZERO`. `component(0/1/2)` selects X/Y/Z; other indices retain the existing Z fallback.
- `Quaternion` construction does not validate components. `inverse()` is a conjugate and only equals the inverse for unit quaternions. `fromUnitVectors` requires normalized, nonzero directions. Invalid inputs may yield non-finite values or fail vector validation.
- `Matrix4.of` copies exactly 16 finite values; `values()` also returns a copy. The bottom row is not validated. Multiplication/transform construction do not add overflow checks. Perspective division and general projective inverses are unsupported.
- `inverse()` / `inverseTransform()` throw `IllegalStateException` for exactly zero linear determinant; `transformNormal()` returns zero for that case. `rotation()` requires nonzero scale and no shear; reflections are assigned to negative X scale.
- Interpolation fractions are not clamped to `[0, 1]`. Floating-point rounding and overflow follow the individual double-precision operations.

These types replace the development names `BlockbenchVector`, `BlockbenchQuaternion`, and `BlockbenchMatrix` without changing the computations. Update imports/types and recompile consumers of affected method signatures; do not mix old and new development binaries.

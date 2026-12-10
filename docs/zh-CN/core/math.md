# 通用数学类型

[English](../../en/core/math.md) | [中文文档目录](../README.md)

`moddedmite.rustedironcore.api.math` 提供不可变、双精度的 `Vector3`、`Quaternion` 和 `Matrix4`。它们供人体姿态、模型运行时和其他调用方共同使用，不依赖 Minecraft、Blockbench、资源加载或 OpenGL。客户端与服务端均可直接调用，无需注册或初始化；值可跨线程共享。运算返回结果，不修改输入。

## 约定

| 类型 | 约定 |
| --- | --- |
| `Vector3` | 三个有限 `double` 分量；单位与坐标轴由调用方决定。也可用作 UV 等三分量数据。 |
| `Quaternion` | 分量顺序为 `(x, y, z, w)`；旋转运算要求有限单位四元数，构造器不自动校验或归一化。 |
| `Matrix4` | 列主序存储，作用于列向量；平移位于数组下标 12、13、14。几何与求逆方法要求仿射矩阵，末行为 `(0, 0, 0, 1)`。 |

`Quaternion.fromEuler` / `toEuler` 使用角度制与右手 ZYX 顺序：对列向量先应用 X，再 Y，再 Z。`left.multiply(right)` 先应用 `right`，再应用 `left`。`Matrix4.transform(origin, translation, rotation, scale)` 表示 `T(origin + translation) * R * S * T(-origin)`。

数学层不决定像素、世界单位、原生模型与 Blockbench 坐标的换算。`HumanoidPose` 中的矩阵仍以原生模型像素为单位；Blockbench 坐标转换继续由其适配器处理。动画中的整圈旋转仍须插值未折叠的 Euler 角，再转成四元数；四元数 `slerp` 沿最短路径，不能保存转了几圈。

## 使用示例

保存为 `MathExample.java`；可以直接在普通 Java 代码中调用 `main`，无需启动游戏或渲染线程：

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
        Vector3 transformed = matrix.transform(point); // 约为 (2, 9, 0)
        Vector3 restored = matrix.inverseTransform(transformed); // 约为 (1, 8, 0)
        Vector3 normal = matrix.transformNormal(new Vector3(1, 0, 0)); // 约为 (0, 1, 0)
        System.out.println(transformed);
        System.out.println(restored);
        System.out.println(normal);
    }
}
```

## 边界与异常

- 对象参数必须非 null，否则抛出 `NullPointerException`。返回对象均非 null。
- `Vector3` 的构造与向量结果若含 NaN/无穷大，抛出 `IllegalArgumentException`；`normalize()` 对零长度返回 `ZERO`。`component(0/1/2)` 对应 X/Y/Z，其他索引沿用返回 Z 的规则。
- `Quaternion` 的直接构造不验证分量；`inverse()` 返回共轭，仅对单位四元数等于逆。`fromUnitVectors` 要求两个方向均已归一化且非零。无效输入可能产生非有限结果或触发向量校验异常。
- `Matrix4.of` 要求恰好 16 个有限值并复制数组，`values()` 也返回副本；`of` 不检查末行。乘法及变换构造不额外检查浮点溢出。不支持透视除法或通用投影矩阵求逆。
- `inverse()` / `inverseTransform()` 对线性行列式恰好为零的矩阵抛出 `IllegalStateException`；`transformNormal()` 对此返回零向量。`rotation()` 要求非零缩放且无剪切，反射按 X 轴负缩放分解。
- 插值参数不截断到 `[0, 1]`；浮点误差与溢出按各方法的 Java 双精度运算处理。

这些类型由开发中的 `BlockbenchVector`、`BlockbenchQuaternion`、`BlockbenchMatrix` 迁移而来，计算保持一致。接入旧开发构建的源码需更新 import 和类型名，并重新编译；涉及这些类型的方法签名也已同步迁移，不与旧构建混用。

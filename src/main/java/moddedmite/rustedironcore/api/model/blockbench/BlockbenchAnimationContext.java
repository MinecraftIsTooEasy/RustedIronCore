package moddedmite.rustedironcore.api.model.blockbench;

import moddedmite.rustedironcore.api.math.Matrix4;
import moddedmite.rustedironcore.api.math.Quaternion;
import moddedmite.rustedironcore.api.math.Vector3;

import net.minecraft.Entity;
import net.minecraft.World;

import java.util.function.Supplier;

/**
 * World/command context using the same model-to-world transform as the host renderer.
 *
 * @param world        host world; server functions use this world
 * @param entity       host/command executor, or null for a block-entity host
 * @param modelToWorld current matrix supplier in block units, including host-owned transforms
 */
public record BlockbenchAnimationContext(
        World world, Entity entity, Supplier<Matrix4> modelToWorld) {

    /**
     * Uses an entity's live position/pitch/yaw; custom renderer transforms must be supplied separately.
     */
    public static BlockbenchAnimationContext of(Entity entity) {
        return new BlockbenchAnimationContext(
                entity.worldObj,
                entity,
                () ->
                        Matrix4.transform(
                                Vector3.ZERO,
                                new Vector3(entity.posX, entity.posY, entity.posZ),
                                Quaternion.fromEuler(
                                        new Vector3(
                                                entity.rotationPitch, -entity.rotationYaw, 0)),
                                Vector3.ONE));
    }

    /**
     * Converts a posed node origin to world blocks; null selects the host matrix directly.
     */
    public Matrix4 nodeMatrix(BlockbenchPose pose, BlockbenchNode node) {
        if (node == null) return modelToWorld.get();
        double[] matrix = pose.matrix(node.id()).values();
        for (int i = 12; i < 15; i++) matrix[i] /= 16;
        return modelToWorld
                .get()
                .multiply(Matrix4.of(matrix))
                .multiply(
                        Matrix4.transform(
                                Vector3.ZERO,
                                node.origin().multiply(1.0 / 16),
                                Quaternion.IDENTITY,
                                Vector3.ONE));
    }
}

package moddedmite.rustedironcore.api.model.blockbench;

import moddedmite.rustedironcore.api.math.Matrix4;
import moddedmite.rustedironcore.api.math.Quaternion;
import moddedmite.rustedironcore.api.math.Vector3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Immutable evaluated rig; coordinates stay in Blockbench pixels until vertex emission.
 */
public final class BlockbenchPose {

    private final Map<String, Matrix4> matrices;
    private final Map<String, Boolean> visibility;
    private final Map<String, Matrix4> localMatrices;
    private final Map<String, List<? extends BlockbenchPrimitive>> geometry = new HashMap<>();

    synchronized List<? extends BlockbenchPrimitive> cachedGeometry(
            BlockbenchNode node, Supplier<List<? extends BlockbenchPrimitive>> bake) {
        return this.geometry.computeIfAbsent(node.id(), ignored -> List.copyOf(bake.get()));
    }

    BlockbenchPose(Map<String, Matrix4> matrices, Map<String, Boolean> visibility,
                   Map<String, Matrix4> localMatrices) {
        this.matrices = Map.copyOf(matrices);
        this.visibility = Map.copyOf(visibility);
        this.localMatrices = Map.copyOf(localMatrices);
    }

    Matrix4 localMatrix(String node) {
        return this.localMatrices.get(node);
    }

    /**
     * Samples one named clip in seconds, or the bind pose when {@code animationName} is null.
     */
    public static BlockbenchPose evaluate(
            BlockbenchModel model,
            String animationName,
            double elapsedSeconds,
            BlockbenchExpressionEvaluator evaluator) {
        BlockbenchAnimation animation =
                animationName == null ? null : model.animations().get(animationName);
        if (animationName != null && animation == null)
            throw new IllegalArgumentException("Unknown animation: " + animationName);
        return evaluate(
                model,
                animation == null
                        ? List.of()
                        : List.of(new BlockbenchAnimationSample(animationName, elapsedSeconds, 1)),
                evaluator);
    }

    /**
     * Blends ordered layers and applies IK without executing timeline events.
     */
    public static BlockbenchPose evaluate(
            BlockbenchModel model,
            List<BlockbenchAnimationSample> layers,
            BlockbenchExpressionEvaluator evaluator) {
        BlockbenchPoseBuilder builder = new BlockbenchPoseBuilder(model);
        List<BlockbenchAnimation> animations = new ArrayList<>();
        List<Double> times = new ArrayList<>();
        List<BlockbenchAnimationSample> active = new ArrayList<>();
        for (BlockbenchAnimationSample layer : layers) {
            BlockbenchAnimation animation = model.animations().get(layer.animation());
            if (animation == null)
                throw new IllegalArgumentException("Unknown animation: " + layer.animation());
            double time = animation.sampleTime(layer.elapsedSeconds(), evaluator);
            if (time < 0) continue;
            animations.add(animation);
            times.add(time);
            active.add(layer);
        }
        // Animator.stackAnimations evaluates every parent layer before any child layers.
        for (BlockbenchNode node : builder.hierarchy()) {
            for (int i = 0; i < active.size(); i++) {
                Quaternion parent =
                        node.parent() == null
                                ? Quaternion.IDENTITY
                                : builder.matrix(node.parent()).rotation();
                builder.set(
                        node.id(),
                        animations
                                .get(i)
                                .apply(
                                        node,
                                        times.get(i),
                                        evaluator,
                                        active.get(i).weight(),
                                        builder.transform(node.id()),
                                        parent));
            }
        }
        BlockbenchInverseKinematics.apply(builder, active);
        return builder.build();
    }

    /**
     * Returns the posed node transform in pixel units; an unknown UUID throws.
     */
    public Matrix4 matrix(String nodeId) {
        Matrix4 matrix = matrices.get(nodeId);
        if (matrix == null) throw new IllegalArgumentException("Unknown pose node: " + nodeId);
        return matrix;
    }

    /**
     * Returns the evaluated visibility; an unknown UUID is not visible.
     */
    public boolean isVisible(String nodeId) {
        return visibility.getOrDefault(nodeId, false);
    }

    public Matrix4 objectMatrix(BlockbenchNode node) {
        return matrix(node.id())
                .multiply(
                        Matrix4.transform(
                                Vector3.ZERO,
                                node.origin(),
                                Quaternion.IDENTITY,
                                Vector3.ONE));
    }
}

package moddedmite.rustedironcore.api.model.blockbench;

/**
 * An ordered layer in Blockbench's additive/override animation stack.
 */
public record BlockbenchAnimationSample(String animation, double elapsedSeconds, double weight) {

    public BlockbenchAnimationSample {
        if (!Double.isFinite(elapsedSeconds) || !Double.isFinite(weight))
            throw new IllegalArgumentException("Invalid animation layer");
    }
}

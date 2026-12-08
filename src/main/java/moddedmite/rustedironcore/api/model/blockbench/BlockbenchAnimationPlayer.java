package moddedmite.rustedironcore.api.model.blockbench;

import com.google.gson.JsonParser;

import net.minecraft.NBTTagCompound;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * Per-host playback state; shared model definitions never retain a rig's clock or effects.
 * Times are seconds. Advance once per host tick and sample poses during rendering; do not advance
 * from both callbacks. Confine each instance to its owning thread and close it on host removal.
 */
public final class BlockbenchAnimationPlayer implements AutoCloseable {

    private final BlockbenchModel model;
    private final BlockbenchExpressionEvaluator evaluator;
    private final Consumer<BlockbenchAnimationEvent> effects;
    private final BlockbenchEffectHandler effectHandler;
    private String animation;
    private double elapsed;
    private double speed = 1;
    private boolean playing;
    private boolean firstFrame;
    private boolean paused;

    /**
     * Creates default Molang/effects without world context; world-dependent effects need context.
     */
    public BlockbenchAnimationPlayer(BlockbenchModel model) {
        this(model, (BlockbenchAnimationContext) null);
    }

    /**
     * Creates instance-owned default expressions/effects; {@code context} may be null for previews.
     */
    public BlockbenchAnimationPlayer(BlockbenchModel model, BlockbenchAnimationContext context) {
        this(model, new BlockbenchEffectRuntime(model, new MolangRuntime(model), context));
    }

    private BlockbenchAnimationPlayer(BlockbenchModel model, BlockbenchEffectRuntime runtime) {
        this(model, runtime.expressions(), runtime, runtime);
    }

    /**
     * Uses caller-supplied expressions/events and adopts effects lifecycle when supported.
     */
    public BlockbenchAnimationPlayer(
            BlockbenchModel model,
            BlockbenchExpressionEvaluator evaluator,
            Consumer<BlockbenchAnimationEvent> effects) {
        this(
                model,
                evaluator,
                effects,
                effects instanceof BlockbenchEffectHandler handler ? handler : null);
    }

    public BlockbenchAnimationPlayer(
            BlockbenchModel model,
            BlockbenchExpressionEvaluator evaluator,
            Consumer<BlockbenchAnimationEvent> effects,
            BlockbenchEffectHandler effectHandler) {
        this.model = Objects.requireNonNull(model);
        this.evaluator = Objects.requireNonNull(evaluator);
        this.effects = Objects.requireNonNull(effects);
        this.effectHandler = effectHandler;
        if (effectHandler instanceof BlockbenchEffectRuntime runtime) runtime.attach(this::pose);
    }

    /**
     * Restarts a named clip at zero and clears previous sounds/emitters, even for the same clip.
     * The first advance dispatches zero-time events.
     *
     * @throws IllegalArgumentException if no clip has this name
     */
    public void play(String name) {
        if (!model.animations().containsKey(name))
            throw new IllegalArgumentException("Unknown animation: " + name);
        this.animation = name;
        this.elapsed = 0;
        this.playing = true;
        this.firstFrame = true;
        this.paused = false;
        if (effectHandler != null) effectHandler.close();
    }

    /**
     * Freezes playback and pauses effects without discarding the selected clip or its clock.
     */
    public void pause() {
        if (effectHandler != null) effectHandler.pause();
        this.playing = false;
        this.paused = true;
    }

    /**
     * Resumes the selected clip/effects; does not select a clip after {@link #stop()}.
     */
    public void resume() {
        if (effectHandler != null) effectHandler.resume();
        if (this.animation != null) this.playing = true;
        this.paused = false;
    }

    /**
     * Clears the selected clip, resets its clock and releases this instance's sounds/emitters.
     */
    public void stop() {
        if (effectHandler != null) effectHandler.close();
        this.animation = null;
        this.elapsed = 0;
        this.playing = false;
        this.paused = false;
    }

    /**
     * Whether the clock advances; false after pause, stop or completion of a non-looping clip.
     */
    public boolean isPlaying() {
        return playing;
    }

    /**
     * Absolute clip clock before loop remapping, in seconds.
     */
    public double elapsedSeconds() {
        return elapsed;
    }

    /**
     * Selected clip name, or null before play/after stop; completion retains the selected name.
     */
    public String animation() {
        return animation;
    }

    /**
     * Writes playback state and default Molang variables into a host-owned dedicated compound.
     */
    public void writeToNBT(NBTTagCompound data) {
        if (animation != null) data.setString("animation", animation);
        data.setDouble("elapsed", elapsed);
        data.setDouble("speed", speed);
        data.setBoolean("playing", playing);
        data.setBoolean("paused", paused);
        data.setBoolean("first_frame", firstFrame);
        if (evaluator instanceof MolangRuntime runtime)
            data.setString("variables", runtime.saveVariables().toString());
    }

    /**
     * Restores state after clearing old effects; rejects unknown clips and invalid saved clocks.
     */
    public void readFromNBT(NBTTagCompound data) {
        stop();
        if (data.hasKey("animation")) {
            String name = data.getString("animation");
            if (!model.animations().containsKey(name))
                throw new IllegalArgumentException("Unknown saved animation: " + name);
            animation = name;
        }
        elapsed = data.getDouble("elapsed");
        if (!Double.isFinite(elapsed) || elapsed < 0)
            throw new IllegalArgumentException("Invalid saved animation clock");
        setSpeed(data.hasKey("speed") ? data.getDouble("speed") : 1);
        playing = animation != null && data.getBoolean("playing");
        paused = data.getBoolean("paused");
        firstFrame = data.getBoolean("first_frame");
        if (evaluator instanceof MolangRuntime runtime && data.hasKey("variables"))
            runtime.restoreVariables(
                    new JsonParser().parse(data.getString("variables")).getAsJsonObject());
    }

    public BlockbenchExpressionEvaluator expressions() {
        return evaluator;
    }

    /**
     * Sets a finite, non-negative playback multiplier; zero leaves the clip selected.
     */
    public void setSpeed(double speed) {
        if (!Double.isFinite(speed) || speed < 0)
            throw new IllegalArgumentException("Animation speed must be finite and non-negative");
        this.speed = speed;
        if (effectHandler != null) effectHandler.setSpeed(speed);
    }

    /**
     * Sets an absolute, finite, non-negative time in seconds without executing skipped events.
     * Clears existing sounds/emitters and retains the current play/pause status.
     */
    public void seek(double seconds) {
        if (!Double.isFinite(seconds) || seconds < 0)
            throw new IllegalArgumentException("Invalid animation time");
        this.elapsed = seconds;
        if (effectHandler != null) effectHandler.close();
        this.firstFrame = false;
    }

    /**
     * Advances by a finite, non-negative delta in seconds and dispatches crossed timeline events.
     */
    public void advance(double seconds) {
        if (!Double.isFinite(seconds) || seconds < 0)
            throw new IllegalArgumentException("Invalid animation delta");
        if (!paused && animation != null && effectHandler != null)
            effectHandler.advance(seconds * speed);
        if (!playing || animation == null) return;
        BlockbenchAnimation clip = model.animations().get(animation);
        double previous = elapsed;
        elapsed += seconds * speed;
        if (evaluator instanceof MolangRuntime runtime)
            runtime.set("query.delta_time", seconds * speed);
        clip.visitEvents(previous, elapsed, firstFrame, evaluator, effects);
        firstFrame = false;
        if (!clip.loopMode().equals("loop") && clip.isFinished(elapsed, evaluator)) playing = false;
    }

    /**
     * Samples the current clock without advancing it or dispatching timeline events.
     */
    public BlockbenchPose pose() {
        return BlockbenchPose.evaluate(model, animation, elapsed, evaluator);
    }

    /**
     * Samples a render delta beyond the current tick without firing gameplay effects twice.
     * Pass {@code partialTick / 20.0}, not raw partial ticks; the playback speed is applied here.
     */
    public BlockbenchPose pose(double partialSeconds) {
        if (!Double.isFinite(partialSeconds) || partialSeconds < 0)
            throw new IllegalArgumentException("Invalid render delta");
        return BlockbenchPose.evaluate(
                model, animation, elapsed + (playing ? partialSeconds * speed : 0), evaluator);
    }

    /**
     * Stops this player and releases its effects, leaving the shared model/texture cache intact.
     */
    @Override
    public void close() {
        stop();
    }
}

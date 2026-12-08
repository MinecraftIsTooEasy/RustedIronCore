package moddedmite.rustedironcore.api.model.blockbench;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Instance-owned Blockbench/Bedrock controller state, clocks, transitions and cross-fades.
 * All time values are seconds. Advance once per tick, then sample without advancing from render.
 * Close when the host is removed; a controller is not shared across entities or threads.
 */
public final class BlockbenchAnimationController implements AutoCloseable {

    private final BlockbenchModel model;
    private final MolangRuntime expressions;
    private final Consumer<BlockbenchAnimationEvent> effects;
    private final Map<String, JsonObject> states = new LinkedHashMap<>();
    private final Map<String, String> stateNames = new LinkedHashMap<>();
    private final Map<String, String> animations = new LinkedHashMap<>();
    private final String initial;
    private String current, previous;
    private double clock, stateStart, previousStart;
    private boolean started, firstFrame = true;

    /**
     * Selects a controller by project name/UUID with default effects and no world context.
     */
    public BlockbenchAnimationController(BlockbenchModel model, String name) {
        this(model, name, (BlockbenchAnimationContext) null);
    }

    public BlockbenchAnimationController(
            BlockbenchModel model, String name, BlockbenchAnimationContext context) {
        this(model, name, new BlockbenchEffectRuntime(model, new MolangRuntime(model), context));
    }

    private BlockbenchAnimationController(
            BlockbenchModel model, String name, BlockbenchEffectRuntime runtime) {
        this(model, name, runtime.expressions(), runtime);
    }

    public BlockbenchAnimationController(
            BlockbenchModel model,
            String name,
            MolangRuntime expressions,
            Consumer<BlockbenchAnimationEvent> effects) {
        this.model = model;
        this.expressions = expressions;
        this.effects = effects;
        JsonObject definition = null;
        for (JsonElement element :
                BlockbenchModelLoader.array(model.data(), "animation_controllers")) {
            JsonObject candidate = element.getAsJsonObject();
            if (name.equals(BlockbenchModelLoader.string(candidate, "name", ""))
                    || name.equals(BlockbenchModelLoader.string(candidate, "uuid", "")))
                definition = candidate;
        }
        if (definition == null)
            throw new IllegalArgumentException("Unknown animation controller: " + name);
        JsonElement all = definition.get("states");
        if (all.isJsonArray()) {
            for (JsonElement element : all.getAsJsonArray()) {
                JsonObject state = element.getAsJsonObject();
                addState(
                        BlockbenchModelLoader.string(
                                state, "uuid", state.get("name").getAsString()),
                        state);
            }
        } else {
            for (var entry : all.getAsJsonObject().entrySet())
                addState(entry.getKey(), entry.getValue().getAsJsonObject());
        }
        if (states.isEmpty())
            throw new IllegalArgumentException("Animation controller has no states");
        initial =
                resolveState(
                        BlockbenchModelLoader.string(
                                definition,
                                "initial_state",
                                stateNames.containsKey("default")
                                        ? "default"
                                        : states.keySet().iterator().next()));
        current = initial;
        for (BlockbenchAnimation animation : model.animations().values()) {
            animations.put(animation.name(), animation.name());
            animations.put(animation.id(), animation.name());
            String shortName = animation.name().substring(animation.name().lastIndexOf('.') + 1);
            animations.putIfAbsent(shortName, animation.name());
        }
        expressions.bind("query.state_time", this::stateTime);
        expressions.bind("query.life_time", () -> clock);
        expressions.bind("query.time_stamp", () -> Math.floor(clock * 20));
        expressions.bind("query.all_animations_finished", () -> finished(true));
        expressions.bind("query.any_animation_finished", () -> finished(false));
        if (effects instanceof BlockbenchEffectRuntime runtime) runtime.attach(this::pose);
    }

    private void addState(String id, JsonObject state) {
        states.put(id, state);
        stateNames.put(BlockbenchModelLoader.string(state, "name", id), id);
    }

    private String resolveState(String id) {
        String resolved = states.containsKey(id) ? id : stateNames.get(id);
        if (resolved == null) throw new IllegalArgumentException("Unknown controller state: " + id);
        return resolved;
    }

    public String state() {
        return BlockbenchModelLoader.string(states.get(current), "name", current);
    }

    /**
     * Elapsed seconds in the current state, reset on transition.
     */
    public double stateTime() {
        return clock - stateStart;
    }

    public MolangRuntime expressions() {
        return expressions;
    }

    /**
     * Exits the active state, clears effects and restores the initial state before its next entry.
     */
    public void reset() {
        if (started) runScript(states.get(current), "on_exit");
        if (effects instanceof BlockbenchEffectHandler handler) handler.close();
        clock = stateStart = previousStart = 0;
        current = initial;
        previous = null;
        started = false;
        firstFrame = true;
    }

    /**
     * Advances a finite, non-negative delta and runs state entry/exit scripts and crossed events.
     */
    public void advance(double seconds) {
        if (!Double.isFinite(seconds) || seconds < 0)
            throw new IllegalArgumentException("Invalid controller delta");
        if (!started) {
            started = true;
            enter();
        }
        double before = clock;
        clock += seconds;
        if (effects instanceof BlockbenchEffectHandler handler) handler.advance(seconds);
        expressions.set("query.delta_time", seconds);
        dispatchClips(current, before - stateStart, clock - stateStart, firstFrame);
        if (previous != null && blend() < 1)
            dispatchClips(previous, before - previousStart, clock - previousStart, false);
        firstFrame = false;
        JsonObject state = states.get(current);
        for (JsonElement element : BlockbenchModelLoader.array(state, "transitions")) {
            JsonObject transition = element.getAsJsonObject();
            String target, condition;
            if (transition.has("target")) {
                target = transition.get("target").getAsString();
                condition = BlockbenchModelLoader.string(transition, "condition", "0");
            } else {
                var entry = transition.entrySet().iterator().next();
                target = entry.getKey();
                condition = entry.getValue().getAsString();
            }
            if (expressions.evaluate(condition, stateTime()) == 0) continue;
            String resolved = resolveState(target);
            if (resolved.equals(current)) break;
            runScript(state, "on_exit");
            effects.accept(
                    new BlockbenchAnimationEvent(current, "controller_exit", stateTime(), state));
            previous = current;
            previousStart = stateStart;
            current = resolved;
            stateStart = clock;
            firstFrame = true;
            enter();
            break;
        }
        if (previous != null && blend() >= 1) previous = null;
    }

    private void enter() {
        JsonObject state = states.get(current);
        runScript(state, "on_entry");
        for (String field : List.of("sounds", "sound_effects", "particles", "particle_effects"))
            for (JsonElement effect : BlockbenchModelLoader.array(state, field))
                effects.accept(
                        new BlockbenchAnimationEvent(
                                current,
                                field.startsWith("sound") ? "sound" : "particle",
                                0,
                                effect.getAsJsonObject()));
    }

    private void runScript(JsonObject state, String field) {
        if (!state.has(field)) return;
        JsonElement script = state.get(field);
        if (script.isJsonArray()) {
            for (JsonElement line : script.getAsJsonArray())
                expressions.evaluate(line.getAsString(), stateTime());
        } else if (!script.getAsString().isBlank())
            expressions.evaluate(script.getAsString(), stateTime());
    }

    private void dispatchClips(String state, double from, double to, boolean first) {
        for (BlockbenchAnimationSample sample : samples(state, to, 1))
            model.animations()
                    .get(sample.animation())
                    .visitEvents(from, to, first, expressions, effects);
    }

    private double finished(boolean all) {
        List<BlockbenchAnimationSample> samples = samples(current, stateTime(), 1);
        return (all
                ? samples.stream()
                .allMatch(
                        s ->
                        stateTime()
                        > model.animations()
                                .get(s.animation())
                                .lengthInSeconds())
                : samples.stream()
                .anyMatch(
                        s ->
                        stateTime()
                        > model.animations()
                                .get(s.animation())
                                .lengthInSeconds()))
                ? 1
                : 0;
    }

    private List<BlockbenchAnimationSample> samples(String state, double time, double weight) {
        List<BlockbenchAnimationSample> samples = new ArrayList<>();
        for (JsonElement element : BlockbenchModelLoader.array(states.get(state), "animations")) {
            String reference, blend = "";
            if (element.isJsonPrimitive()) reference = element.getAsString();
            else {
                JsonObject entry = element.getAsJsonObject();
                if (entry.has("animation")) {
                    reference = entry.get("animation").getAsString();
                    blend = BlockbenchModelLoader.string(entry, "blend_value", "");
                } else {
                    var first = entry.entrySet().iterator().next();
                    reference = first.getKey();
                    blend = first.getValue().getAsString();
                }
            }
            String animation = animations.get(reference);
            if (animation == null)
                continue; // Blockbench permits unresolved entries in controller states.
            samples.add(
                    new BlockbenchAnimationSample(
                            animation,
                            time,
                            weight * (blend.isBlank() ? 1 : expressions.evaluate(blend, time))));
        }
        return samples;
    }

    private double blend() {
        if (previous == null) return 1;
        JsonObject state = states.get(previous);
        JsonElement transition = state.get("blend_transition");
        if (transition == null) return 1;
        double duration;
        JsonObject curve =
                state.has("blend_transition_curve")
                        ? state.getAsJsonObject("blend_transition_curve")
                        : null;
        if (transition.isJsonObject()) {
            duration =
                    transition.getAsJsonObject().entrySet().stream()
                            .mapToDouble(e -> Double.parseDouble(e.getKey()))
                            .max()
                            .orElse(0);
            curve = new JsonObject();
            for (var e : transition.getAsJsonObject().entrySet())
                curve.add(Double.toString(Double.parseDouble(e.getKey()) / duration), e.getValue());
        } else duration = transition.getAsDouble();
        double progress = duration <= 0 ? 1 : Math.max(0, Math.min(1, stateTime() / duration));
        if (curve == null || curve.entrySet().size() < 2) return progress;
        double before = Double.NEGATIVE_INFINITY, after = Double.POSITIVE_INFINITY, a = 0, b = 0;
        for (var entry : curve.entrySet()) {
            double time = Double.parseDouble(entry.getKey());
            if (time <= progress && time > before) {
                before = time;
                a = entry.getValue().getAsDouble();
            }
            if (time >= progress && time < after) {
                after = time;
                b = entry.getValue().getAsDouble();
            }
        }
        if (!Double.isFinite(before)) return 1 - b;
        if (!Double.isFinite(after) || before == after) return 1 - a;
        return 1 - (a + (b - a) * (progress - before) / (after - before));
    }

    public BlockbenchPose pose() {
        double blend = blend();
        List<BlockbenchAnimationSample> layers =
                new ArrayList<>(samples(current, stateTime(), blend));
        if (previous != null && blend < 1)
            layers.addAll(samples(previous, clock - previousStart, 1 - blend));
        return BlockbenchPose.evaluate(model, layers, expressions);
    }

    @Override
    public void close() {
        if (started) runScript(states.get(current), "on_exit");
        if (effects instanceof BlockbenchEffectHandler handler) handler.close();
        started = false;
    }
}

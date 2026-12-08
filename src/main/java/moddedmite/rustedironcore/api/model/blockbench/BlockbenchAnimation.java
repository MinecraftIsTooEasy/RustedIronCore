package moddedmite.rustedironcore.api.model.blockbench;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Blockbench timeline interpolation, including AJ's destination-keyframe easing.
 */
public final class BlockbenchAnimation {

    private final String id, name, loop, weight, startDelay, loopDelay, timeUpdate;
    private final boolean override;
    private final double length;
    private final boolean legacyAxes;
    private final Map<String, JsonObject> tracks;
    private final List<BlockbenchAnimationEvent> events;
    private final Set<String> excludedNodes;
    private final Map<JsonObject, Map<String, List<JsonObject>>> channelKeys =
            new IdentityHashMap<>();

    private BlockbenchAnimation(
            String name,
            String loop,
            double length,
            boolean legacyAxes,
            Map<String, JsonObject> tracks,
            List<BlockbenchAnimationEvent> events,
            JsonObject source) {
        this.name = name;
        this.id = BlockbenchModelLoader.string(source, "uuid", name);
        this.override = source.has("override") && source.get("override").getAsBoolean();
        this.loop = loop;
        this.length = length;
        this.legacyAxes = legacyAxes;
        this.tracks = Map.copyOf(tracks);
        for (JsonObject track : tracks.values()) {
            Map<String, List<JsonObject>> channels = new HashMap<>();
            for (var key : BlockbenchModelLoader.array(track, "keyframes")) {
                JsonObject frame = key.getAsJsonObject();
                channels.computeIfAbsent(
                                frame.get("channel").getAsString(), ignored -> new ArrayList<>())
                        .add(frame);
            }
            channels.values()
                    .forEach(
                            keys ->
                                    keys.sort(
                                            Comparator.comparingDouble(
                                                    k -> k.get("time").getAsDouble())));
            channelKeys.put(track, channels);
        }
        this.events = List.copyOf(events);
        this.weight = BlockbenchModelLoader.string(source, "blend_weight", "");
        this.startDelay = BlockbenchModelLoader.string(source, "start_delay", "");
        this.loopDelay = BlockbenchModelLoader.string(source, "loop_delay", "");
        this.timeUpdate = BlockbenchModelLoader.string(source, "anim_time_update", "");
        Set<String> excluded = new HashSet<>();
        for (var value : BlockbenchModelLoader.array(source, "excluded_nodes"))
            excluded.add(value.getAsString());
        this.excludedNodes = Set.copyOf(excluded);
    }

    static BlockbenchAnimation read(JsonObject source, boolean legacyAxes) {
        String name = BlockbenchModelLoader.string(source, "name", "");
        if (name.isEmpty()) throw new IllegalArgumentException("Unnamed Blockbench animation");
        String loop = BlockbenchModelLoader.string(source, "loop", "once");
        if (!List.of("once", "hold", "loop").contains(loop))
            throw new IllegalArgumentException("Unknown loop mode: " + loop);
        double length = source.has("length") ? source.get("length").getAsDouble() : 0;
        if (!Double.isFinite(length) || length < 0)
            throw new IllegalArgumentException("Invalid animation length");
        Map<String, JsonObject> tracks = new HashMap<>();
        List<BlockbenchAnimationEvent> events = new ArrayList<>();
        if (source.has("animators"))
            for (var entry : source.getAsJsonObject("animators").entrySet()) {
                JsonObject track = BlockbenchModelLoader.copy(entry.getValue().getAsJsonObject());
                for (var element : BlockbenchModelLoader.array(track, "keyframes")) {
                    JsonObject key = element.getAsJsonObject();
                    double time = key.get("time").getAsDouble();
                    if (!Double.isFinite(time) || time < 0)
                        throw new IllegalArgumentException("Invalid keyframe time");
                    String channel = key.get("channel").getAsString();
                    if (!List.of("position", "rotation", "scale").contains(channel))
                        events.add(
                                new BlockbenchAnimationEvent(entry.getKey(), channel, time, key));
                    // Blockbench retains BoneAnimator tracks whose group was deleted. Preview
                    // evaluates only existing outliner nodes; orphan transforms stay inert.
                    String interpolation =
                            BlockbenchModelLoader.string(key, "interpolation", "linear");
                    if (!List.of("linear", "step", "catmullrom", "bezier").contains(interpolation))
                        throw new IllegalArgumentException(
                                "Unknown interpolation: " + interpolation);
                }
                tracks.put(entry.getKey(), track);
            }
        List<BlockbenchAnimationEvent> repeated = new ArrayList<>(events);
        for (BlockbenchAnimationEvent event : events) {
            JsonObject key = event.data();
            JsonArray data = BlockbenchModelLoader.array(key, "data_points");
            if (!event.channel().equals("function") || data.size() == 0) continue;
            JsonObject point = data.get(0).getAsJsonObject();
            if (!point.has("repeat") || !point.get("repeat").getAsBoolean()) continue;
            int frequency =
                    point.has("repeat_frequency") ? point.get("repeat_frequency").getAsInt() : 1;
            int duration =
                    point.has("repeat_duration") ? point.get("repeat_duration").getAsInt() : 0;
            if (frequency < 1 || duration < 0)
                throw new IllegalArgumentException(
                        "Invalid Animated Java repeating function timing");
            double end = duration == 0 ? length : Math.min(length, event.time() + duration / 20.0);
            double next =
                    events.stream()
                            .filter(
                                    e ->
                                            e.animator().equals(event.animator())
                                                    && e.channel().equals("function")
                                                    && e.time() > event.time())
                            .mapToDouble(BlockbenchAnimationEvent::time)
                            .min()
                            .orElse(Double.POSITIVE_INFINITY);
            for (double time = event.time() + frequency / 20.0;
                 time <= end + 1E-9 && time < next - 1E-9;
                 time += frequency / 20.0) {
                if (loop.equals("loop") && event.time() == 0 && Math.abs(time - length) < 1E-9)
                    continue;
                repeated.add(
                        new BlockbenchAnimationEvent(event.animator(), event.channel(), time, key));
            }
        }
        repeated.sort(
                Comparator.comparingDouble(BlockbenchAnimationEvent::time)
                        .thenComparingInt(e -> effectOrder(e.channel())));
        return new BlockbenchAnimation(name, loop, length, legacyAxes, tracks, repeated, source);
    }

    private static int effectOrder(String channel) {
        return switch (channel) {
            case "variant" -> 0;
            case "texture_slot" -> 1;
            case "function" -> 2;
            default -> 3;
        };
    }

    public String name() {
        return name;
    }

    public String id() {
        return id;
    }

    boolean hasTrack(String nodeId) {
        return tracks.containsKey(nodeId)
                && !excludedNodes.contains(nodeId)
                && BlockbenchModelLoader.array(tracks.get(nodeId), "keyframes").size() > 0;
    }

    public String loopMode() {
        return loop;
    }

    public double lengthInSeconds() {
        return length;
    }

    public List<BlockbenchAnimationEvent> events() {
        return events;
    }

    boolean isFinished(double elapsed, BlockbenchExpressionEvaluator evaluator) {
        elapsed = clock(elapsed, evaluator);
        double start =
                startDelay.isEmpty() ? 0 : Math.max(0, evaluator.evaluate(startDelay, elapsed));
        return elapsed >= start + length;
    }

    void visitEvents(
            double previous,
            double current,
            boolean first,
            BlockbenchExpressionEvaluator evaluator,
            Consumer<BlockbenchAnimationEvent> consumer) {
        if (events.isEmpty()) return;
        previous = clock(previous, evaluator);
        current = clock(current, evaluator);
        double start =
                startDelay.isEmpty() ? 0 : Math.max(0, evaluator.evaluate(startDelay, current));
        double delay =
                loopDelay.isEmpty() ? 0 : Math.max(0, evaluator.evaluate(loopDelay, current));
        double period = length + delay;
        long from =
                loop.equals("loop") && period > 0
                        ? Math.max(0, (long) Math.floor((previous - start) / period))
                        : 0;
        long to =
                loop.equals("loop") && period > 0
                        ? Math.max(0, (long) Math.floor((current - start) / period))
                        : 0;
        for (long cycle = from; cycle <= to; cycle++)
            for (BlockbenchAnimationEvent event : events) {
                double at = start + cycle * period + event.time();
                if (at > previous && at <= current || first && at == previous && at <= current)
                    consumer.accept(event);
            }
    }

    public double sampleTime(double elapsed, BlockbenchExpressionEvaluator evaluator) {
        elapsed = clock(elapsed, evaluator);
        double start =
                startDelay.isEmpty() ? 0 : Math.max(0, evaluator.evaluate(startDelay, elapsed));
        if (elapsed < start) return -1;
        double time = elapsed - start;
        if (length == 0) return 0;
        if (loop.equals("loop")) {
            double delay =
                    loopDelay.isEmpty() ? 0 : Math.max(0, evaluator.evaluate(loopDelay, time));
            return Math.min(length, time % (length + delay));
        }
        return time > length ? loop.equals("hold") ? length : -1 : time;
    }

    BlockbenchTransform transform(
            BlockbenchNode node, double time, BlockbenchExpressionEvaluator evaluator) {
        return apply(
                node,
                time,
                evaluator,
                1,
                new BlockbenchTransform(
                        BlockbenchVector.ZERO,
                        BlockbenchQuaternion.fromEuler(node.rotation()),
                        node.restScale(),
                        false),
                BlockbenchQuaternion.IDENTITY);
    }

    BlockbenchTransform apply(
            BlockbenchNode node,
            double time,
            BlockbenchExpressionEvaluator evaluator,
            double layerWeight,
            BlockbenchTransform previous,
            BlockbenchQuaternion parentRotation) {
        JsonObject track =
                time < 0 || excludedNodes.contains(node.id()) ? null : tracks.get(node.id());
        if (track == null) return previous;
        if (node.isInteraction()) {
            BlockbenchVector position =
                    keys(track, "position").isEmpty()
                            ? previous.position()
                            : sample(track, "position", time, evaluator, BlockbenchVector.ZERO)
                            .multiply(layerWeight);
            // InteractionAnimator exposes position/functions only; dimensions are static source
            // data.
            return new BlockbenchTransform(
                    position, parentRotation.inverse(), node.restScale(), false);
        }
        boolean display =
                node.type().endsWith(":vanilla_item_display")
                        || node.type().endsWith(":vanilla_block_display")
                        || node.type().endsWith(":text_display");
        boolean reset = override && node.type().equals("group");
        double multiplier =
                layerWeight
                        * (weight.isEmpty() ? 1 : Math.max(0, evaluator.evaluate(weight, time)));
        BlockbenchVector position = display ? BlockbenchVector.ZERO : previous.position(),
                scale = previous.scale();
        BlockbenchQuaternion q =
                display ? BlockbenchQuaternion.fromEuler(node.rotation()) : previous.rotation();
        if (track != null) {
            if (!keys(track, "position").isEmpty()) {
                if (reset || display) position = BlockbenchVector.ZERO;
                position =
                        position.add(
                                sample(track, "position", time, evaluator, BlockbenchVector.ZERO)
                                        .multiply(multiplier));
            }
            if (!keys(track, "rotation").isEmpty()) {
                BlockbenchVector rotation = reset || display ? node.rotation() : q.toEuler();
                BlockbenchVector sampled =
                        sample(track, "rotation", time, evaluator, BlockbenchVector.ZERO);
                if (track.has("quaternion_interpolation")
                        && track.get("quaternion_interpolation").getAsBoolean())
                    sampled =
                            sampleQuaternion(track, node, time, evaluator, 1)
                                    .toEuler()
                                    .subtract(node.rotation());
                q = BlockbenchQuaternion.fromEuler(rotation.add(sampled.multiply(multiplier)));
            }
            if (!keys(track, "scale").isEmpty()) {
                if (reset || display) scale = node.restScale();
                // VanillaItemDisplayAnimator replaces fix_scale; block/text displays multiply it.
                if (node.type().endsWith(":vanilla_item_display")) scale = BlockbenchVector.ONE;
                BlockbenchVector sampled =
                        sample(track, "scale", time, evaluator, BlockbenchVector.ONE);
                scale =
                        scale.multiply(
                                new BlockbenchVector(
                                        nonzero(1 + (sampled.x() - 1) * multiplier),
                                        nonzero(1 + (sampled.y() - 1) * multiplier),
                                        nonzero(1 + (sampled.z() - 1) * multiplier)));
            }
        }
        boolean global =
                track != null
                        && track.has("rotation_global")
                        && track.get("rotation_global").getAsBoolean();
        if (global && !node.type().equals("armature_bone"))
            q = parentRotation.inverse().multiply(q);
        return new BlockbenchTransform(position, q, scale, false);
    }

    private double clock(double elapsed, BlockbenchExpressionEvaluator evaluator) {
        return timeUpdate.isEmpty() ? elapsed : evaluator.evaluate(timeUpdate, elapsed);
    }

    private BlockbenchQuaternion sampleQuaternion(
            JsonObject track,
            BlockbenchNode node,
            double time,
            BlockbenchExpressionEvaluator evaluator,
            double weight) {
        List<JsonObject> keys = keys(track, "rotation");
        if (keys.isEmpty()) return BlockbenchQuaternion.fromEuler(node.rotation());
        int next = next(keys, time);
        JsonObject a = keys.get(Math.max(0, next - 1)),
                b = keys.get(Math.min(keys.size() - 1, next));
        boolean exactAfter = Math.abs(b.get("time").getAsDouble() - time) < 1.0 / 1200;
        boolean exactBefore = Math.abs(a.get("time").getAsDouble() - time) < 1.0 / 1200;
        if (exactAfter) a = b;
        else if (exactBefore) b = a;
        boolean beforeFirst = next == 0;
        double t =
                a == b || beforeFirst || interpolation(a).equals("step")
                        ? 0
                        : clamp(
                        (time - a.get("time").getAsDouble())
                        / (b.get("time").getAsDouble()
                           - a.get("time").getAsDouble()));
        BlockbenchQuaternion rest = BlockbenchQuaternion.fromEuler(node.rotation());
        BlockbenchQuaternion qa =
                rest.multiply(
                        BlockbenchQuaternion.fromEuler(
                                value(
                                        a,
                                        !exactAfter && !exactBefore && !beforeFirst,
                                        "rotation",
                                        time,
                                        evaluator)));
        BlockbenchQuaternion qb =
                rest.multiply(
                        BlockbenchQuaternion.fromEuler(
                                value(b, false, "rotation", time, evaluator)));
        BlockbenchVector euler = qa.slerp(qb, t).toEuler();
        return BlockbenchQuaternion.fromEuler(
                node.rotation().add(euler.add(node.rotation().multiply(-1)).multiply(weight)));
    }

    private BlockbenchVector sample(
            JsonObject track,
            String channel,
            double time,
            BlockbenchExpressionEvaluator evaluator,
            BlockbenchVector fallback) {
        List<JsonObject> keys = keys(track, channel);
        if (keys.isEmpty()) return fallback;
        int next = next(keys, time);
        if (next < keys.size()
                && Math.abs(keys.get(next).get("time").getAsDouble() - time) < 1.0 / 1200)
            return value(keys.get(next), false, channel, time, evaluator);
        if (next == 0) return value(keys.get(0), false, channel, time, evaluator);
        JsonObject before = keys.get(next - 1);
        if (Math.abs(before.get("time").getAsDouble() - time) < 1.0 / 1200)
            return value(before, false, channel, time, evaluator);
        if (next == keys.size() || interpolation(before).equals("step"))
            return value(before, true, channel, time, evaluator);
        JsonObject after = keys.get(next);
        double t =
                (time - before.get("time").getAsDouble())
                        / (after.get("time").getAsDouble() - before.get("time").getAsDouble());
        double[] result = new double[3];
        for (int axis = 0; axis < 3; axis++) {
            if (interpolation(before).equals("linear")
                    && List.of("linear", "step").contains(interpolation(after))) {
                String easing = BlockbenchModelLoader.string(after, "easing", "linear");
                JsonArray arguments = BlockbenchModelLoader.array(after, "easingArgs");
                double arg =
                        arguments.size() > 0
                                ? arguments.get(0).getAsDouble()
                                : BlockbenchEasing.defaultArgument(easing);
                double amount = BlockbenchEasing.apply(easing, t, arg);
                // AJ's non-linear easing uses the first data point on both keys.
                double a =
                        value(before, easing.equals("linear"), channel, time, evaluator)
                                .component(axis);
                double b = value(after, false, channel, time, evaluator).component(axis);
                result[axis] = a + (b - a) * amount;
            } else if (interpolation(before).equals("catmullrom")
                    || interpolation(after).equals("catmullrom")) {
                JsonObject previous =
                        next >= 2
                                ? keys.get(next - 2)
                                : loop.equals("loop") && keys.size() >= 3
                                  ? keys.get(keys.size() - 2)
                                  : null;
                JsonObject following =
                        next + 1 < keys.size()
                                ? keys.get(next + 1)
                                : loop.equals("loop") && keys.size() >= 3 ? keys.get(1) : null;
                List<Double> points = new ArrayList<>();
                if (previous != null && points(before).size() == 1)
                    points.add(value(previous, true, channel, time, evaluator).component(axis));
                points.add(value(before, true, channel, time, evaluator).component(axis));
                points.add(value(after, false, channel, time, evaluator).component(axis));
                if (following != null && points(after).size() == 1)
                    points.add(value(following, false, channel, time, evaluator).component(axis));
                result[axis] =
                        spline(points, (t + (previous != null ? 1 : 0)) / (points.size() - 1));
            } else {
                result[axis] = bezier(before, after, axis, channel, t, time, evaluator);
            }
        }
        return new BlockbenchVector(result[0], result[1], result[2]);
    }

    private double bezier(
            JsonObject a,
            JsonObject b,
            int axis,
            String channel,
            double t,
            double time,
            BlockbenchExpressionEvaluator evaluator) {
        double start = a.get("time").getAsDouble(),
                end = b.get("time").getAsDouble(),
                gap = end - start;
        double av = value(a, true, channel, time, evaluator).component(axis),
                bv = value(b, false, channel, time, evaluator).component(axis);
        double ax =
                start + Math.max(0, Math.min(gap, handle(a, "bezier_right_time", axis, channel)));
        double bx = end + Math.max(-gap, Math.min(0, handle(b, "bezier_left_time", axis, channel)));
        double ay = av + handle(a, "bezier_right_value", axis, channel),
                by = bv + handle(b, "bezier_left_value", axis, channel);
        double target = start + gap * t,
                first = Double.POSITIVE_INFINITY,
                second = Double.POSITIVE_INFINITY,
                x1 = 0,
                y1 = 0,
                x2 = 0,
                y2 = 0;
        // Match Keyframe.getBezierLerp's 200-division sampling, including its
        // nearest-two-points interpolation rather than a different cubic solver.
        for (int i = 0; i <= 200; i++) {
            double u = i / 200.0, v = 1 - u;
            double x =
                    v * v * v * start + 3 * v * v * u * ax + 3 * v * u * u * bx + u * u * u * end;
            double y = v * v * v * av + 3 * v * v * u * ay + 3 * v * u * u * by + u * u * u * bv;
            double distance = Math.abs(x - target);
            if (distance < first) {
                second = first;
                x2 = x1;
                y2 = y1;
                first = distance;
                x1 = x;
                y1 = y;
            } else if (distance < second) {
                second = distance;
                x2 = x;
                y2 = y;
            }
        }
        return y1 + (y2 - y1) * clamp((target - x1) / (x2 - x1));
    }

    private double handle(JsonObject key, String field, int axis, String channel) {
        if (!interpolation(key).equals("bezier") || !key.has(field)) return 0;
        double value = key.getAsJsonArray(field).get(axis).getAsDouble();
        return field.endsWith("_value") && legacyAxes && inverted(channel, axis) ? -value : value;
    }

    private BlockbenchVector value(
            JsonObject key,
            boolean post,
            String channel,
            double time,
            BlockbenchExpressionEvaluator evaluator) {
        JsonArray points = points(key);
        JsonObject point = points.get(post ? points.size() - 1 : 0).getAsJsonObject();
        double[] result = new double[3];
        for (int axis = 0; axis < 3; axis++) {
            String field = axis == 0 ? "x" : axis == 1 ? "y" : "z";
            result[axis] =
                    evaluator.evaluate(
                            BlockbenchModelLoader.string(
                                    point, field, channel.equals("scale") ? "1" : "0"),
                            time);
            if (legacyAxes && inverted(channel, axis)) result[axis] = -result[axis];
        }
        return new BlockbenchVector(result[0], result[1], result[2]);
    }

    private static boolean inverted(String channel, int axis) {
        return axis == 0 && (channel.equals("position") || channel.equals("rotation"))
                || axis == 1 && channel.equals("rotation");
    }

    private static double nonzero(double v) {
        return v == 0 ? 0.00001 : v;
    }

    private static double clamp(double t) {
        return Math.max(0, Math.min(1, t));
    }

    private static JsonArray points(JsonObject key) {
        JsonArray p = BlockbenchModelLoader.array(key, "data_points");
        if (p.size() == 0)
            throw new IllegalArgumentException("Transform keyframe has no data_points");
        return p;
    }

    private static String interpolation(JsonObject key) {
        return BlockbenchModelLoader.string(key, "interpolation", "linear");
    }

    private static int next(List<JsonObject> keys, double time) {
        int i = 0;
        while (i < keys.size() && keys.get(i).get("time").getAsDouble() < time) i++;
        return i;
    }

    private List<JsonObject> keys(JsonObject track, String channel) {
        return channelKeys.get(track).getOrDefault(channel, List.of());
    }

    private static double spline(List<Double> p, double t) {
        double point = (p.size() - 1) * t;
        int i = (int) Math.floor(point);
        double u = point - i;
        double p0 = p.get(Math.max(0, Math.min(p.size() - 1, i - 1))),
                p1 = p.get(Math.max(0, Math.min(p.size() - 1, i)));
        double p2 = p.get(Math.min(p.size() - 1, i + 1)), p3 = p.get(Math.min(p.size() - 1, i + 2));
        double v0 = (p2 - p0) * 0.5, v1 = (p3 - p1) * 0.5;
        return (2 * p1 - 2 * p2 + v0 + v1) * u * u * u
                + (-3 * p1 + 3 * p2 - 2 * v0 - v1) * u * u
                + v0 * u
                + p1;
    }
}

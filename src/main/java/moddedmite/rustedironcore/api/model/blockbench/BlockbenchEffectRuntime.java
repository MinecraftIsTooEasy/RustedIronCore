package moddedmite.rustedironcore.api.model.blockbench;

import moddedmite.rustedironcore.api.math.Vector3;

import com.google.gson.JsonObject;

import moddedmite.rustedironcore.internal.client.render.ClientAnimationEffects;
import moddedmite.rustedironcore.internal.client.render.ClientMolangQueries;
import moddedmite.rustedironcore.internal.command.AnimationCommandSource;
import moddedmite.rustedironcore.internal.command.AnimationConditions;
import moddedmite.rustedironcore.internal.command.AnimationFunctions;

import net.minecraft.Entity;

import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Built-in timeline scripts, resource effects and server-authoritative AJ functions/conditions.
 */
public final class BlockbenchEffectRuntime implements BlockbenchEffectHandler {

    private final BlockbenchModel model;
    private final MolangRuntime expressions;
    private final BlockbenchAnimationContext context;
    private Supplier<BlockbenchPose> pose;
    private ClientAnimationEffects client;
    private double speed = 1;
    private Function<String, Entity> nodeEntities = ignored -> null;

    public void bindNodeEntities(Function<String, Entity> entities) {
        nodeEntities = entities;
    }

    public BlockbenchEffectRuntime(
            BlockbenchModel model, MolangRuntime expressions, BlockbenchAnimationContext context) {
        this.model = model;
        this.expressions = expressions;
        this.context = context;
        if (context != null && context.entity() != null) {
            expressions.bindEntity(context.entity());
            if (context.world().isRemote) ClientMolangQueries.bind(expressions, context.entity());
        }
    }

    void attach(Supplier<BlockbenchPose> pose) {
        this.pose = pose;
    }

    public MolangRuntime expressions() {
        return expressions;
    }

    private ClientAnimationEffects client() {
        if (client == null) {
            client = new ClientAnimationEffects(model, context, pose, expressions);
            client.setSpeed(speed);
        }
        return client;
    }

    public boolean test(String condition) {
        return test(condition, "");
    }

    public boolean test(String condition, String animator) {
        if (condition.isBlank()) return true;
        if (context == null)
            throw new IllegalStateException(
                    "Execute conditions require a BlockbenchAnimationContext");
        return AnimationConditions.test(condition, source(animator));
    }

    private AnimationCommandSource source(String animator) {
        BlockbenchNode node = model.nodes().get(animator);
        Entity executor = nodeEntities.apply(animator);
        BlockbenchAnimationContext execution =
                executor == null
                        ? context
                        : new BlockbenchAnimationContext(
                        context.world(), executor, context.modelToWorld());
        return new AnimationCommandSource(
                execution, context.nodeMatrix(pose.get(), node).transform(Vector3.ZERO));
    }

    @Override
    public void accept(BlockbenchAnimationEvent event) {
        JsonObject key = event.data();
        if (key.has("data_points")) {
            for (var point : key.getAsJsonArray("data_points"))
                handle(event.channel(), event.animator(), point.getAsJsonObject(), event.time());
        } else handle(event.channel(), event.animator(), key, event.time());
    }

    private void handle(String channel, String animator, JsonObject point, double time) {
        switch (channel) {
            case "timeline" -> expressions.evaluate(point.get("script").getAsString(), time);
            case "sound" -> {
                if (context == null || context.world().isRemote) client().sound(point);
            }
            case "particle" -> {
                if (context == null || context.world().isRemote) client().particle(point);
            }
            case "controller_exit" -> close();
            case "function",
                 "commands",
                 "variant_function",
                 "node_function",
                 "summon_function",
                 "interact_function",
                 "attack_function",
                 "tick_function",
                 "remove_function" -> {
                if (context == null)
                    throw new IllegalStateException(
                            "Server functions require a BlockbenchAnimationContext");
                if (context.world().isRemote) return;
                String field =
                        switch (channel) {
                            case "variant_function", "node_function" -> "on_apply_function";
                            case "summon_function" -> "on_summon_function";
                            case "tick_function" -> "on_tick_function";
                            case "interact_function" -> "on_interact_function";
                            case "attack_function" -> "on_attack_function";
                            case "remove_function" -> "on_remove_function";
                            case "commands" -> "commands";
                            default -> "function";
                        };
                if (!point.has(field)) return;
                AnimationCommandSource source = source(animator);
                AnimationFunctions.run(point.get(field).getAsString(), source);
            }
            default -> throw new IllegalArgumentException(
                    "Unknown Blockbench effect channel: " + channel);
        }
    }

    @Override
    public void advance(double seconds) {
        if (client != null) client.advance(seconds);
    }

    @Override
    public void pause() {
        if (client != null) client.pause();
    }

    @Override
    public void resume() {
        if (client != null) client.resume();
    }

    @Override
    public void setSpeed(double speed) {
        this.speed = speed;
        if (client != null) client.setSpeed(speed);
    }

    @Override
    public void close() {
        if (client != null) client.close();
        client = null;
    }
}

package moddedmite.rustedironcore.api.model.animatedjava;

import com.google.gson.JsonObject;

import moddedmite.rustedironcore.api.entity.EntityIdentity;
import moddedmite.rustedironcore.api.entity.EntityTagAccess;
import moddedmite.rustedironcore.api.entity.Interaction;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchAnimationContext;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchAnimationEvent;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchMatrix;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchNode;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchVector;
import moddedmite.rustedironcore.internal.model.ModelEntityData;

import net.minecraft.Entity;
import net.minecraft.EntityLivingBase;
import net.minecraft.NBTTagCompound;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * AJ root/locator lifecycle in the same order as the 1.21.0 datapack runtime.
 */
final class AnimatedJavaLifecycle implements AutoCloseable {

    private final AnimatedJavaRig rig;
    private final BlockbenchAnimationContext context;
    private final Consumer<BlockbenchAnimationEvent> effects;
    private final Map<String, Entity> entities = new LinkedHashMap<>();
    private final Map<String, UUID> entityIds = new LinkedHashMap<>();
    private UUID rigId = UUID.randomUUID();
    private boolean restored;
    private boolean started, closed;
    private double remainder;

    AnimatedJavaLifecycle(
            AnimatedJavaRig rig,
            BlockbenchAnimationContext context,
            Consumer<BlockbenchAnimationEvent> effects) {
        this.rig = rig;
        this.context = context;
        this.effects = effects;
    }

    Entity entity(String id) {
        Entity known = entities.get(id);
        if (context == null) return known;
        if (known != null && !known.isDead && context.world().loadedEntityList.contains(known))
            return known;
        UUID uuid = entityIds.get(id);
        if (uuid != null)
            for (Object value : context.world().loadedEntityList)
                if (value instanceof Entity candidate
                        && !candidate.isDead
                        && uuid.equals(EntityIdentity.uuid(candidate))) {
                    entities.put(id, candidate);
                    if (candidate instanceof Interaction interaction)
                        configure(rig.model().nodes().get(id), interaction);
                    return candidate;
                }
        return null;
    }

    private boolean server() {
        return context == null || !context.world().isRemote;
    }

    void start() {
        if (closed) throw new IllegalStateException("Rig is closed");
        if (started) return;
        started = true;
        if (!server()) return;
        try {
            for (BlockbenchNode node : rig.model().nodes().values()) {
                if (!node.visible() || !node.type().equals("locator") && !node.isInteraction())
                    continue;
                JsonObject config = rig.nodeConfig(node.id());
                boolean interaction = node.isInteraction();
                if (!interaction
                        && (!config.has("use_entity") || !config.get("use_entity").getAsBoolean()))
                    continue;
                if (context == null)
                    throw new IllegalStateException("Locator entities require a world context");
                if (entityIds.containsKey(node.id())) {
                    entity(node.id());
                    continue;
                }
                Entity entity =
                        interaction
                                ? new Interaction(context.world())
                                : AnimatedJavaEntityTypes.create(
                                config.has("entity_type")
                                ? config.get("entity_type").getAsString()
                                : "minecraft:pig",
                                context.world());
                entities.put(node.id(), entity);
                entityIds.put(node.id(), EntityIdentity.uuid(entity));
                if (entity instanceof Interaction hitbox) configure(node, hitbox);
                move(node, entity);
                for (String tag : AnimatedJavaNodeTags.forNode(rig.model(), node, rig.settings()))
                    ((EntityTagAccess) entity).ric$addTag(tag);
                if (!context.world().spawnEntityInWorld(entity))
                    throw new IllegalStateException("Could not spawn locator " + node.name());
            }
            if (restored) return;
            for (BlockbenchNode node : rig.model().nodes().values()) {
                if (node.type().equals("locator") || node.isInteraction()) {
                    if (entities.containsKey(node.id()))
                        emit(
                                node.id(),
                                rig.nodeConfig(node.id()),
                                "on_summon_function",
                                "summon_function");
                } else emit(node.id(), node.data(), "onSummonFunction", "summon_function");
            }
            emit("", rig.settings(), "on_summon_function", "summon_function");
        } catch (RuntimeException failure) {
            for (Entity entity : entities.values()) entity.setDead();
            entities.clear();
            entityIds.clear();
            started = false;
            throw failure;
        }
    }

    void advance(double seconds) {
        remainder += seconds;
        while (remainder + 1E-10 >= 0.05) {
            if (server()) emit("", rig.settings(), "on_pre_tick_function", "tick_function");
            rig.player().advance(0.05);
            if (server()) {
                for (BlockbenchNode node : rig.model().nodes().values()) {
                    if ((!node.type().equals("locator") && !node.isInteraction())
                            || !node.visible()) continue;
                    Entity entity = entity(node.id());
                    if (entity != null && !entity.isDead) move(node, entity);
                    if (node.isInteraction() && entity == null) continue;
                    emit(node.id(), rig.nodeConfig(node.id()), "on_tick_function", "tick_function");
                }
                emit("", rig.settings(), "on_post_tick_function", "tick_function");
            }
            remainder -= 0.05;
        }
    }

    private void move(BlockbenchNode node, Entity entity) {
        BlockbenchMatrix matrix = context.nodeMatrix(rig.player().pose(), node);
        BlockbenchVector position = matrix.transform(BlockbenchVector.ZERO);
        BlockbenchVector direction =
                matrix.transformDirection(new BlockbenchVector(0, 0, 1)).normalize();
        float yaw = (float) Math.toDegrees(Math.atan2(-direction.x(), direction.z()));
        float pitch = (float) -Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, direction.y()))));
        entity.setPositionAndRotation(position.x(), position.y(), position.z(), yaw, pitch);
        if (entity instanceof Interaction interaction) configure(node, interaction);
        if (entity instanceof EntityLivingBase living) {
            living.rotationYawHead = yaw;
            living.renderYawOffset = yaw;
        }
        JsonObject config = rig.nodeConfig(node.id());
        if (config.has("sync_passenger_rotation")
                && config.get("sync_passenger_rotation").getAsBoolean())
            for (Entity passenger = entity.riddenByEntity;
                 passenger != null;
                 passenger = passenger.riddenByEntity) {
                passenger.rotationYaw = yaw;
                passenger.rotationPitch = pitch;
            }
    }

    private void configure(BlockbenchNode node, Interaction interaction) {
        var scale = node.data().has("scale") ? node.data().getAsJsonArray("scale") : null;
        // AJ's export dimensions are static source dimensions, independent of parent/animation
        // scale.
        interaction.setDimensions(
                scale == null ? 1F / 16 : scale.get(0).getAsFloat() / 16,
                scale == null ? 1F / 16 : scale.get(1).getAsFloat() / 16);
        interaction.configure(
                context.entity() == null ? rigId : EntityIdentity.uuid(context.entity()),
                node.id(),
                rig.nodeConfig(node.id()),
                (type, player) ->
                        emit(
                                node.id(),
                                rig.nodeConfig(node.id()),
                                type.equals("attack")
                                        ? "on_attack_function"
                                        : "on_interact_function",
                                type + "_function"));
        ((EntityTagAccess) (Object) interaction).ric$addTag("aj.global.interaction");
    }

    void writeToNBT(NBTTagCompound data) {
        data.setString("rig_id", rigId.toString());
        data.setDouble("remainder", remainder);
        NBTTagCompound nodes = new NBTTagCompound();
        for (var entry : entityIds.entrySet())
            nodes.setString(entry.getKey(), entry.getValue().toString());
        data.setCompoundTag("nodes", nodes);
        data.setBoolean("started", started || restored);
    }

    void readFromNBT(NBTTagCompound data) {
        if (started)
            throw new IllegalStateException("Restore rig data before starting its lifecycle");
        if (data.hasKey("rig_id")) rigId = UUID.fromString(data.getString("rig_id"));
        remainder = data.getDouble("remainder");
        restored = data.getBoolean("started");
        NBTTagCompound nodes = data.getCompoundTag("nodes");
        for (String id : rig.model().nodes().keySet())
            if (nodes.hasKey(id)) entityIds.put(id, UUID.fromString(nodes.getString(id)));
    }

    /**
     * Host unloading is different from explicit removal: keep persistent node entities alive.
     */
    void detach() {
        entities.clear();
        closed = true;
    }

    private void emit(String animator, JsonObject source, String field, String channel) {
        if (!source.has(field) || source.get(field).getAsString().isBlank()) return;
        JsonObject event = new JsonObject();
        event.addProperty(
                channel.equals("summon_function")
                        ? "on_summon_function"
                        : channel.equals("remove_function")
                          ? "on_remove_function"
                          : channel.equals("attack_function")
                            ? "on_attack_function"
                            : channel.equals("interact_function")
                              ? "on_interact_function"
                              : "on_tick_function",
                source.get(field).getAsString());
        effects.accept(
                new BlockbenchAnimationEvent(
                        animator, channel, rig.player().elapsedSeconds(), event));
    }

    @Override
    public void close() {
        if (closed) return;
        try {
            if (started && server()) {
                emit("", rig.settings(), "on_remove_function", "remove_function");
                for (BlockbenchNode node : rig.model().nodes().values())
                    if (node.type().equals("locator") || node.isInteraction())
                        emit(
                                node.id(),
                                rig.nodeConfig(node.id()),
                                "on_remove_function",
                                "remove_function");
            }
        } finally {
            for (var entry : entityIds.entrySet()) {
                Entity entity = entity(entry.getKey());
                if (entity != null) entity.setDead();
                else if (context != null && !context.world().isRemote)
                    ModelEntityData.get(context.world()).removeWhenLoaded(entry.getValue());
            }
            entities.clear();
            entityIds.clear();
            closed = true;
        }
    }
}

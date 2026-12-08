package moddedmite.rustedironcore.api.model.animatedjava;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import moddedmite.rustedironcore.api.model.blockbench.BlockbenchAnimationContext;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchAnimationEvent;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchAnimationPlayer;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchAppearance;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchEffectHandler;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchEffectRuntime;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchExpressionEvaluator;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchModel;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchModelLoader;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchNode;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchTexture;
import moddedmite.rustedironcore.api.model.blockbench.MolangRuntime;

import net.minecraft.Entity;
import net.minecraft.NBTTagCompound;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Host-owned variants, playback, node configs, texture slots and animation effects.
 * Share the blueprint, not this mutable instance. The host owns save/load and playback
 * synchronization between client and server; this class does not synchronize its clock.
 */
public final class AnimatedJavaRig implements BlockbenchAppearance, AutoCloseable {

    private final BlockbenchModel model;
    private final BlockbenchAnimationPlayer player;
    private final Map<String, JsonObject> variants = new LinkedHashMap<>();
    private final Map<String, BlockbenchTexture> textures = new HashMap<>();
    private final Map<String, Set<String>> slots = new HashMap<>();
    private final Map<String, String> slotDefaults = new HashMap<>();
    private final Map<String, Map<String, String>> nodeTextures = new HashMap<>();
    private final Map<String, JsonObject> configs = new HashMap<>();
    private BiPredicate<String, String> conditions;
    private final Consumer<BlockbenchAnimationEvent> effects;
    private String defaultVariant;
    private final AnimatedJavaLifecycle lifecycle;
    private final JsonObject settings;

    /**
     * Creates a preview rig without a world; world effects and node entities need world context.
     */
    public AnimatedJavaRig(AnimatedJavaBlueprint blueprint) {
        this(blueprint, null);
    }

    /**
     * Creates independent default expressions/effects; node functions execute only on the server.
     */
    public AnimatedJavaRig(AnimatedJavaBlueprint blueprint, BlockbenchAnimationContext context) {
        this(
                blueprint,
                new BlockbenchEffectRuntime(
                        blueprint.model(), new MolangRuntime(blueprint.model()), context),
                context);
    }

    private AnimatedJavaRig(
            AnimatedJavaBlueprint blueprint,
            BlockbenchEffectRuntime runtime,
            BlockbenchAnimationContext context) {
        this(blueprint, runtime.expressions(), runtime::test, runtime, context);
        conditions = runtime::test;
        runtime.bindNodeEntities(lifecycle::entity);
    }

    public AnimatedJavaRig(
            AnimatedJavaBlueprint blueprint,
            BlockbenchExpressionEvaluator expressions,
            Predicate<String> conditions,
            Consumer<BlockbenchAnimationEvent> effects) {
        this(blueprint, expressions, conditions, effects, null);
    }

    private AnimatedJavaRig(
            AnimatedJavaBlueprint blueprint,
            BlockbenchExpressionEvaluator expressions,
            Predicate<String> conditions,
            Consumer<BlockbenchAnimationEvent> effects,
            BlockbenchAnimationContext context) {
        this.model = blueprint.model();
        this.conditions = (condition, animator) -> conditions.test(condition);
        this.effects = effects;
        for (BlockbenchTexture texture : model.textures()) textures.put(texture.uuid(), texture);
        JsonObject source = blueprint.data();
        settings =
                source.has("blueprint_settings")
                        ? BlockbenchModelLoader.copy(source.getAsJsonObject("blueprint_settings"))
                        : new JsonObject();
        if (source.has("textures"))
            for (JsonElement element : source.getAsJsonArray("textures")) {
                JsonObject texture = element.getAsJsonObject();
                if (!texture.has("is_texture_slot")
                        || !texture.get("is_texture_slot").getAsBoolean()) continue;
                String slot = texture.get("uuid").getAsString();
                Set<String> choices = new HashSet<>();
                for (JsonElement value : texture.getAsJsonArray("slot_textures")) {
                    String id = value.getAsString();
                    if (!textures.containsKey(id))
                        throw new IllegalArgumentException("Unknown texture slot member: " + id);
                    if (choices.isEmpty()) slotDefaults.put(slot, id);
                    choices.add(id);
                }
                if (choices.isEmpty())
                    throw new IllegalArgumentException("Empty Animated Java texture slot: " + slot);
                slots.put(slot, Set.copyOf(choices));
            }
        if (source.has("variants")) {
            JsonObject all = source.getAsJsonObject("variants");
            if (all.has("default")) {
                JsonObject variant = all.getAsJsonObject("default");
                addVariant(variant);
                defaultVariant = variant.get("uuid").getAsString();
            }
            if (all.has("list"))
                for (JsonElement variant : all.getAsJsonArray("list"))
                    addVariant(variant.getAsJsonObject());
        }
        resetAppearance();
        this.player =
                new BlockbenchAnimationPlayer(
                        model,
                        expressions,
                        this::handleEffect,
                        effects instanceof BlockbenchEffectHandler handler ? handler : null);
        lifecycle = new AnimatedJavaLifecycle(this, context, effects);
    }

    private void addVariant(JsonObject variant) {
        String id = variant.get("uuid").getAsString();
        if (variants.putIfAbsent(id, BlockbenchModelLoader.copy(variant)) != null)
            throw new IllegalArgumentException("Duplicate Animated Java variant: " + id);
    }

    public BlockbenchModel model() {
        return model;
    }

    JsonObject settings() {
        return settings;
    }

    /**
     * Returns this rig's player; advance through the rig so animation and node lifecycle stay aligned.
     */
    public BlockbenchAnimationPlayer player() {
        return player;
    }

    /**
     * Actual spawned locator/interaction, or null while its chunk is unloaded.
     */
    public Entity nodeEntity(String id) {
        return lifecycle.entity(id);
    }

    /**
     * Detaches an unloading host after saving it, retaining persisted server node entities.
     * Closes local playback/effects. Recreate/read a rig when the host loads again; use
     * {@link #close()} for permanent removal instead.
     */
    public void detach() {
        lifecycle.detach();
        player.close();
    }

    /**
     * The host saves this compound alongside its other entity/block-entity state.
     */
    public void writeToNBT(NBTTagCompound data) {
        NBTTagCompound playback = new NBTTagCompound(), nodes = new NBTTagCompound();
        player.writeToNBT(playback);
        lifecycle.writeToNBT(nodes);
        data.setCompoundTag("playback", playback);
        data.setCompoundTag("lifecycle", nodes);
        JsonObject savedConfigs = new JsonObject(), savedTextures = new JsonObject();
        configs.forEach(savedConfigs::add);
        nodeTextures.forEach(
                (node, textures) -> {
                    JsonObject values = new JsonObject();
                    textures.forEach(values::addProperty);
                    savedTextures.add(node, values);
                });
        data.setString("configs", savedConfigs.toString());
        data.setString("textures", savedTextures.toString());
    }

    /**
     * Restores a dedicated saved compound before start/advance, retaining existing node identities.
     */
    public void readFromNBT(NBTTagCompound data) {
        lifecycle.readFromNBT(data.getCompoundTag("lifecycle"));
        player.readFromNBT(data.getCompoundTag("playback"));
        if (data.hasKey("configs"))
            for (var entry :
                    new JsonParser().parse(data.getString("configs")).getAsJsonObject().entrySet())
                if (configs.containsKey(entry.getKey()))
                    configs.put(
                            entry.getKey(),
                            BlockbenchModelLoader.copy(entry.getValue().getAsJsonObject()));
        if (data.hasKey("textures"))
            for (var node :
                    new JsonParser().parse(data.getString("textures")).getAsJsonObject().entrySet())
                if (nodeTextures.containsKey(node.getKey()))
                    for (var entry : node.getValue().getAsJsonObject().entrySet())
                        setTexture(node.getKey(), entry.getKey(), entry.getValue().getAsString());
    }

    /**
     * Starts the rig's node lifecycle once; timeline play/stop does not respawn its entities.
     */
    public void start() {
        lifecycle.start();
    }

    /**
     * Advances animation and the server's 20 Hz node lifecycle by elapsed seconds.
     * Call once per host tick, usually with {@code 1.0 / 20.0}; do not separately advance the player.
     */
    public void advance(double seconds) {
        if (!Double.isFinite(seconds) || seconds < 0)
            throw new IllegalArgumentException("Invalid rig delta");
        lifecycle.start();
        lifecycle.advance(seconds);
    }

    /**
     * Permanently removes rig-owned server nodes and releases this instance's playback/effects.
     */
    @Override
    public void close() {
        try {
            lifecycle.close();
        } finally {
            player.close();
        }
    }

    /**
     * Restores default node configs and texture-slot selections, without replaying apply functions.
     */
    public void resetAppearance() {
        configs.clear();
        nodeTextures.clear();
        for (BlockbenchNode node : model.nodes().values()) {
            nodeTextures.put(node.id(), new HashMap<>(slotDefaults));
            JsonObject source = node.data();
            JsonObject defaults =
                    source.has("configs") && source.getAsJsonObject("configs").has("default")
                            ? source.getAsJsonObject("configs").getAsJsonObject("default")
                            : source.has("config")
                              ? source.getAsJsonObject("config")
                              : new JsonObject();
            configs.put(node.id(), BlockbenchModelLoader.copy(defaults));
        }
    }

    /**
     * Applies a variant by name/UUID and dispatches its configured apply functions.
     * The default variant resets appearance; other variants retain unspecified configs/slots.
     *
     * @throws IllegalArgumentException if the variant is unknown
     */
    public void applyVariant(String nameOrId) {
        JsonObject variant = variants.get(nameOrId);
        if (variant == null)
            variant =
                    variants.values().stream()
                            .filter(v -> v.get("name").getAsString().equals(nameOrId))
                            .findFirst()
                            .orElseThrow(
                                    () ->
                                            new IllegalArgumentException(
                                                    "Unknown Animated Java variant: " + nameOrId));
        String id = variant.get("uuid").getAsString();
        if (id.equals(defaultVariant)) resetAppearance();
        else {
            Set<String> excluded = new HashSet<>();
            if (variant.has("excluded_nodes"))
                for (JsonElement node : variant.getAsJsonArray("excluded_nodes"))
                    excluded.add(node.getAsString());
            for (BlockbenchNode node : model.nodes().values()) {
                String owner = owner(node).id();
                if (excluded.contains(owner)) continue;
                if (variant.has("slot_textures"))
                    for (var entry : variant.getAsJsonObject("slot_textures").entrySet())
                        setTexture(owner, entry.getKey(), entry.getValue().getAsString());
                JsonObject data = node.data();
                if (data.has("configs")) {
                    JsonObject config = data.getAsJsonObject("configs"),
                            all =
                                    config.has("variants")
                                            ? config.getAsJsonObject("variants")
                                            : new JsonObject();
                    if (all.has(id))
                        configs.put(node.id(), BlockbenchModelLoader.copy(all.getAsJsonObject(id)));
                }
            }
        }
        Set<String> applied = new HashSet<>();
        for (BlockbenchNode node : model.nodes().values()) {
            BlockbenchNode owner = owner(node);
            if (!applied.add(owner.id())) continue;
            JsonObject data = owner.data();
            if (!data.has("configs")) continue;
            JsonObject all = data.getAsJsonObject("configs");
            boolean defined =
                    id.equals(defaultVariant)
                            ? all.has("default")
                            : all.has("variants") && all.getAsJsonObject("variants").has(id);
            if (variant.has("excluded_nodes")) {
                boolean excluded = false;
                for (JsonElement value : variant.getAsJsonArray("excluded_nodes"))
                    excluded |= value.getAsString().equals(owner.id());
                if (excluded) continue;
            }
            JsonObject config = configs.get(owner.id());
            if (defined
                    && config.has("on_apply_function")
                    && !config.get("on_apply_function").getAsString().isBlank())
                effects.accept(
                        new BlockbenchAnimationEvent(
                                owner.id(), "node_function", player.elapsedSeconds(), config));
        }
        if (variant.has("on_apply_function")
                && !variant.get("on_apply_function").getAsString().isBlank()) {
            effects.accept(
                    new BlockbenchAnimationEvent(
                            id,
                            "variant_function",
                            player == null ? 0 : player.elapsedSeconds(),
                            variant));
        }
    }

    /**
     * Selects an allowed texture UUID for one slot UUID across nodes; invalid membership throws.
     */
    public void setTextureSlot(String slot, String texture) {
        for (String node : nodeTextures.keySet()) setTexture(node, slot, texture);
    }

    private void setTexture(String node, String slot, String texture) {
        Set<String> choices = slots.get(slot);
        if (choices == null || !choices.contains(texture))
            throw new IllegalArgumentException(
                    "Texture " + texture + " is not a member of slot " + slot);
        nodeTextures.get(node).put(slot, texture);
    }

    /**
     * Returns a defensive config copy for a node UUID; an unknown UUID throws.
     */
    public JsonObject nodeConfig(String nodeId) {
        JsonObject config = configs.get(nodeId);
        if (config == null) throw new IllegalArgumentException("Unknown rig node: " + nodeId);
        return BlockbenchModelLoader.copy(config);
    }

    private BlockbenchNode owner(BlockbenchNode node) {
        if (node.type().equals("locator")
                || node.isInteraction()
                || node.type().contains(":") && node.type().endsWith("_display")) return node;
        while (!node.type().equals("group") && node.parent() != null)
            node = model.nodes().get(node.parent());
        return node;
    }

    @Override
    public boolean isVisible(BlockbenchNode node) {
        BlockbenchNode bone = owner(node);
        while (bone != null) {
            JsonObject config = configs.get(bone.id());
            if (config.has("invisible") && config.get("invisible").getAsBoolean()) return false;
            bone = bone.parent() == null ? null : model.nodes().get(bone.parent());
        }
        return true;
    }

    @Override
    public BlockbenchTexture texture(BlockbenchNode node, BlockbenchTexture original) {
        String selected = nodeTextures.get(owner(node).id()).get(original.uuid());
        return selected == null ? original : textures.get(selected);
    }

    @Override
    public int packedLight(BlockbenchNode node, int worldLight) {
        JsonObject config = configs.get(owner(node).id());
        if (!config.has("override_brightness") || !config.get("override_brightness").getAsBoolean())
            return worldLight;
        int sky = config.has("sky_brightness") ? config.get("sky_brightness").getAsInt() : 0;
        int block = config.has("block_brightness") ? config.get("block_brightness").getAsInt() : 0;
        if (sky < 0 || sky > 15 || block < 0 || block > 15)
            throw new IllegalArgumentException("Animated Java brightness outside 0..15");
        return sky << 20 | block << 4;
    }

    private JsonObject config(BlockbenchNode node) {
        return configs.get(owner(node).id());
    }

    @Override
    public String billboard(BlockbenchNode node) {
        JsonObject config = config(node);
        return config.has("billboard") ? config.get("billboard").getAsString() : "fixed";
    }

    @Override
    public boolean isGlowing(BlockbenchNode node) {
        JsonObject config = config(node);
        return config.has("glowing") && config.get("glowing").getAsBoolean();
    }

    @Override
    public int glowColor(BlockbenchNode node) {
        JsonObject config = config(node);
        return config.has("override_glow_color") && config.get("override_glow_color").getAsBoolean()
                ? Integer.parseUnsignedInt(
                config.get("glow_color").getAsString().replace("#", ""), 16)
                : 0xFFFFFF;
    }

    @Override
    public boolean isEnchanted(BlockbenchNode node) {
        JsonObject config = config(node);
        return config.has("enchanted") && config.get("enchanted").getAsBoolean();
    }

    @Override
    public float shadowRadius(BlockbenchNode node) {
        JsonObject config = config(node);
        return config.has("shadow_radius") ? config.get("shadow_radius").getAsFloat() : 0;
    }

    @Override
    public float shadowStrength(BlockbenchNode node) {
        JsonObject config = config(node);
        return config.has("shadow_strength") ? config.get("shadow_strength").getAsFloat() : 1;
    }

    @Override
    public String shadowOwner(BlockbenchNode node) {
        return owner(node).id();
    }

    private void handleEffect(BlockbenchAnimationEvent event) {
        JsonObject key = event.data();
        JsonObject point =
                key.has("data_points") && key.getAsJsonArray("data_points").size() > 0
                        ? key.getAsJsonArray("data_points").get(0).getAsJsonObject()
                        : new JsonObject();
        String condition =
                point.has("execute_condition") ? point.get("execute_condition").getAsString() : "";
        if (!condition.isBlank() && !conditions.test(condition, event.animator())) return;
        if (event.channel().equals("variant")) {
            if (point.has("variants"))
                for (JsonElement variant : point.getAsJsonArray("variants"))
                    applyVariant(variant.getAsString());
        } else if (event.channel().equals("texture_slot")) {
            if (point.has("texture_slots"))
                for (var entry : point.getAsJsonObject("texture_slots").entrySet())
                    setTextureSlot(entry.getKey(), entry.getValue().getAsString());
        } else effects.accept(event);
    }
}

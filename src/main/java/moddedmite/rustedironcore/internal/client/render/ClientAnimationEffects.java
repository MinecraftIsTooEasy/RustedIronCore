package moddedmite.rustedironcore.internal.client.render;

import com.google.gson.JsonObject;

import moddedmite.rustedironcore.api.model.blockbench.BlockbenchAnimationContext;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchEffects;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchModel;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchNode;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchPose;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchVector;
import moddedmite.rustedironcore.api.model.blockbench.MolangRuntime;
import moddedmite.rustedironcore.api.model.blockbench.ParticleMesh;
import moddedmite.rustedironcore.api.model.blockbench.ParticleSoundEvent;
import moddedmite.rustedironcore.api.model.blockbench.WinterskyRuntime;
import moddedmite.rustedironcore.api.sound.ResourceSoundInstance;
import moddedmite.rustedironcore.api.sound.ResourceSoundPlayer;

import net.minecraft.Entity;
import net.minecraft.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;

/**
 * Client-owned sounds and actual Wintersky emitters, anchored to evaluated rig nodes.
 */
public final class ClientAnimationEffects implements AutoCloseable {

    private static final Map<ClientAnimationEffects, Boolean> ACTIVE = new WeakHashMap<>();
    private final BlockbenchModel model;
    private final BlockbenchAnimationContext context;
    private final Supplier<BlockbenchPose> pose;
    private final MolangRuntime expressions;
    private final Map<Integer, BlockbenchNode> anchors = new HashMap<>();
    private WinterskyRuntime particles;
    private final List<ResourceSoundInstance> sounds = new ArrayList<>();
    private double speed = 1;

    public ClientAnimationEffects(
            BlockbenchModel model,
            BlockbenchAnimationContext context,
            Supplier<BlockbenchPose> pose,
            MolangRuntime expressions) {
        this.model = model;
        this.context = context;
        this.pose = pose;
        this.expressions = expressions;
        ACTIVE.put(this, true);
    }

    private BlockbenchNode node(String name) {
        BlockbenchNode node = model.nodes().get(name);
        if (node == null)
            node =
                    model.nodes().values().stream()
                            .filter(n -> n.name().equals(name))
                            .findFirst()
                            .orElse(null);
        return node;
    }

    public void particle(JsonObject point) {
        if (context == null)
            throw new IllegalStateException(
                    "World particle effects require a BlockbenchAnimationContext");
        if (particles == null)
            particles =
                    new WinterskyRuntime(
                            BlockbenchParticleResources.INSTANCE, expressions, this::sound);
        String reference =
                point.has("file") && !point.get("file").getAsString().isBlank()
                        ? point.get("file").getAsString()
                        : point.get("effect").getAsString();
        BlockbenchNode locator =
                node(point.has("locator") ? point.get("locator").getAsString() : "");
        String script =
                point.has("script")
                        ? point.get("script").getAsString()
                        : point.has("pre_effect_script")
                          ? point.get("pre_effect_script").getAsString()
                          : "";
        int id =
                particles.start(
                        BlockbenchParticleResources.INSTANCE.effect(reference),
                        locator != null,
                        context.nodeMatrix(pose.get(), locator).values(),
                        script);
        anchors.put(id, locator);
        ACTIVE.put(this, true);
    }

    public void sound(JsonObject point) {
        BlockbenchNode locator =
                node(point.has("locator") ? point.get("locator").getAsString() : "");
        BlockbenchVector position =
                context == null
                        ? BlockbenchVector.ZERO
                        : context.nodeMatrix(pose.get(), locator).transform(BlockbenchVector.ZERO);
        float volume = point.has("volume") ? point.get("volume").getAsFloat() : 1;
        float pitch = point.has("pitch") ? point.get("pitch").getAsFloat() : 1;
        String file = point.has("file") ? point.get("file").getAsString() : "";
        if (!file.isBlank()) {
            var id = BlockbenchEffects.sound(file);
            ResourceLocation location = new ResourceLocation(id.getNamespace(), id.getPath());
            if (ResourceSoundPlayer.resolve(location) == null)
                throw new IllegalArgumentException("Missing animation sound: " + id);
            play("ric.resource:" + location, position, volume, pitch);
        } else {
            String event =
                    point.has("effect")
                            ? point.get("effect").getAsString()
                            : point.get("sound").getAsString();
            var selected = ResourceSoundPlayer.selectEvent(new ResourceLocation(event));
            if (selected == null)
                throw new IllegalArgumentException("Unknown animation sound event: " + event);
            var id = new ResourceLocation(selected.file());
            play(
                    "ric.resource:"
                            + id.getResourceDomain()
                            + ":sounds/"
                            + id.getResourcePath()
                            + ".ogg",
                    position,
                    volume * selected.volume(),
                    pitch * selected.pitch());
        }
    }

    private void sound(ParticleSoundEvent sound) {
        var selected = ResourceSoundPlayer.selectEvent(new ResourceLocation(sound.sound()));
        if (selected == null)
            throw new IllegalArgumentException("Unknown particle sound event: " + sound.sound());
        var id = new ResourceLocation(selected.file());
        play(
                "ric.resource:"
                        + id.getResourceDomain()
                        + ":sounds/"
                        + id.getResourcePath()
                        + ".ogg",
                sound.position(),
                selected.volume(),
                selected.pitch());
    }

    private void play(String sound, BlockbenchVector position, float volume, float pitch) {
        ResourceSoundInstance instance =
                ResourceSoundPlayer.playInstance(
                        new ResourceLocation(sound.substring("ric.resource:".length())),
                        (float) position.x(),
                        (float) position.y(),
                        (float) position.z(),
                        volume,
                        pitch,
                        context == null);
        if (instance != null) {
            instance.setPlaybackRate(speed);
            sounds.add(instance);
        }
    }

    public void advance(double seconds) {
        sounds.removeIf(
                sound -> {
                    if (!sound.isFinished()) return false;
                    sound.close();
                    return true;
                });
        if (particles == null) return;
        for (var entry : anchors.entrySet())
            particles.transform(
                    entry.getKey(), context.nodeMatrix(pose.get(), entry.getValue()).values());
        particles.advance(seconds);
    }

    public void pause() {
        sounds.forEach(ResourceSoundInstance::pause);
    }

    public void resume() {
        sounds.forEach(ResourceSoundInstance::resume);
    }

    public void setSpeed(double speed) {
        this.speed = speed;
        sounds.forEach(sound -> sound.setPlaybackRate(speed));
    }

    public static void render(Entity camera, float partialTick) {
        double x = camera.lastTickPosX + (camera.posX - camera.lastTickPosX) * partialTick;
        double y = camera.lastTickPosY + (camera.posY - camera.lastTickPosY) * partialTick;
        double z = camera.lastTickPosZ + (camera.posZ - camera.lastTickPosZ) * partialTick;
        List<ParticleMesh> meshes = new ArrayList<>();
        for (ClientAnimationEffects effects : List.copyOf(ACTIVE.keySet())) {
            if (effects.context == null
                    || effects.context.world() != camera.worldObj
                    || effects.particles == null) continue;
            meshes.addAll(
                    effects.particles.frame(
                            ClientMolangQueries.cameraPosition(),
                            Math.toRadians(180 - ClientMolangQueries.cameraYaw()),
                            Math.toRadians(-ClientMolangQueries.cameraPitch())));
        }
        BlockbenchParticleRenderer.render(meshes, x, y, z);
    }

    public static void clear() {
        for (ClientAnimationEffects effects : List.copyOf(ACTIVE.keySet())) effects.close();
        BlockbenchParticleResources.INSTANCE.close();
        BlockbenchParticleRenderer.close();
    }

    @Override
    public void close() {
        sounds.forEach(ResourceSoundInstance::close);
        sounds.clear();
        if (particles != null) particles.close();
        particles = null;
        anchors.clear();
        ACTIVE.remove(this);
    }
}

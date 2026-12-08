package moddedmite.rustedironcore.api.entity;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import moddedmite.rustedironcore.api.advancement.CriteriaTriggers;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchAnimationContext;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchModelLoader;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchVector;
import moddedmite.rustedironcore.internal.command.AnimationCommandSource;
import moddedmite.rustedironcore.internal.command.AnimationFunctions;
import moddedmite.rustedironcore.internal.model.ModelEntityData;

import net.minecraft.Damage;
import net.minecraft.DamageSource;
import net.minecraft.Entity;
import net.minecraft.EntityDamageResult;
import net.minecraft.EntityPlayer;
import net.minecraft.ItemStack;
import net.minecraft.NBTTagCompound;
import net.minecraft.World;

import java.util.UUID;
import java.util.function.BiConsumer;

/**
 * Minecraft 1.21.1 Interaction: pickable, nonphysical, persistent player actions and synced
 * dimensions.
 * Width/height use blocks, while action timestamps use world ticks. RIC registers this entity,
 * tracking and spawn decoding during normal initialization; addons do not need another mod entrypoint.
 * AJ rigs own the lifecycle of their interaction nodes. A manually spawned instance remains the
 * caller's responsibility to spawn, configure and remove.
 */
public final class Interaction extends Entity {

    private static final int WIDTH = 10, HEIGHT = 11, RESPONSE = 12;
    private InteractionPlayerAction attack, interaction;
    private JsonObject config = new JsonObject();
    private String node = "";
    private UUID owner;
    private UUID synchronizedId;
    private BiConsumer<String, EntityPlayer> callback;

    public Interaction(World world) {
        super(world);
        noClip = true;
        yOffset = 0;
        disable_shadow = true;
        updateDimensions();
    }

    @Override
    protected void entityInit() {
        dataWatcher.addObject(WIDTH, 1F);
        dataWatcher.addObject(HEIGHT, 1F);
        dataWatcher.addObject(RESPONSE, (byte) 0);
    }

    public float getWidth() {
        return dataWatcher.getWatchableObjectFloat(WIDTH);
    }

    public float getHeight() {
        return dataWatcher.getWatchableObjectFloat(HEIGHT);
    }

    public boolean getResponse() {
        return dataWatcher.getWatchableObjectByte(RESPONSE) != 0;
    }

    /**
     * Updates watched dimensions and bounds; both values must be finite, non-negative block sizes.
     */
    public void setDimensions(float width, float height) {
        if (!Float.isFinite(width) || !Float.isFinite(height) || width < 0 || height < 0)
            throw new IllegalArgumentException("Invalid interaction dimensions");
        dataWatcher.updateObject(WIDTH, width);
        dataWatcher.updateObject(HEIGHT, height);
        updateDimensions();
    }

    /**
     * Selects attack/right-click feedback; false does not disable server action recording/callbacks.
     */
    public void setResponse(boolean response) {
        dataWatcher.updateObject(RESPONSE, (byte) (response ? 1 : 0));
    }

    /**
     * Called after native metadata packets because legacy DataWatcher has no owner callback.
     */
    public void updateDimensions() {
        width = getWidth();
        height = getHeight();
        setPosition(posX, posY, posZ);
    }

    @Override
    public void setPositionAndRotation2(
            double x, double y, double z, float yaw, float pitch, int steps) {
        // The legacy base method pushes entities out of block collision; Interaction has no
        // physics.
        setPosition(x, y, z);
        setRotation(yaw, pitch);
    }

    /**
     * Binds the owning rig/node and a defensive copy of its configuration.
     * A null callback uses the configured RIC animation functions; callbacks run on the server.
     */
    public void configure(
            UUID owner, String node, JsonObject config, BiConsumer<String, EntityPlayer> callback) {
        this.owner = owner;
        this.node = node;
        this.config = BlockbenchModelLoader.copy(config);
        this.callback = callback;
        setResponse(config.has("response") && config.get("response").getAsBoolean());
    }

    public UUID owner() {
        return owner;
    }

    public String node() {
        return node;
    }

    public void setNodeIdentity(UUID owner, String node) {
        this.owner = owner;
        this.node = node;
    }

    public void setSynchronizedId(UUID id) {
        synchronizedId = id;
    }

    @Override
    public UUID getUniqueID() {
        return synchronizedId == null ? super.getUniqueID() : synchronizedId;
    }

    @Override
    public UUID getUniqueIDSilent() {
        return synchronizedId == null ? super.getUniqueIDSilent() : synchronizedId;
    }

    public boolean canBeHitByProjectile() {
        return false;
    }

    @Override
    public float getCollisionBorderSize(Entity originator) {
        return 0;
    }

    /**
     * Last server attack, or null if absent/consumed by its configured function callback.
     */
    public InteractionPlayerAction getAttack() {
        return attack;
    }

    /**
     * Last server right-click, or null if absent/consumed by its configured function callback.
     */
    public InteractionPlayerAction getInteraction() {
        return interaction;
    }

    public EntityPlayer getLastAttacker() {
        return player(attack);
    }

    public EntityPlayer getTarget() {
        return player(interaction);
    }

    private EntityPlayer player(InteractionPlayerAction action) {
        if (action == null || worldObj == null) return null;
        for (Object object : worldObj.playerEntities)
            if (object instanceof EntityPlayer player
                    && action.player().equals(EntityIdentity.uuid(player))) return player;
        return null;
    }

    /**
     * Records/dispatches a server attack before legacy weapon damage and item durability.
     *
     * @return whether the caller should skip the remaining native attack path ({@code !response})
     */
    public boolean skipAttackInteraction(EntityPlayer player) {
        if (!worldObj.isRemote) {
            attack =
                    new InteractionPlayerAction(
                            EntityIdentity.uuid(player), worldObj.getTotalWorldTime());
            CriteriaTriggers.hurt(player, this, DamageSource.generic, 1, 1, false, false);
            dispatch("attack", player);
        }
        return !getResponse();
    }

    @Override
    public boolean onEntityRightClicked(EntityPlayer player, ItemStack stack) {
        if (worldObj.isRemote) {
            if (getResponse()) player.swingArm();
        } else {
            interaction =
                    new InteractionPlayerAction(
                            EntityIdentity.uuid(player), worldObj.getTotalWorldTime());
            CriteriaTriggers.interactedWithEntity(player, stack, this);
            dispatch("interact", player);
        }
        return true;
    }

    private void dispatch(String type, EntityPlayer player) {
        String field = type.equals("attack") ? "on_attack_function" : "on_interact_function";
        if (!config.has(field) || config.get(field).getAsString().isBlank()) return;
        EntityTagAccess tags = (EntityTagAccess) player;
        boolean added = tags.ric$addTag("aj.interacting_player");
        try {
            if (callback != null) callback.accept(type, player);
            else
                AnimationFunctions.run(
                        config.get(field).getAsString(),
                        new AnimationCommandSource(
                                BlockbenchAnimationContext.of(this),
                                new BlockbenchVector(posX, posY, posZ)));
            // AJ consumes action data only after its registered callback has run.
            if (type.equals("attack")) attack = null;
            else interaction = null;
        } finally {
            if (added) tags.ric$removeTag("aj.interacting_player");
        }
    }

    @Override
    public EntityDamageResult attackEntityFrom(Damage damage) {
        return null;
    }

    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    @Override
    public boolean canBePushed() {
        return false;
    }

    @Override
    public boolean isRepelledByCollisionWithPlayer() {
        return false;
    }

    @Override
    public boolean isPushedByWater() {
        return false;
    }

    @Override
    public void onUpdate() {
        // Compatibility lifecycle only: no movement, gravity, fire, water or block triggers.
        ModelEntityData.removeIfRequested(this);
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound data) {
        data.setFloat("width", getWidth());
        data.setFloat("height", getHeight());
        data.setBoolean("response", getResponse());
        if (attack != null) data.setCompoundTag("attack", attack.write());
        if (interaction != null) data.setCompoundTag("interaction", interaction.write());
        data.setString("ric_node", node);
        data.setString("ric_config", config.toString());
        if (owner != null) data.setString("ric_owner", owner.toString());
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound data) {
        setDimensions(
                data.hasKey("width") ? data.getFloat("width") : 1,
                data.hasKey("height") ? data.getFloat("height") : 1);
        setResponse(data.getBoolean("response"));
        attack =
                data.hasKey("attack")
                        ? InteractionPlayerAction.read(data.getCompoundTag("attack"))
                        : null;
        interaction =
                data.hasKey("interaction")
                        ? InteractionPlayerAction.read(data.getCompoundTag("interaction"))
                        : null;
        node = data.getString("ric_node");
        owner = data.hasKey("ric_owner") ? UUID.fromString(data.getString("ric_owner")) : null;
        config =
                data.hasKey("ric_config")
                        ? new JsonParser().parse(data.getString("ric_config")).getAsJsonObject()
                        : new JsonObject();
    }
}

package moddedmite.rustedironcore.mixin.entity;

import moddedmite.rustedironcore.api.event.Handlers;
import moddedmite.rustedironcore.api.entity.EntityTagAccess;
import moddedmite.rustedironcore.internal.model.ModelEntityData;
import net.minecraft.Entity;
import net.minecraft.NBTTagCompound;
import net.minecraft.NBTTagList;
import net.minecraft.NBTTagString;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;
import java.util.HashSet;
import java.util.Set;

@Mixin(Entity.class)
public class EntityMixin implements EntityTagAccess {

    @Unique
    private final Set<String> ric$tags = new HashSet<>();

    @Override
    public Set<String> ric$getTags() {
        return this.ric$tags;
    }

    @Override
    public boolean ric$addTag(String tag) {
        return this.ric$tags.size() < 1024 && this.ric$tags.add(tag);
    }

    @Override
    public boolean ric$removeTag(String tag) {
        return this.ric$tags.remove(tag);
    }

    @Inject(method = "writeToNBT(Lnet/minecraft/NBTTagCompound;)V", at = @At("RETURN"))
    private void writeCommandTags(NBTTagCompound data, CallbackInfo ci) {
        if (this.ric$tags.isEmpty()) return;
        NBTTagList tags = new NBTTagList();
        for (String tag : this.ric$tags) tags.appendTag(new NBTTagString("", tag));
        data.setTag("Tags", tags);
    }

    @Inject(method = "readFromNBT(Lnet/minecraft/NBTTagCompound;)V", at = @At("RETURN"))
    private void readCommandTags(NBTTagCompound data, CallbackInfo ci) {
        this.ric$tags.clear();
        NBTTagList tags = data.getTagList("Tags");
        for (int i = 0; i < tags.tagCount() && i < 1024; i++)
            this.ric$tags.add(((NBTTagString) tags.tagAt(i)).data);
    }

    @Inject(method = "onSpawned", at = @At("RETURN"))
    private void onSpawned(CallbackInfo ci) {
        if (ModelEntityData.removeIfRequested((Entity) (Object) this)) return;
        Handlers.EntityEvent.onSpawn((Entity) (Object) this);
    }

    @Inject(method = "onEntityUpdate", at = @At(value = "FIELD", target = "Lnet/minecraft/Entity;firstUpdate:Z", opcode = Opcodes.PUTFIELD))
    private void onTick(CallbackInfo ci) {
        if (ModelEntityData.removeIfRequested((Entity) (Object) this)) return;
        Handlers.Tick.onEntityTick((Entity) (Object) this);
    }

    @Redirect(method = "writeToNBT", at = @At(value = "INVOKE", target = "Ljava/util/UUID;getMostSignificantBits()J"))
    private long writeUuidMost(UUID uuid) {
        return uuid == null ? 0L : uuid.getMostSignificantBits();
    }

    @Redirect(method = "writeToNBT", at = @At(value = "INVOKE", target = "Ljava/util/UUID;getLeastSignificantBits()J"))
    private long writeUuidLeast(UUID uuid) {
        return uuid == null ? 0L : uuid.getLeastSignificantBits();
    }

    @Redirect(method = "writeToNBT", at = @At(value = "INVOKE", target = "Lnet/minecraft/NBTTagCompound;setLong(Ljava/lang/String;J)V"))
    private void writeUuidTag(NBTTagCompound tag, String name, long value) {
        Entity entity = (Entity) (Object) this;
        if (entity.getUniqueIDSilent() == null && ("UUIDMost".equals(name) || "UUIDLeast".equals(name))) return;
        tag.setLong(name, value);
    }
}

package moddedmite.rustedironcore.internal.model;

import moddedmite.rustedironcore.api.entity.EntityIdentity;

import net.minecraft.Entity;
import net.minecraft.NBTTagCompound;
import net.minecraft.NBTTagList;
import net.minecraft.NBTTagString;
import net.minecraft.World;
import net.minecraft.WorldSavedData;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Deferred removals prevent rig-owned entities in unloaded chunks from surviving a removed rig.
 */
public final class ModelEntityData extends WorldSavedData {

    private final Set<UUID> removals = new HashSet<>();
    private static final Map<World, ModelEntityData> LOADED = new WeakHashMap<>();

    public ModelEntityData(String name) {
        super(name);
    }

    public static ModelEntityData get(World world) {
        String key = "ric_model_entities";
        ModelEntityData data =
                (ModelEntityData) world.mapStorage.loadData(ModelEntityData.class, key);
        if (data == null) {
            data = new ModelEntityData(key);
            world.mapStorage.setData(key, data);
        }
        LOADED.put(world, data);
        return data;
    }

    public void removeWhenLoaded(UUID uuid) {
        if (removals.add(uuid)) markDirty();
    }

    public static boolean removeIfRequested(Entity entity) {
        if (entity.worldObj == null
                || entity.worldObj.isRemote
                || entity.worldObj.mapStorage == null) return false;
        World world = entity.worldObj;
        if (!LOADED.containsKey(world))
            LOADED.put(
                    world,
                    (ModelEntityData)
                            world.mapStorage.loadData(ModelEntityData.class, "ric_model_entities"));
        ModelEntityData data = LOADED.get(world);
        if (data == null || data.removals.isEmpty()) return false;
        if (!data.removals.remove(EntityIdentity.uuid(entity))) return false;
        data.markDirty();
        entity.setDead();
        return true;
    }

    @Override
    public void readFromNBT(NBTTagCompound data) {
        removals.clear();
        NBTTagList list = data.getTagList("removed");
        for (int i = 0; i < list.tagCount(); i++)
            removals.add(UUID.fromString(((NBTTagString) list.tagAt(i)).data));
    }

    @Override
    public void writeToNBT(NBTTagCompound data) {
        NBTTagList list = new NBTTagList();
        for (UUID uuid : removals) list.appendTag(new NBTTagString("", uuid.toString()));
        data.setTag("removed", list);
    }
}

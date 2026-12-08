package moddedmite.rustedironcore.internal.command;

import net.minecraft.NBTBase;
import net.minecraft.NBTTagCompound;
import net.minecraft.World;
import net.minecraft.WorldSavedData;

/**
 * Persistent command storage, shared through the server overworld's data store.
 */
public final class CommandStorageData extends WorldSavedData {

    private NBTTagCompound contents = new NBTTagCompound();

    public CommandStorageData(String name) {
        super(name);
    }

    public static CommandStorageData get(World world) {
        String key = "ric_command_storage";
        CommandStorageData storage =
                (CommandStorageData) world.mapStorage.loadData(CommandStorageData.class, key);
        if (storage == null) {
            storage = new CommandStorageData(key);
            world.mapStorage.setData(key, storage);
        }
        return storage;
    }

    public NBTTagCompound get(String identifier) {
        return (NBTTagCompound) contents.getCompoundTag(identifier).copy();
    }

    public void set(String identifier, NBTTagCompound data) {
        contents.setCompoundTag(identifier, (NBTTagCompound) data.copy());
        markDirty();
    }

    @Override
    public void readFromNBT(NBTTagCompound data) {
        contents = (NBTTagCompound) data.copy();
    }

    @Override
    public void writeToNBT(NBTTagCompound data) {
        for (Object entry : contents.getTags()) {
            NBTBase tag = (NBTBase) entry;
            data.setTag(tag.getName(), tag.copy());
        }
    }
}

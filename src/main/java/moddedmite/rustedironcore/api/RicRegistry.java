package moddedmite.rustedironcore.api;

import moddedmite.rustedironcore.api.event.handler.SpawnConditionHandler;
import moddedmite.rustedironcore.api.potion.Potions;
import moddedmite.rustedironcore.registry.RicRegistryImpl;
import net.minecraft.Achievement;
import net.minecraft.BiomeGenBase;
import net.minecraft.Block;
import net.minecraft.Entity;
import net.minecraft.Item;
import net.minecraft.Potion;
import net.minecraft.ResourceLocation;
import net.minecraft.TileEntity;

import java.util.function.IntFunction;

public interface RicRegistry {

    static RicRegistry getInstance() {
        return RicRegistryImpl.INSTANCE;
    }

    void registerItem(Item item, ResourceLocation id, ResourceLocation texture);

    void registerBlock(Block block, ResourceLocation id, ResourceLocation texture);

    void registerEntity(Class<? extends Entity> clazz, ResourceLocation id, int numberId);

    void registerEntityEgg(Class<? extends Entity> clazz, int color1, int color2);

    void registerTileEntity(Class<? extends TileEntity> clazz, ResourceLocation id);

    /**
     * Register here if you need {@link TileEntity#getDescriptionPacket}
     */
    int registerTileEntityData(Class<? extends TileEntity> clazz);

    void registerBiome(BiomeGenBase biome, ResourceLocation id);

    /** Names an existing native potion; see {@link Potions#register(ResourceLocation, Potion)}. */
    void registerPotion(Potion potion, ResourceLocation id);

    /** Allocates a custom ID and registers the factory result; see {@link Potions#register(ResourceLocation, IntFunction)}. */
    default <T extends Potion> T registerPotion(ResourceLocation id, IntFunction<T> factory) {
        return Potions.register(id, factory);
    }

    /** Registers with an explicit native ID; see {@link Potions#register(ResourceLocation, int, IntFunction)}. */
    default <T extends Potion> T registerPotion(
            ResourceLocation id, int numericId, IntFunction<T> factory) {
        return Potions.register(id, numericId, factory);
    }

    void registerSpawnCondition(Class<? extends Entity> clazz, SpawnConditionHandler.SpawnCondition condition);

    /**
     * {@link net.xiaoyu233.fml.reload.utils.IdUtil#getNextAchievementID()}
     */
    void registerAchievement(Achievement achievement, ResourceLocation id);
}

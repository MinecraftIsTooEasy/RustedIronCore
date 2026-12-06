package moddedmite.rustedironcore.internal.event;

import moddedmite.rustedironcore.mixin.accessor.StatListAccessor;
import net.minecraft.Block;
import net.minecraft.CraftingManager;
import net.minecraft.FurnaceRecipes;
import net.minecraft.IRecipe;
import net.minecraft.Item;
import net.minecraft.ItemStack;
import net.minecraft.StatBase;
import net.minecraft.StatCollector;
import net.minecraft.StatCrafting;
import net.minecraft.StatList;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class BootstrapStats {

    public static void refresh() {
        boolean blockStatsInitialized = StatListAccessor.ric$getBlockStatsInitialized();
        boolean itemStatsInitialized = StatListAccessor.ric$getItemStatsInitialized();
        if (StatList.objectUseStats != null) {
            for (int id = 0; id < Math.min(Item.itemsList.length, StatList.objectUseStats.length); id++) {
                boolean initialized = id < 256 ? blockStatsInitialized : itemStatsInitialized;
                if (initialized && Item.itemsList[id] != null && StatList.objectUseStats[id] == null) {
                    StatListAccessor.ric$initUsableStats(StatList.objectUseStats, "stat.useItem", 0x1020000, id, id + 1);
                }
            }
        }
        if (StatList.objectBreakStats != null) {
            for (int id = 0; id < Math.min(Item.itemsList.length, StatList.objectBreakStats.length); id++) {
                boolean initialized = id < 256 ? blockStatsInitialized : itemStatsInitialized;
                if (initialized && Item.itemsList[id] != null && Item.itemsList[id].isDamageable() && StatList.objectBreakStats[id] == null) {
                    StatListAccessor.ric$initBreakStats(StatList.objectBreakStats, "stat.breakItem", 0x1030000, id, id + 1);
                }
            }
        }
        for (int id = 0; id < Math.min(Block.blocksList.length, StatList.mineBlockStatArray.length); id++) {
            Block block = Block.blocksList[id];
            if (block != null && block.getEnableStats() && StatList.mineBlockStatArray[id] == null) {
                StatBase stat = stat(0x1000000, id, "stat.mineBlock", block.getLocalizedName());
                StatList.mineBlockStatArray[id] = stat;
                StatList.objectMineStats.add(stat);
            }
        }
        StatListAccessor.ric$replaceAllSimilarBlocks(StatList.mineBlockStatArray);

        if (blockStatsInitialized && itemStatsInitialized) {
            if (StatList.objectCraftStats == null) StatList.initCraftableStats();
            Set<Integer> outputs = new HashSet<>();
            List<IRecipe> recipes = CraftingManager.getInstance().getRecipeList();
            for (IRecipe recipe : recipes) {
                ItemStack output = recipe.getRecipeOutput();
                if (output != null) outputs.add(output.itemID);
            }
            for (Object result : FurnaceRecipes.smelting().getSmeltingList().values()) outputs.add(((ItemStack) result).itemID);
            for (int id : outputs) {
                if (Item.itemsList[id] != null && StatList.objectCraftStats[id] == null) {
                    StatList.objectCraftStats[id] = stat(0x1010000, id, "stat.craftItem", Item.itemsList[id].getStatName());
                }
            }
            StatListAccessor.ric$replaceAllSimilarBlocks(StatList.objectCraftStats);
        }
    }

    private static StatBase stat(int base, int id, String key, String name) {
        StatBase existing = StatList.getStat(base + id);
        return existing != null ? existing : new StatCrafting(base + id,
                StatCollector.translateToLocalFormatted(key, name), id).registerStat();
    }
}

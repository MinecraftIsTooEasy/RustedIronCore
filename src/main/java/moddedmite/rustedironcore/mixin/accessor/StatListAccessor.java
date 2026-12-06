package moddedmite.rustedironcore.mixin.accessor;

import net.minecraft.StatBase;
import net.minecraft.StatList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(StatList.class)
public interface StatListAccessor {

    @Accessor("blockStatsInitialized")
    static boolean ric$getBlockStatsInitialized() {
        throw new AssertionError();
    }

    @Accessor("itemStatsInitialized")
    static boolean ric$getItemStatsInitialized() {
        throw new AssertionError();
    }

    @Invoker("initUsableStats")
    static StatBase[] ric$initUsableStats(StatBase[] stats, String key, int base, int start, int end) {
        throw new AssertionError();
    }

    @Invoker("initBreakStats")
    static StatBase[] ric$initBreakStats(StatBase[] stats, String key, int base, int start, int end) {
        throw new AssertionError();
    }

    @Invoker("replaceAllSimilarBlocks")
    static void ric$replaceAllSimilarBlocks(StatBase[] stats) {
        throw new AssertionError();
    }
}

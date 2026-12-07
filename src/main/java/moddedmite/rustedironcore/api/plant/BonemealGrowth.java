package moddedmite.rustedironcore.api.plant;

import net.minecraft.World;

import java.util.Random;

@FunctionalInterface
public interface BonemealGrowth {

    /**
     * Performs one real growth operation. False means invalid/unhandled with no mutation;
     * true includes valid operations with zero age increase, as with modern beetroot.
     * This capability does not change MITE's player-applied bone meal into a growth item.
     */
    boolean performBonemeal(World world, int x, int y, int z, Random random);
}

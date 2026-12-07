package moddedmite.rustedironcore.api.plant;

import net.minecraft.Block;
import net.minecraft.World;

@FunctionalInterface
public interface TillingRule {

    /** Pure query; null declines. Native permissions, hunger, durability and fertility remain in charge. */
    Block getTilledBlock(World world, int x, int y, int z);
}

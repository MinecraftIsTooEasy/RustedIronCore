package moddedmite.rustedironcore.api.plant;

import net.minecraft.Block;
import net.minecraft.World;

@FunctionalInterface
public interface CropGrowthModifier {

    /** Applied before native neighboring-soil contributions, not to the final growth rate. */
    float modifyBaseGrowth(Block plant, World world, int x, int y, int z, float baseGrowth);
}

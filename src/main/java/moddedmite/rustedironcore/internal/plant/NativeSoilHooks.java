package moddedmite.rustedironcore.internal.plant;

import moddedmite.rustedironcore.api.event.Handlers;
import moddedmite.rustedironcore.api.plant.SoilDefinition;
import net.minecraft.Block;
import net.minecraft.BlockFarmland;
import net.minecraft.World;

/** Local legacy comparison bridge only; world block identities are never replaced. */
public final class NativeSoilHooks {

    public static Block farmlandView(Block block, int metadata) {
        return Handlers.Plant.isFarmland(block, metadata) ? Block.tilledField : block;
    }

    public static int farmlandId(World world, int x, int y, int z, int original) {
        SoilDefinition soil = Handlers.Plant.getSoil(Block.getBlock(original));
        return soil != null && soil.isFarmland(world.getBlockMetadata(x, y, z))
                ? Block.tilledField.blockID : original;
    }

    public static int readMetadata(World world, int x, int y, int z, int metadata) {
        SoilDefinition soil = Handlers.Plant.getSoil(world.getBlock(x, y, z));
        if (soil == null || !soil.isFarmland(metadata)) return metadata;
        return BlockFarmland.setFertilized(soil.getMoisture(metadata), soil.isFertilized(metadata));
    }

    public static int writeMetadata(World world, int x, int y, int z, int metadata) {
        int current = world.getBlockMetadata(x, y, z);
        SoilDefinition soil = Handlers.Plant.getSoil(world.getBlock(x, y, z));
        if (soil == null || !soil.isFarmland(current)) return metadata;
        return soil.withFertilized(soil.withMoisture(current, BlockFarmland.getWetness(metadata)),
                BlockFarmland.isFertilized(metadata));
    }

    public static int treeSoilId(World world, int x, int y, int z, int original) {
        SoilDefinition soil = Handlers.Plant.getSoil(Block.getBlock(original));
        return soil != null && soil.supportsTrees(world.getBlockMetadata(x, y, z)) ? Block.dirt.blockID : original;
    }

    public static boolean preserveTreeSoil(World world, int x, int y, int z, int replacement) {
        if (replacement != Block.dirt.blockID) return false;
        SoilDefinition soil = Handlers.Plant.getSoil(world.getBlock(x, y, z));
        return soil != null && soil.preservesTreeSoil(world.getBlockMetadata(x, y, z));
    }
}

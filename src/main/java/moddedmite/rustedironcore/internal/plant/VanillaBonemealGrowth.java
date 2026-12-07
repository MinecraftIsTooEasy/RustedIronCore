package moddedmite.rustedironcore.internal.plant;

import net.minecraft.Block;
import net.minecraft.BlockCocoa;
import net.minecraft.BlockCrops;
import net.minecraft.BlockSapling;
import net.minecraft.BlockStem;
import net.minecraft.World;

import java.util.Random;

/** Explicit modern growth operation; never replaces MITE's normal bone-meal disease treatment. */
public final class VanillaBonemealGrowth {

    public static boolean performBonemeal(World world, int x, int y, int z, Random random) {
        Block plant = world.getBlock(x, y, z);
        if (plant instanceof BlockCrops crop) {
            int metadata = world.getBlockMetadata(x, y, z);
            if (crop.isDead() || crop.isBlighted(metadata) || crop.isMature(metadata)) return false;
            int growth = Math.min(crop.getMaxGrowth(), crop.getGrowth(metadata) + 2 + random.nextInt(4));
            return world.setBlockMetadataWithNotify(x, y, z, metadata & ~crop.getGrowthBits() | growth, 2);
        }
        if (plant instanceof BlockStem stem) {
            int metadata = world.getBlockMetadata(x, y, z);
            if (BlockStem.isDead(metadata) || BlockStem.getGrowth(metadata) >= 7) return false;
            int growth = Math.min(7, BlockStem.getGrowth(metadata) + 2 + random.nextInt(4));
            boolean changed = world.setBlockMetadataWithNotify(x, y, z, BlockStem.setGrowth(metadata, growth), 2);
            if (growth == 7) changed |= stem.updateTick(world, x, y, z, random);
            return changed;
        }
        if (plant instanceof BlockCocoa) {
            int metadata = world.getBlockMetadata(x, y, z);
            int growth = BlockCocoa.func_72219_c(metadata);
            return growth < 2 && world.setBlockMetadataWithNotify(x, y, z,
                    (growth + 1) << 2 | BlockCocoa.getDirection(metadata), 2);
        }
        if (plant instanceof BlockSapling sapling) {
            sapling.markOrGrowMarked(world, x, y, z, random);
            return true;
        }
        return false;
    }
}

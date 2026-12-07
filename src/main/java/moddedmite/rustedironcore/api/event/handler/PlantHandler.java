package moddedmite.rustedironcore.api.event.handler;

import moddedmite.rustedironcore.api.plant.BonemealDefinition;
import moddedmite.rustedironcore.api.plant.BonemealGrowth;
import moddedmite.rustedironcore.api.plant.CropGrowthModifier;
import moddedmite.rustedironcore.api.plant.SoilDefinition;
import moddedmite.rustedironcore.api.plant.TillingRule;
import moddedmite.rustedironcore.internal.plant.VanillaBonemealGrowth;
import net.minecraft.Block;
import net.minecraft.BlockFarmland;
import net.minecraft.World;
import net.minecraft.WorldGenerator;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;

/** Register during initialization. Queries perform identity lookups, not per-tick registry scans. */
public final class PlantHandler {

    private final Map<Block, SoilDefinition> soils = new IdentityHashMap<>();
    private final Map<Block, TillingRule> tilling = new IdentityHashMap<>();
    private final Map<Block, BonemealDefinition> bonemeal = new IdentityHashMap<>();
    private final List<CropGrowthModifier> growthModifiers = new ArrayList<>();
    private final List<Class<? extends WorldGenerator>> treeGenerators = new ArrayList<>();

    public void registerSoil(Block block, SoilDefinition definition) {
        registerOwned(this.soils, block, definition);
    }

    public void registerTilling(Block block, TillingRule rule) {
        registerOwned(this.tilling, block, rule);
    }

    public void registerBonemeal(Block block, BonemealGrowth growth) {
        registerBonemeal(block, false, growth);
    }

    public void registerBonemeal(Block block, boolean plantedFromBelow, BonemealGrowth growth) {
        registerOwned(this.bonemeal, block,
                new BonemealDefinition(plantedFromBelow, Objects.requireNonNull(growth, "growth")));
    }

    public void registerBaseGrowthModifier(CropGrowthModifier modifier) {
        this.growthModifiers.add(Objects.requireNonNull(modifier, "modifier"));
    }

    public SoilDefinition getSoil(Block block) {
        return this.soils.get(block);
    }

    /** Enables soil preservation for a custom generator using WorldGenerator's placement helpers. */
    public void registerTreeGenerator(Class<? extends WorldGenerator> generator) {
        this.treeGenerators.add(Objects.requireNonNull(generator, "generator"));
    }

    public boolean isRegisteredTreeGenerator(WorldGenerator generator) {
        for (Class<? extends WorldGenerator> type : this.treeGenerators) {
            if (type.isInstance(generator)) return true;
        }
        return false;
    }

    public boolean supportsTrees(Block block, int metadata) {
        SoilDefinition soil = getSoil(block);
        return soil != null ? soil.supportsTrees(metadata) : block == Block.dirt || block == Block.grass;
    }

    public boolean isFarmland(Block block, int metadata) {
        SoilDefinition soil = getSoil(block);
        return soil != null ? soil.isFarmland(metadata) : block instanceof BlockFarmland;
    }

    public boolean supportsPlainsPlants(Block block, int metadata) {
        SoilDefinition soil = getSoil(block);
        return soil != null ? soil.supportsPlainsPlants(metadata)
                : block == Block.dirt || block == Block.grass || block == Block.tilledField;
    }

    public boolean canSustainPlant(Block plant, int plantMetadata, Block soilBlock, int soilMetadata, boolean nativeResult) {
        SoilDefinition soil = getSoil(soilBlock);
        if (soil == null) return nativeResult;
        return switch (soil.canSustainPlant(plant, plantMetadata, soilMetadata)) {
            case ALLOW -> true;
            case DENY -> false;
            case DEFAULT -> nativeResult;
        };
    }

    public Block getTilledBlock(World world, int x, int y, int z) {
        TillingRule rule = this.tilling.get(world.getBlock(x, y, z));
        return rule == null ? null : rule.getTilledBlock(world, x, y, z);
    }

    public float modifyBaseGrowth(Block plant, World world, int x, int y, int z, float growth) {
        for (CropGrowthModifier modifier : this.growthModifiers) {
            growth = modifier.modifyBaseGrowth(plant, world, x, y, z, growth);
        }
        return growth;
    }

    public boolean isPlantedFromBelow(Block block) {
        BonemealDefinition definition = this.bonemeal.get(block);
        return definition != null && definition.plantedFromBelow();
    }

    public boolean performBonemeal(World world, int x, int y, int z, Random random) {
        if (world.isRemote) return false;
        BonemealDefinition definition = this.bonemeal.get(world.getBlock(x, y, z));
        // A registered handler owns the decision: false must not fall through to a vanilla approximation.
        return definition != null ? definition.growth().performBonemeal(world, x, y, z, random)
                : VanillaBonemealGrowth.performBonemeal(world, x, y, z, random);
    }

    private static <T> void registerOwned(Map<Block, T> registry, Block block, T definition) {
        Objects.requireNonNull(block, "block");
        Objects.requireNonNull(definition, "definition");
        if (registry.putIfAbsent(block, definition) != null) {
            throw new IllegalStateException("Plant capability already registered for block " + block.blockID);
        }
    }
}

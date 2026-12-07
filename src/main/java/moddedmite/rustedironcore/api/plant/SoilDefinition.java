package moddedmite.rustedironcore.api.plant;

import net.minecraft.Block;
import net.minecraft.BlockFarmland;

/** A block's soil capabilities. Register one definition per owned soil block. */
public interface SoilDefinition {

    default PlantSupportResult canSustainPlant(Block plant, int plantMetadata, int soilMetadata) {
        return PlantSupportResult.DEFAULT;
    }

    /**
     * Includes MITE's farmland placement exception for non-full-height soil.
     * The plant's isLegalOn check and all other placement checks still apply.
     */
    default boolean isFarmland(int metadata) {
        return false;
    }

    default boolean supportsPlainsPlants(int metadata) {
        return false;
    }

    default boolean supportsTrees(int metadata) {
        return false;
    }

    default boolean preservesTreeSoil(int metadata) {
        return false;
    }

    default boolean supportsMushroomsInDaylight(int metadata) {
        return false;
    }

    /**
     * Returns native moisture in 0-7. Override these four methods for a different metadata layout;
     * the write methods must preserve all unrelated state bits.
     */
    default int getMoisture(int metadata) {
        return BlockFarmland.getWetness(metadata);
    }

    default int withMoisture(int metadata, int moisture) {
        return BlockFarmland.setWetness(metadata, moisture);
    }

    default boolean isFertilized(int metadata) {
        return BlockFarmland.isFertilized(metadata);
    }

    default int withFertilized(int metadata, boolean fertilized) {
        return BlockFarmland.setFertilized(metadata, fertilized);
    }
}

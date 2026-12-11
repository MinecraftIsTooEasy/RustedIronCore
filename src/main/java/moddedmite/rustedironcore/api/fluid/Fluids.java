package moddedmite.rustedironcore.api.fluid;

import moddedmite.rustedironcore.api.RicRegistry;
import moddedmite.rustedironcore.api.util.VesselUtil;
import net.minecraft.BlockFlowing;
import net.minecraft.BlockStationary;
import net.minecraft.CreativeTabs;
import net.minecraft.ItemBucket;
import net.minecraft.Material;
import net.minecraft.MaterialLiquid;
import net.minecraft.ResourceLocation;
import net.xiaoyu233.fml.reload.utils.IdUtil;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Registers source and flowing blocks for custom MITE liquids during game registration.
 */
public final class Fluids {
    private static final Map<ResourceLocation, RegisteredFluid> BY_ID = new HashMap<>();
    private static final Map<Material, RegisteredFluid> BY_MATERIAL = new IdentityHashMap<>();

    private Fluids() {
    }

    /**
     * Registers a new liquid on both physical sides from the game's registry entrypoint.
     * Texture IDs are relative to the block atlas, without a file extension.
     * Each fluid must have its own material. Register fluids in a stable order to preserve block IDs.
     */
    public static RegisteredFluid register(ResourceLocation id, MaterialLiquid material,
                                           ResourceLocation stillTexture, ResourceLocation flowingTexture,
                                           int tickRate) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(material, "material");
        Objects.requireNonNull(stillTexture, "stillTexture");
        Objects.requireNonNull(flowingTexture, "flowingTexture");
        if (tickRate <= 0) {
            throw new IllegalArgumentException("Fluid tick rate must be positive");
        }
        ResourceLocation flowingId = new ResourceLocation(id.getResourceDomain(), id.getResourcePath() + "_flowing");
        if (isBlockIdUsed(id) || isBlockIdUsed(flowingId)) {
            throw new IllegalArgumentException("Duplicate fluid ID: " + id);
        }
        if (material == Material.water || material == Material.lava || BY_MATERIAL.containsKey(material)) {
            throw new IllegalArgumentException("Fluid material already in use: " + material);
        }

        material.setLiquid(true);
        // FML allocates descending IDs. MITE expects the still block immediately after the flowing block.
        int stillId = IdUtil.getNextBlockID();
        BlockFlowing flowing = new BlockFlowing(IdUtil.getNextBlockID(), material);
        BlockStationary still = new BlockStationary(stillId, material);
        RicRegistry registry = RicRegistry.getInstance();
        registry.registerBlock(flowing, flowingId, flowingTexture);
        registry.registerBlock(still, id, stillTexture);

        RegisteredFluid fluid = new RegisteredFluid(id, material, still, flowing, stillTexture, flowingTexture, tickRate);
        BY_ID.put(id, fluid);
        BY_MATERIAL.put(material, fluid);
        return fluid;
    }

    private static boolean isBlockIdUsed(ResourceLocation id) {
        if (BY_ID.containsKey(id)) {
            return true;
        }
        String path = id.getResourcePath();
        String suffix = "_flowing";
        return path.endsWith(suffix) && BY_ID.containsKey(new ResourceLocation(
                id.getResourceDomain(), path.substring(0, path.length() - suffix.length())));
    }

    /** Returns the registered custom liquid with this ID, or null. */
    public static RegisteredFluid find(ResourceLocation id) {
        return BY_ID.get(id);
    }

    /** Returns the registered custom liquid for this material, or null. */
    public static RegisteredFluid find(Material material) {
        return BY_MATERIAL.get(material);
    }

    /**
     * Creates the filled form of an existing empty bucket. Only materials registered here
     * (or supplied via VesselUtil) can collect this liquid by hand.
     */
    public static ItemBucket registerBucket(RegisteredFluid fluid, ItemBucket emptyBucket, ResourceLocation id,
                                            ResourceLocation texture, CreativeTabs tab) {
        Objects.requireNonNull(fluid, "fluid");
        Objects.requireNonNull(emptyBucket, "emptyBucket");
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(texture, "texture");
        if (find(fluid.material()) != fluid) {
            throw new IllegalArgumentException("Expected a registered fluid");
        }
        if (!emptyBucket.isEmpty()) {
            throw new IllegalArgumentException("Expected an empty bucket");
        }

        Material vesselMaterial = emptyBucket.getVesselMaterial();
        if (VesselUtil.getBucket(vesselMaterial, fluid.material()).isPresent()) {
            throw new IllegalArgumentException("Bucket already registered for " + fluid.id() + ": " + vesselMaterial);
        }
        ItemBucket filled = new ItemBucket(IdUtil.getNextItemID(), vesselMaterial, fluid.material());
        RicRegistry.getInstance().registerItem(filled, id, texture);
        filled.setCreativeTab(tab);
        return filled;
    }
}

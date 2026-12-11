package moddedmite.rustedironcore.api.fluid;

import net.minecraft.BlockFluid;
import net.minecraft.MaterialLiquid;
import net.minecraft.ResourceLocation;

/** The native blocks and rendering settings of a custom liquid registered through {@link Fluids}. */
public record RegisteredFluid(ResourceLocation id, MaterialLiquid material, BlockFluid still, BlockFluid flowing,
                              ResourceLocation stillTexture, ResourceLocation flowingTexture, int tickRate) {
}

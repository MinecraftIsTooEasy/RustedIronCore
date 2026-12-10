package moddedmite.rustedironcore.api.model.equipment;

import moddedmite.rustedironcore.api.model.JsonModelRenderType;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchTextureResolver;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/** Geometry callback supplied to an equipment appearance extension; client render thread only. */
@FunctionalInterface
@Environment(EnvType.CLIENT)
public interface EquipmentModelDraw {

    /**
     * Draws the already sampled geometry without advancing animation or dispatching effects.
     * The renderer restores its own GL state; an extension must also restore state it changes.
     * @param textures texture bindings and optional texture mask; non-null
     * @param material alpha/blend/sampling contract; non-null
     * @param packedLight native sky/block light for this pass
     * @param color ARGB multiplier; white is 0xFFFFFFFF
     */
    void draw(BlockbenchTextureResolver textures, JsonModelRenderType material, int packedLight, int color);
}

package moddedmite.rustedironcore.api.model.equipment;

import moddedmite.rustedironcore.api.model.JsonModelRenderType;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchTextureResolver;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/**
 * Optional appearance adapter for BB equipment, independent of animation and inventory ownership.
 * Extensions compose in registration order around the normal draw. They run on the client render
 * thread, must not advance game state, and must restore any state they change even on failure.
 * The same sampled geometry can be submitted with different bindings/light for texture overlays.
 * Equipment enchantment glint is submitted separately and does not rerun this extension.
 */
@FunctionalInterface
@Environment(EnvType.CLIENT)
public interface EquipmentRenderExtension {

    /**
     * Delegates the base draw and any adapter-owned overlays to the next extension/renderer.
     * Arguments and entries are non-null; the context may have no holder for GUI/dropped views.
     * @param context current equipment sample
     * @param textures original texture resolver
     * @param material current material contract
     * @param packedLight current native sky/block light
     * @param color current ARGB multiplier
     * @param next continuation using the same pose and appearance; invoke for each required pass
     */
    void render(EquipmentRenderContext context, BlockbenchTextureResolver textures,
                JsonModelRenderType material, int packedLight, int color, EquipmentModelDraw next);
}

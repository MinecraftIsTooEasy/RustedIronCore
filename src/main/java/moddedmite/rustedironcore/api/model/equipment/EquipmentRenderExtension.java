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
 * Equipment enchantment glint is submitted separately and does not rerun {@link #render}; its
 * appearance is selected once per foil-bearing equipment stack through {@link #glint}.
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

    /**
     * Selects the glint appearance after the base layers, in registration order. The default keeps
     * the previous extension's selection, so existing texture-only extensions remain compatible.
     * Called only for geometry whose model enables foil; it neither creates another geometry pass
     * nor reevaluates animation. This must be a pure render-thread query without GL state changes.
     * @param context current equipment sample; slot is non-null only for worn native armor
     * @param glint previous selection, initially {@link EquipmentGlint#ARMOR} for worn equipment
     *              or {@link EquipmentGlint#ITEM} for item views; non-null
     * @return selected appearance; non-null, zero strength suppresses its contribution
     */
    default EquipmentGlint glint(EquipmentRenderContext context, EquipmentGlint glint) {
        return glint;
    }
}

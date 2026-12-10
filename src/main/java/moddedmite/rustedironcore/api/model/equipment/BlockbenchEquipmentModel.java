package moddedmite.rustedironcore.api.model.equipment;

import huix.glacier.util.Identifier;

import moddedmite.rustedironcore.api.model.JsonModelRenderType;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchAppearance;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchModel;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchPose;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.ItemArmor;

import java.util.Map;
import java.util.Objects;

/**
 * Shared client equipment definition. Override the pure sampling methods for animations, variants,
 * dye/overlay/trim layers or runtime appearances; never advance effect timelines from rendering.
 * RIC loads resources lazily and rebuilds native rigs after resource reload.
 */
@Environment(EnvType.CLIENT)
public class BlockbenchEquipmentModel {

    private final Identifier resource;
    private final Map<String, HumanoidPart> bindings;

    /**
     * Creates an item-only model, drawn under the existing JSON display transforms.
     * @param resource complete model path with extension; non-null
     */
    public BlockbenchEquipmentModel(Identifier resource) {
        this(resource, Map.of());
    }

    /**
     * Creates a wearable humanoid model with explicit bone bindings. Each rendered node must have
     * a bound ancestor (or be bound itself). Names must be unique; UUIDs are accepted directly.
     * The model uses Blockbench's Java export coordinates: X left, Y up, feet at Y=0/head at Y=24.
     * @param resource complete model path with extension; non-null
     * @param bindings node UUID/unique name to native humanoid part; non-null and immutable on copy
     */
    public BlockbenchEquipmentModel(Identifier resource, Map<String, HumanoidPart> bindings) {
        this.resource = Objects.requireNonNull(resource);
        this.bindings = Map.copyOf(bindings);
    }

    /** @return complete resource path; never null */
    public final Identifier resource() {
        return this.resource;
    }

    /** @return immutable explicit bone bindings; empty for item-only models */
    public final Map<String, HumanoidPart> bindings() {
        return this.bindings;
    }

    /**
     * Samples model animation before inheriting native joints. No equipment state is cached here.
     * @param model loaded shared resource
     * @param context current wearer/stack/view
     * @return pose for this model; non-null
     */
    public BlockbenchPose pose(BlockbenchModel model, EquipmentRenderContext context) {
        return model.bindPose();
    }

    /**
     * @param model loaded resource
     * @param context current wearer/stack/view
     * @return visibility, texture and light overrides; non-null
     */
    public BlockbenchAppearance appearance(BlockbenchModel model, EquipmentRenderContext context) {
        return BlockbenchAppearance.DEFAULT;
    }

    /**
     * Layers render in list order; use independent definitions for dyeable base and neutral overlay.
     * @param context current wearer/stack/view
     * @return ARGB multiplier; defaults to the native armor dye color, or white for other items
     */
    public int color(EquipmentRenderContext context) {
        if (context.stack().getItem() instanceof ItemArmor armor)
            return 0xFF000000 | armor.getColor(context.stack()) & 0xFFFFFF;
        return 0xFFFFFFFF;
    }

    /**
     * @param context current wearer/stack/view
     * @return material contract; default CUTOUT_MIPPED_ALL, never null
     */
    public JsonModelRenderType material(EquipmentRenderContext context) {
        return JsonModelRenderType.CUTOUT_MIPPED_ALL;
    }

    /**
     * @param context current wearer/stack/view
     * @return whether this geometry receives enchantment glint; default uses the stack enchantments
     */
    public boolean hasFoil(EquipmentRenderContext context) {
        return context.stack().hasEffect();
    }
}

package moddedmite.rustedironcore.api.model.equipment;

import huix.glacier.util.Identifier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

import java.util.Objects;

/**
 * Immutable appearance of an equipment enchantment glint. Selection runs on the client render
 * thread, after the base layers; it does not enable foil on otherwise unenchanted geometry.
 * Texture scrolling, depth equality and blending retain RIC's Java equipment/item glint rules.
 * A colored texture is multiplied by the tint; use a neutral texture when replacing its hue.
 *
 * @param texture full namespaced texture path, including extension; non-null, resolved on each draw
 * @param color ARGB multiplier, independent of armor dye; alpha also scales glint strength
 * @param strength glint intensity before the color's alpha, finite and in the range [0, 1]
 */
@Environment(EnvType.CLIENT)
public record EquipmentGlint(Identifier texture, int color, float strength) {

    /** Default Java armor/attachment glint, with an untinted entity texture and intensity 0.75. */
    public static final EquipmentGlint ARMOR = new EquipmentGlint(
            new Identifier("rusted_iron_core:textures/misc/enchanted_glint_entity.png"), 0xFFFFFFFF, 0.75F);

    /** Default Java inventory/held/dropped item glint, with an untinted item texture and intensity 0.75. */
    public static final EquipmentGlint ITEM = new EquipmentGlint(
            new Identifier("rusted_iron_core:textures/misc/enchanted_glint_item.png"), 0xFFFFFFFF, 0.75F);

    /**
     * Validates an immutable appearance; construction does not load a texture or change GL state.
     * @param texture full texture identifier; non-null
     * @param color ARGB multiplier
     * @param strength finite intensity in [0, 1]
     * @throws NullPointerException if texture is null
     * @throws IllegalArgumentException if strength is non-finite or outside [0, 1]
     */
    public EquipmentGlint {
        Objects.requireNonNull(texture, "texture");
        if (!Float.isFinite(strength) || strength < 0 || strength > 1)
            throw new IllegalArgumentException("Glint strength must be finite and in [0, 1]");
    }
}

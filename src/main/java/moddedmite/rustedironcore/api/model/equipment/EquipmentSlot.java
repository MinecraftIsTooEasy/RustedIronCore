package moddedmite.rustedironcore.api.model.equipment;

import net.minecraft.EntityLivingBase;
import net.minecraft.ItemStack;

/** Native MITE equipment slots, using Java's HEAD/CHEST/LEGS/FEET/MAINHAND names. */
public enum EquipmentSlot {

    /** Main held item. */
    MAINHAND(0),
    /** Boots. */
    FEET(1),
    /** Leggings; selects the inner armor model. */
    LEGS(2),
    /** Chestplate. */
    CHEST(3),
    /** Helmet. */
    HEAD(4);

    private final int nativeIndex;

    EquipmentSlot(int nativeIndex) {
        this.nativeIndex = nativeIndex;
    }

    /**
     * Reads the actual synchronized equipment without caching an inventory snapshot.
     * @param entity wearer; non-null
     * @return equipped stack, or null when empty
     */
    public ItemStack getItem(EntityLivingBase entity) {
        return entity.getCurrentItemOrArmor(this.nativeIndex);
    }

    /**
     * @param armorType native ItemArmor type, 0=helmet through 3=boots
     * @return corresponding armor slot
     * @throws IllegalArgumentException for values outside 0..3
     */
    public static EquipmentSlot armor(int armorType) {
        return switch (armorType) {
            case 0 -> HEAD;
            case 1 -> CHEST;
            case 2 -> LEGS;
            case 3 -> FEET;
            default -> throw new IllegalArgumentException("Invalid native armor type: " + armorType);
        };
    }
}

package moddedmite.rustedironcore.api.model.equipment;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.ModelBiped;
import net.minecraft.ModelRenderer;

/** Java HumanoidModel parts, mapped to the already animated native ModelBiped. */
@Environment(EnvType.CLIENT)
public enum HumanoidPart {

    /** Head joint. */
    HEAD,
    /** Hat joint; follows the native headwear part. */
    HAT,
    /** Torso joint, including its actual sneak/swing rotation. */
    BODY,
    /** Right arm joint. */
    RIGHT_ARM,
    /** Left arm joint. */
    LEFT_ARM,
    /** Right leg joint. */
    RIGHT_LEG,
    /** Left leg joint. */
    LEFT_LEG;

    /**
     * @param model actual parent humanoid model; non-null
     * @return native part; never null
     */
    public ModelRenderer getPart(ModelBiped model) {
        return switch (this) {
            case HEAD -> model.bipedHead;
            case HAT -> model.bipedHeadwear;
            case BODY -> model.bipedBody;
            case RIGHT_ARM -> model.bipedRightArm;
            case LEFT_ARM -> model.bipedLeftArm;
            case RIGHT_LEG -> model.bipedRightLeg;
            case LEFT_LEG -> model.bipedLeftLeg;
        };
    }

    /**
     * HumanoidArmorLayer.setPartVisibility's exact armor masks.
     * @param slot armor slot, or null to include every bound attachment part
     * @return whether this part belongs to the selected armor piece
     */
    public boolean isVisible(EquipmentSlot slot) {
        if (slot == null) return true;
        return switch (slot) {
            case HEAD -> this == HEAD || this == HAT;
            case CHEST -> this == BODY || this == RIGHT_ARM || this == LEFT_ARM;
            case LEGS -> this == BODY || this == RIGHT_LEG || this == LEFT_LEG;
            case FEET -> this == RIGHT_LEG || this == LEFT_LEG;
            case MAINHAND -> false;
        };
    }
}

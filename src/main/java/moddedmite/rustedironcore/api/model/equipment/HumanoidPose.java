package moddedmite.rustedironcore.api.model.equipment;

import moddedmite.rustedironcore.api.model.blockbench.BlockbenchHumanoidModel;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchMatrix;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.ModelBiped;

import java.util.EnumMap;
import java.util.Map;

/**
 * Immutable final humanoid joint transforms, including root, age scaling and external animation.
 * Matrices map joint-local native pixels to native model-space pixels (X right, Y down).
 * Each contribution is already included once; do not append another child or animation transform.
 * Snapshots contain no entity/model references and may be read without a GL context.
 *
 * @param parts complete map of the seven humanoid parts; copied, non-null
 */
@Environment(EnvType.CLIENT)
public record HumanoidPose(Map<HumanoidPart, BlockbenchMatrix> parts) {

    /**
     * Copies a complete joint snapshot without GL calls.
     * @param parts all seven final joint matrices; keys/values must be non-null
     * @throws IllegalArgumentException if any humanoid part is missing
     */
    public HumanoidPose {
        parts = Map.copyOf(parts);
        for (HumanoidPart part : HumanoidPart.values())
            if (!parts.containsKey(part)) throw new IllegalArgumentException("Missing humanoid joint: " + part);
    }

    /**
     * Reads the native field poses on the render thread, including native child transforms.
     * Temporary external rendering matrices require the live capture API instead.
     * @param model animated parent; non-null
     * @return independent native snapshot; never null
     */
    public static HumanoidPose fromModel(ModelBiped model) {
        Map<HumanoidPart, BlockbenchMatrix> parts = new EnumMap<>(HumanoidPart.class);
        for (HumanoidPart part : HumanoidPart.values())
            parts.put(part, BlockbenchHumanoidModel.partMatrix(model, part));
        return new HumanoidPose(parts);
    }
}

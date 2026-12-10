package moddedmite.rustedironcore.mixin.util;

import net.minecraft.PotionEffect;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(PotionEffect.class)
public abstract class PotionEffectMixin {

    @ModifyArg(method = "readCustomPotionEffectFromNBT", at = @At(value = "INVOKE", target = "Lnet/minecraft/PotionEffect;<init>(IIIZ)V"), index = 0)
    private static int readUnsignedPotionId(int id) {
        // FML allows 256 effects; the native byte tag must be decoded as unsigned too.
        return id & 255;
    }
}

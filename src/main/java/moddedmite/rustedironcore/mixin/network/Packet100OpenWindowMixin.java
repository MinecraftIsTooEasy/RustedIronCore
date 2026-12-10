package moddedmite.rustedironcore.mixin.network;

import moddedmite.rustedironcore.api.gui.WindowType;
import moddedmite.rustedironcore.api.gui.WindowTypes;

import net.minecraft.Packet100OpenWindow;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Packet100OpenWindow.class)
public abstract class Packet100OpenWindowMixin {

    @Shadow
    public int inventoryType;

    @Shadow
    public boolean has_set_coords;

    @Inject(method = "hasCoords", at = @At("HEAD"), cancellable = true)
    private void useRegisteredLayout(CallbackInfoReturnable<Boolean> cir) {
        if (this.inventoryType == -1) {
            cir.setReturnValue(this.has_set_coords);
            return;
        }
        WindowType type = WindowTypes.get(this.inventoryType);
        if (type != null) cir.setReturnValue(type.hasCoordinates());
    }
}

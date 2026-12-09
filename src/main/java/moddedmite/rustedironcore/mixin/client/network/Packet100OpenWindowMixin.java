package moddedmite.rustedironcore.mixin.client.network;

import moddedmite.rustedironcore.client.api.ClientWindowRegistry;

import net.minecraft.EntityClientPlayerMP;
import net.minecraft.Packet100OpenWindow;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Packet100OpenWindow.class)
public abstract class Packet100OpenWindowMixin {

    @Inject(method = "handleOpenWindow", at = @At("HEAD"), cancellable = true)
    private void openRegisteredWindow(EntityClientPlayerMP player, CallbackInfo ci) {
        if (ClientWindowRegistry.handleOpenWindow(player, (Packet100OpenWindow) (Object) this))
            ci.cancel();
    }
}

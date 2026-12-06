package moddedmite.rustedironcore.mixin.fml;

import com.google.common.eventbus.EventBus;
import com.google.common.eventbus.SubscriberExceptionHandler;
import moddedmite.rustedironcore.internal.client.BootstrapClientEvents;
import moddedmite.rustedironcore.internal.event.BootstrapEventBus;
import net.fabricmc.api.EnvType;
import net.xiaoyu233.fml.FishModLoader;
import net.xiaoyu233.fml.reload.event.MITEEvents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = MITEEvents.class, remap = false)
public class MITEEventsMixin {

    @Redirect(method = "<clinit>", at = @At(value = "NEW", target = "com/google/common/eventbus/EventBus"))
    private static EventBus createEventBus(SubscriberExceptionHandler exceptionHandler) {
        BootstrapEventBus bus = new BootstrapEventBus(exceptionHandler);
        if (FishModLoader.getEnvironmentType() == EnvType.CLIENT) {
            BootstrapClientEvents.configure(bus);
        }
        return bus;
    }
}

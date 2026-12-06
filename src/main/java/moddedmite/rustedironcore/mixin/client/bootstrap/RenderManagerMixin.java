package moddedmite.rustedironcore.mixin.client.bootstrap;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import moddedmite.rustedironcore.internal.event.BootstrapEvents;
import net.minecraft.RenderManager;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;

@Mixin(value = RenderManager.class, priority = 0)
public class RenderManagerMixin {

    @WrapOperation(method = "<init>", at = @At(value = "FIELD", target = "Lnet/minecraft/RenderManager;entityRenderMap:Ljava/util/Map;", opcode = Opcodes.PUTFIELD))
    private void beginRegistration(RenderManager manager, Map<?, ?> renderers, Operation<Void> original) {
        original.call(manager, renderers);
        BootstrapEvents.enter(manager);
    }
}

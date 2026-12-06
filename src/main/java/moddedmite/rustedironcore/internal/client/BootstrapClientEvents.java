package moddedmite.rustedironcore.internal.client;

import moddedmite.rustedironcore.internal.event.BootstrapEventBus;
import moddedmite.rustedironcore.internal.event.BootstrapEvents;
import moddedmite.rustedironcore.internal.event.RegistrationPhase;
import moddedmite.rustedironcore.mixin.accessor.RenderManagerAccessor;
import moddedmite.rustedironcore.mixin.accessor.TileEntityRendererAccessor;
import net.minecraft.Entity;
import net.minecraft.Render;
import net.minecraft.RenderManager;
import net.minecraft.TileEntityRenderer;
import net.xiaoyu233.fml.reload.event.EntityRendererRegistryEvent;
import net.xiaoyu233.fml.reload.event.SoundsRegisterEvent;
import net.xiaoyu233.fml.reload.event.TileEntityRendererRegisterEvent;

import java.util.Map;

public class BootstrapClientEvents {

    public static void configure(BootstrapEventBus bus) {
        bus.track(SoundsRegisterEvent.class, event -> bus.registration(RegistrationPhase.SOUNDS, event));
        bus.track(EntityRendererRegistryEvent.class, event -> {
            RenderManager manager = BootstrapEvents.owner(RenderManager.class);
            return bus.registration(RegistrationPhase.RENDERERS, event, EntityRendererRegistryEvent::new, replay -> {
                Map<Class<? extends Entity>, Render> renderers = ((RenderManagerAccessor) (Object) manager).ric$getEntityRenderMap();
                renderers.putAll(replay.getRendererMap());
                replay.getRendererMap().values().forEach(renderer -> renderer.setRenderManager(manager));
            }).afterPost(() -> BootstrapEvents.exit(manager));
        });
        bus.track(TileEntityRendererRegisterEvent.class, event -> {
            TileEntityRenderer manager = BootstrapEvents.owner(TileEntityRenderer.class);
            return bus.registration(RegistrationPhase.RENDERERS, event, () -> new TileEntityRendererRegisterEvent((type, renderer) -> {
                ((TileEntityRendererAccessor) manager).ric$getSpecialRendererMap().put(type, renderer);
                renderer.setTileEntityRenderer(manager);
            }), ignored -> {}).afterPost(() -> BootstrapEvents.exit(manager));
        });
    }
}

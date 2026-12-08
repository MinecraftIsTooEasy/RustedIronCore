package moddedmite.rustedironcore.internal.client.render;

import net.minecraft.Entity;
import net.minecraft.Render;
import net.minecraft.ResourceLocation;

/**
 * Interaction has no visible geometry. RenderManager still owns optional debug hitbox rendering.
 */
public final class InteractionRenderer extends Render {

    @Override
    public void doRender(
            Entity entity, double x, double y, double z, float yaw, float partialTick) {
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return null;
    }
}

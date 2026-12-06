package moddedmite.rustedironcore.mixin.accessor;

import net.minecraft.Entity;
import net.minecraft.Render;
import net.minecraft.RenderManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(RenderManager.class)
public interface RenderManagerAccessor {

    @Accessor("entityRenderMap")
    Map<Class<? extends Entity>, Render> ric$getEntityRenderMap();
}

package moddedmite.rustedironcore.mixin.accessor;

import net.minecraft.TileEntity;
import net.minecraft.TileEntityRenderer;
import net.minecraft.TileEntitySpecialRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(TileEntityRenderer.class)
public interface TileEntityRendererAccessor {

    @Accessor("specialRendererMap")
    Map<Class<? extends TileEntity>, TileEntitySpecialRenderer> ric$getSpecialRendererMap();
}

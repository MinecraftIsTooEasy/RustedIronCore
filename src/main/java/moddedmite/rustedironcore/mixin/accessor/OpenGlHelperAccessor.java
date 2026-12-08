package moddedmite.rustedironcore.mixin.accessor;

import net.minecraft.OpenGlHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(OpenGlHelper.class)
public interface OpenGlHelperAccessor {

    @Accessor("current_lightmap_texture_coords_param_2")
    static float ric$getBlockLight() {
        throw new AssertionError();
    }

    @Accessor("current_lightmap_texture_coords_param_3")
    static float ric$getSkyLight() {
        throw new AssertionError();
    }
}

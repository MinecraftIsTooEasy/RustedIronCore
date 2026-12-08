package moddedmite.rustedironcore.api.event.listener;

import moddedmite.rustedironcore.api.model.JsonModelRegistry;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/**
 * Client setup listener registered through {@code Handlers.JsonModel}; runs before texture stitching.
 */
@Environment(EnvType.CLIENT)
public interface IJsonModelListener {

    /**
     * Declares resource/renderer bindings; do not load textures or issue GL draws in this callback.
     */
    default void onJsonModelRegister(JsonModelRegistry registry) {
    }
}

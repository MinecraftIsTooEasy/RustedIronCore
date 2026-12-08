package moddedmite.rustedironcore.api.model;

import moddedmite.rustedironcore.internal.client.render.TransparencyPipeline;
import moddedmite.rustedironcore.internal.config.RICConfig;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/**
 * Optional client transparency output-stage integration, disabled by default.
 * Calls must run on the client render thread. Enabling requires an OpenGL 3.2 context;
 * an unsupported context throws when the next frame begins rather than falling back.
 */
@Environment(EnvType.CLIENT)
public final class FabulousTransparency {

    /**
     * Returns the configured flag, without checking GPU support or whether a frame is active.
     */
    public static boolean isEnabled() {
        return RICConfig.FabulousTransparency.get();
    }

    /**
     * Changes the in-memory setting; the next frame applies it. Does not save the config file.
     */
    public static void setEnabled(boolean enabled) {
        RICConfig.FabulousTransparency.set(enabled);
    }

    /**
     * Draws into the selected transparency target and restores the previous framebuffer afterward.
     * Outside an active Fabulous frame, runs {@code draw} directly on the current target.
     */
    public static void renderTo(TransparencyTarget target, Runnable draw) {
        TransparencyPipeline.renderTo(target, draw);
    }
}

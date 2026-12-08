package moddedmite.rustedironcore.api.sound;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

import paulscode.sound.SoundSystem;

/**
 * A client-owned native audio source, normally obtained from {@link ResourceSoundPlayer#playInstance}.
 * Closing one animation never stops another animation's audio. Close handles the host no longer
 * needs; pause/resume/close are safe to repeat.
 */
@Environment(EnvType.CLIENT)
public final class ResourceSoundInstance implements AutoCloseable {

    private final SoundSystem system;
    private final String source;
    private final float pitch;
    private final Runnable remove;
    private final long created = System.nanoTime();
    private boolean paused, closed;

    public ResourceSoundInstance(SoundSystem system, String source, float pitch, Runnable remove) {
        this.system = system;
        this.source = source;
        this.pitch = pitch;
        this.remove = remove;
    }

    /**
     * Pauses this source while retaining it for resume; does nothing after close.
     */
    public void pause() {
        if (!closed && !paused) {
            system.pause(source);
            paused = true;
        }
    }

    /**
     * Resumes a paused source; does nothing after close.
     */
    public void resume() {
        if (!closed && paused) {
            system.play(source);
            paused = false;
        }
    }

    /**
     * Multiplies the original pitch by a rate clamped to 0.1..4, without replacing the source.
     */
    public void setPlaybackRate(double rate) {
        if (!closed) system.setPitch(source, (float) (pitch * Math.max(0.1, Math.min(4, rate))));
    }

    /**
     * Reports closure or completed playback after the native source-creation grace period.
     */
    public boolean isFinished() {
        // Native source creation is queued on Paulscode's audio thread.
        return closed
                || !paused && System.nanoTime() - created > 500_000_000L && !system.playing(source);
    }

    /**
     * Stops/removes the native source and releases its registration; repeated calls do nothing.
     */
    @Override
    public void close() {
        if (closed) return;
        system.stop(source);
        system.removeSource(source);
        remove.run();
        closed = true;
    }
}

package moddedmite.rustedironcore.api.model.blockbench;

import java.util.function.Consumer;

public interface BlockbenchEffectHandler extends Consumer<BlockbenchAnimationEvent>, AutoCloseable {

    void advance(double seconds);

    default void pause() {
    }

    default void resume() {
    }

    default void setSpeed(double speed) {
    }

    @Override
    void close();
}

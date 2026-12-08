package moddedmite.rustedironcore.api.model.blockbench;

import com.google.gson.JsonObject;

/**
 * Effects are delivered to the owning mod, with plugin-specific data intact.
 */
public record BlockbenchAnimationEvent(
        String animator, String channel, double time, JsonObject data) {

    public BlockbenchAnimationEvent {
        data = BlockbenchModelLoader.copy(data);
    }

    @Override
    public JsonObject data() {
        return BlockbenchModelLoader.copy(data);
    }
}

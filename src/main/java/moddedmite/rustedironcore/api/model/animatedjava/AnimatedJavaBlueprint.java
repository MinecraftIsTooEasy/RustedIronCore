package moddedmite.rustedironcore.api.model.animatedjava;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import moddedmite.rustedironcore.api.model.blockbench.BlockbenchAnimationEvent;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchAnimationPlayer;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchExpressionEvaluator;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchModel;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchModelLoader;

import java.io.Reader;
import java.util.function.Consumer;

/**
 * Animated Java's project adapter, independent of vanilla JSON and its datapack command runtime.
 */
public final class AnimatedJavaBlueprint {

    private final BlockbenchModel model;
    private final JsonObject data;

    private AnimatedJavaBlueprint(BlockbenchModel model, JsonObject data) {
        this.model = model;
        this.data = BlockbenchModelLoader.copy(data);
    }

    /**
     * Parses a Blueprint without closing the caller's reader or loading client textures.
     */
    public static AnimatedJavaBlueprint read(Reader reader) {
        return read(new JsonParser().parse(reader).getAsJsonObject());
    }

    /**
     * Parses a defensive copy; a missing/unsupported AJ format marker throws.
     */
    public static AnimatedJavaBlueprint read(JsonObject source) {
        JsonObject original = BlockbenchModelLoader.copy(source),
                root = BlockbenchModelLoader.copy(source);
        JsonObject meta = root.getAsJsonObject("meta");
        if (meta == null)
            throw new IllegalArgumentException("Animated Java project has no meta object");
        String format =
                meta.has("model_format")
                        ? meta.get("model_format").getAsString()
                        : meta.has("format") ? meta.get("format").getAsString() : "";
        if (!format.equals("animated-java:format/blueprint")
                && !format.equals("animated_java:format/blueprint")) {
            throw new IllegalArgumentException("Not an Animated Java Blueprint: " + format);
        }
        // The native AJ codec uses its plugin version as format_version, while
        // its groups/outliner/data_points layout follows the Blockbench 5 codec.
        if (!meta.has("model_format")) {
            meta.addProperty("format_version", "5.0");
            meta.addProperty("model_format", format);
        }
        return new AnimatedJavaBlueprint(BlockbenchModelLoader.read(root), original);
    }

    public BlockbenchModel model() {
        return model;
    }

    /**
     * Retains variants, texture slots, node configs, commands and export settings for host
     * adapters.
     */
    public JsonObject data() {
        return BlockbenchModelLoader.copy(data);
    }

    /**
     * Creates playback only, using supplied expressions/effects. Use {@link AnimatedJavaRig}
     * when variants, node entities and AJ lifecycle functions are required.
     */
    public BlockbenchAnimationPlayer createPlayer(
            BlockbenchExpressionEvaluator expressions, Consumer<BlockbenchAnimationEvent> effects) {
        return new BlockbenchAnimationPlayer(model, expressions, effects);
    }
}

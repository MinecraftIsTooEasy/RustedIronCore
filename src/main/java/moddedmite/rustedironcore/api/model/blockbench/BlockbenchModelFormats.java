package moddedmite.rustedironcore.api.model.blockbench;

import com.google.gson.JsonObject;

import java.util.HashMap;
import java.util.Map;

public final class BlockbenchModelFormats {

    private static final Map<String, BlockbenchModelFormat> FORMATS = new HashMap<>();

    static {
        register("free", new BlockbenchModelFormat(true, true, false));
        register("java_block", new BlockbenchModelFormat(false, true, true));
        register("modded_entity", new BlockbenchModelFormat(false, false, false));
        register("bedrock", new BlockbenchModelFormat(false, true, false));
        register("bedrock_old", new BlockbenchModelFormat(false, true, false));
        register("bedrock_block", new BlockbenchModelFormat(false, true, false));
        register("animated_java:format/blueprint", new BlockbenchModelFormat(false, true, true));
        register("animated-java:format/blueprint", new BlockbenchModelFormat(false, true, true));
    }

    public static void register(String id, BlockbenchModelFormat format) {
        FORMATS.put(id, format);
    }

    static BlockbenchModelFormat resolve(String id, JsonObject project) {
        BlockbenchModelFormat format =
                FORMATS.getOrDefault(id, new BlockbenchModelFormat(false, false, false));
        if (id.equals("bedrock")
                && project.has("multi_file_ruleset")
                && project.get("multi_file_ruleset").getAsBoolean())
            return new BlockbenchModelFormat(
                    true, format.animatedTextures(), format.textureMcmeta());
        return format;
    }
}

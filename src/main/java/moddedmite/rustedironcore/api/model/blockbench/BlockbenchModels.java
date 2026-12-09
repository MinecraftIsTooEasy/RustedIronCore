package moddedmite.rustedironcore.api.model.blockbench;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import huix.glacier.util.Identifier;

import moddedmite.rustedironcore.api.model.JsonBlockModelManager;
import moddedmite.rustedironcore.api.model.animatedjava.AnimatedJavaBlueprint;
import moddedmite.rustedironcore.api.model.animatedjava.DisplayBlockState;
import moddedmite.rustedironcore.internal.client.texture.BlockbenchTextureInstance;
import moddedmite.rustedironcore.internal.client.texture.BlockbenchTextureAtlas;
import moddedmite.rustedironcore.internal.client.render.BlockbenchVertexData;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.Minecraft;
import net.minecraft.ResourceLocation;
import net.minecraft.ResourceManager;
import net.minecraft.ResourceManagerReloadListener;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.DoubleSupplier;

import javax.imageio.ImageIO;

/**
 * Client resource/reload integration for the independent Blockbench model API.
 * Use on the render thread with an initialized resource manager. Returned definitions are shared
 * until release/reload; playback state belongs in a separate player or rig per host.
 */
@Environment(EnvType.CLIENT)
public final class BlockbenchModels implements ResourceManagerReloadListener {

    public static final BlockbenchModels INSTANCE = new BlockbenchModels();
    private final Map<Identifier, BlockbenchModel> models = new HashMap<>();
    private final Set<Identifier> registered = new LinkedHashSet<>();
    private final Map<Identifier, AnimatedJavaBlueprint> blueprints = new HashMap<>();
    private final Map<BlockbenchModel, Map<Integer, BlockbenchTextureInstance>> textures =
            new IdentityHashMap<>();
    private final Map<BlockbenchModel, BlockbenchTextureAtlas> atlases = new IdentityHashMap<>();
    private long textureEpoch = System.nanoTime();
    private final Map<BlockbenchTexture, BlockbenchImage> images = new HashMap<>();

    private BlockbenchModels() {
    }

    /**
     * Register during JSON model registration so block-display dependencies join texture stitching.
     */
    public void register(Identifier resource) {
        registered.add(resource);
    }

    /**
     * Resource-stitch hook used by RIC; addons register dependencies through {@link #register}.
     */
    public void prepareTextureAtlas() {
        onResourceManagerReload(Minecraft.getMinecraft().getResourceManager());
        Set<Identifier> states = new LinkedHashSet<>();
        for (Identifier resource : registered) {
            try {
                BlockbenchModel model = load(resource);
                for (BlockbenchNode node : model.nodes().values()) {
                    if (!node.type().endsWith(":vanilla_block_display")) continue;
                    String state =
                            node.data().has("block")
                                    ? node.data().get("block").getAsString()
                                    : "minecraft:stone";
                    states.add(DisplayBlockState.parse(state).block());
                }
            } catch (IOException exception) {
                throw new IllegalStateException(
                        "Cannot register model resource " + resource, exception);
            }
        }
        JsonBlockModelManager.INSTANCE.registerDisplayBlockStates(
                "rusted_iron_core:blockbench", states);
    }

    /**
     * Loads/caches a resource-pack project, including supported AJ blueprints.
     *
     * @param resource complete path, for example {@code example:models/entity/mob.bbmodel}
     * @return shared model definition, not a playback instance
     * @throws IOException              if the resource cannot be opened or read
     * @throws IllegalArgumentException if the project format or contents are unsupported
     */
    public BlockbenchModel load(Identifier resource) throws IOException {
        BlockbenchModel existing = models.get(resource);
        if (existing != null) return existing;
        if (resource.getPath().endsWith(".ajblueprint")) return loadBlueprint(resource).model();
        ResourceLocation location =
                new ResourceLocation(resource.getNamespace(), resource.getPath());
        try (var stream =
                     Minecraft.getMinecraft()
                             .getResourceManager()
                             .getResource(location)
                             .getInputStream();
             var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            var data = new JsonParser().parse(reader).getAsJsonObject();
            var meta = data.getAsJsonObject("meta");
            String format =
                    BlockbenchModelLoader.string(
                            meta, "model_format", BlockbenchModelLoader.string(meta, "format", ""));
            BlockbenchModel model;
            if (format.equals("animated_java:format/blueprint")
                    || format.equals("animated-java:format/blueprint")) {
                AnimatedJavaBlueprint blueprint = AnimatedJavaBlueprint.read(data);
                blueprints.put(resource, blueprint);
                model = blueprint.model();
            } else model = BlockbenchModelLoader.read(data);
            models.put(resource, model);
            return model;
        }
    }

    /**
     * Loads/caches an AJ blueprint using a complete resource path with extension.
     *
     * @throws IOException if the resource cannot be opened or read
     */
    public AnimatedJavaBlueprint loadBlueprint(Identifier resource) throws IOException {
        AnimatedJavaBlueprint existing = blueprints.get(resource);
        if (existing != null) return existing;
        ResourceLocation location =
                new ResourceLocation(resource.getNamespace(), resource.getPath());
        try (var stream =
                     Minecraft.getMinecraft()
                             .getResourceManager()
                             .getResource(location)
                             .getInputStream();
             var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            AnimatedJavaBlueprint blueprint = AnimatedJavaBlueprint.read(reader);
            blueprints.put(resource, blueprint);
            models.put(resource, blueprint.model());
            return blueprint;
        }
    }

    /**
     * Resolves textures against elapsed real time since resource reload; uploads lazily on bind.
     */
    public BlockbenchTextureResolver textures(BlockbenchModel model) {
        return resolver(model, () -> (System.nanoTime() - textureEpoch) / 1E9);
    }

    /**
     * Resolves texture animation at a fixed time in seconds; obtain a new resolver when it changes.
     */
    public BlockbenchTextureResolver textures(BlockbenchModel model, double elapsedSeconds) {
        return resolver(model, () -> elapsedSeconds);
    }

    /**
     * Packs a cube/mesh model's static embedded images into one shared texture atlas. Reuse the
     * returned resolver to batch different texture slots/appearance variants without reordering.
     * Original sprite mips are generated independently and receive repeat borders at every level.
     * Model UVs must lie in [0,1]; texture animation and non-embedded resources use {@link #textures}.
     * Model pose animation remains supported and independent of texture pixels.
     *
     * <p>Client render thread with a current GL context only, after resource initialization.
     * GPU upload is lazy on the first bind. The result is shared until {@link #release} or resource
     * reload; obtain it again after reload. Do not retain/reuse a released resolver.
     *
     * @param model shared model definition with one or more static embedded textures; non-null
     * @return shared atlas resolver; never null
     * @throws IllegalArgumentException if textures animate, are external, or geometry uses UV tiling
     * @throws IllegalStateException if an embedded image cannot be read
     * @throws net.minecraft.StitcherException if the images do not fit the GPU texture size limit
     */
    public BlockbenchTextureResolver staticAtlasTextures(BlockbenchModel model) {
        return this.atlases.computeIfAbsent(model, this::createStaticAtlas);
    }

    private BlockbenchTextureAtlas createStaticAtlas(BlockbenchModel model) {
        if (model.textures().isEmpty()) throw new IllegalArgumentException("A model atlas requires textures");
        List<BlockbenchImage> images = new ArrayList<>();
        for (BlockbenchTexture texture : model.textures()) {
            if (!texture.source().startsWith("data:image/"))
                throw new IllegalArgumentException("A static model atlas requires embedded textures");
            BlockbenchImage image = image(texture);
            if (new BlockbenchTextureAnimation(
                    model, texture, image.width(), image.height(), image.pixels()).frameCount() != 1)
                throw new IllegalArgumentException("Animated images require a time-aware texture resolver");
            images.add(image);
        }
        for (BlockbenchNode node : model.nodes().values()) {
            if (!node.type().equals("cube") && !node.type().equals("mesh")) {
                if (Set.of("group", "armature", "armature_bone", "locator", "null_object", "bounding_box")
                        .contains(node.type()) || node.isInteraction()) continue;
                throw new IllegalArgumentException("A static model atlas supports cube/mesh geometry only");
            }
            for (BlockbenchPrimitive primitive : BlockbenchGeometry.bakeNode(
                    model, model.bindPose(), node, BlockbenchGeometryContext.DEFAULT))
                for (BlockbenchVector uv : primitive.uv())
                    if (uv.x() < 0 || uv.x() > 1 || uv.y() < 0 || uv.y() > 1)
                        throw new IllegalArgumentException("Tiled UVs require separate model textures");
        }
        return new BlockbenchTextureAtlas(images);
    }

    private BlockbenchTextureResolver resolver(BlockbenchModel model, DoubleSupplier seconds) {
        return new BlockbenchTextureResolver() {
            private double time;
            private BlockbenchTexture boundTexture;
            private BlockbenchTextureInstance bound;

            @Override
            public void bind(BlockbenchTexture texture) {
                time = seconds.getAsDouble();
                bound = BlockbenchModels.this.bind(model, texture, time);
                boundTexture = texture;
            }

            @Override
            public BlockbenchVector mapUv(BlockbenchTexture texture, BlockbenchVector uv) {
                return (texture == boundTexture ? bound : textures.get(model).get(texture.index())).mapUv(uv, time);
            }

            @Override
            public BlockbenchUvTransform uvTransform(BlockbenchTexture texture) {
                return bound.uvTransform(time);
            }
        };
    }

    private BlockbenchTextureInstance bind(BlockbenchModel model, BlockbenchTexture texture, double seconds) {
        try {
            return bindTexture(model, texture, seconds);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load Blockbench texture " + texture.name(), e);
        }
    }

    /**
     * Original resource-pack or embedded image used by texture-derived geometry.
     */
    public BlockbenchImage image(BlockbenchTexture texture) {
        return images.computeIfAbsent(texture, this::loadImage);
    }

    private BlockbenchImage loadImage(BlockbenchTexture texture) {
        if (texture.source().startsWith("data:image/"))
            return BlockbenchImageProvider.EMBEDDED.load(texture);
        String file = texture.name().endsWith(".png") ? texture.name() : texture.name() + ".png";
        String path =
                "textures/" + (texture.folder().isEmpty() ? "" : texture.folder() + "/") + file;
        try (var stream =
                     Minecraft.getMinecraft()
                             .getResourceManager()
                             .getResource(new ResourceLocation(texture.namespace(), path))
                             .getInputStream()) {
            BufferedImage image = ImageIO.read(stream);
            if (image == null) throw new IOException("Invalid image");
            return new BlockbenchImage(
                    image.getWidth(),
                    image.getHeight(),
                    image.getRGB(
                            0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth()));
        } catch (IOException failure) {
            throw new IllegalStateException(
                    "Cannot read texture geometry resource " + path, failure);
        }
    }

    private BlockbenchTextureInstance bindTexture(BlockbenchModel model, BlockbenchTexture texture, double seconds)
            throws IOException {
        Map<Integer, BlockbenchTextureInstance> loaded =
                textures.computeIfAbsent(model, ignored -> new HashMap<>());
        BlockbenchTextureInstance dynamic = loaded.get(texture.index());
        if (dynamic == null) {
            BufferedImage image;
            JsonObject metadata = null;
            if (texture.source().startsWith("data:image/")) {
                int comma = texture.source().indexOf(',');
                if (comma < 0 || !texture.source().substring(0, comma).endsWith(";base64"))
                    throw new IOException("Unsupported embedded image encoding");
                try (var bytes =
                             new ByteArrayInputStream(
                                     Base64.getDecoder()
                                             .decode(texture.source().substring(comma + 1)))) {
                    image = ImageIO.read(bytes);
                }
            } else {
                String file =
                        texture.name().endsWith(".png") ? texture.name() : texture.name() + ".png";
                String path =
                        "textures/"
                                + (texture.folder().isEmpty() ? "" : texture.folder() + "/")
                                + file;
                ResourceLocation location = new ResourceLocation(texture.namespace(), path);
                try (var stream =
                             Minecraft.getMinecraft()
                                     .getResourceManager()
                                     .getResource(location)
                                     .getInputStream()) {
                    image = ImageIO.read(stream);
                }
                if (BlockbenchModelFormats.resolve(model.modelFormat(), model.data())
                        .animatedTextures())
                    try (var reader =
                                 new InputStreamReader(
                                         Minecraft.getMinecraft()
                                                 .getResourceManager()
                                                 .getResource(
                                                         new ResourceLocation(
                                                                 texture.namespace(), path + ".mcmeta"))
                                                 .getInputStream(),
                                         StandardCharsets.UTF_8)) {
                        metadata =
                                new JsonParser()
                                        .parse(reader)
                                        .getAsJsonObject()
                                        .getAsJsonObject("animation");
                    } catch (IOException absentMetadata) {
                        // External animation metadata is optional, as in the native texture loader.
                    }
            }
            if (image == null)
                throw new IOException("Invalid model texture image: " + texture.name());
            dynamic =
                    new BlockbenchTextureInstance(
                            new BlockbenchTextureAnimation(
                                    model,
                                    texture,
                                    image.getWidth(),
                                    image.getHeight(),
                                    image.getRGB(
                                            0,
                                            0,
                                            image.getWidth(),
                                            image.getHeight(),
                                            null,
                                            0,
                                            image.getWidth()),
                                    metadata));
            loaded.put(texture.index(), dynamic);
        }
        dynamic.bind(seconds);
        return dynamic;
    }

    /**
     * Evicts the shared definition and deletes its uploaded textures on the render thread.
     * Coordinate release with every host sharing this model; closing one player does not require
     * releasing a shared definition. Resource reload releases all cached models automatically.
     */
    public void release(BlockbenchModel model) {
        BlockbenchTextureAtlas atlas = this.atlases.remove(model);
        if (atlas != null) atlas.close();
        for (BlockbenchTexture texture : model.textures()) images.remove(texture);
        Map<Integer, BlockbenchTextureInstance> loaded = textures.remove(model);
        if (loaded != null)
            for (BlockbenchTextureInstance texture : loaded.values()) texture.close();
        models.values().removeIf(value -> value == model);
        blueprints.values().removeIf(value -> value.model() == model);
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        BlockbenchVertexData.clear();
        images.clear();
        Set<BlockbenchModel> loaded = new LinkedHashSet<>(textures.keySet());
        loaded.addAll(this.atlases.keySet());
        for (BlockbenchModel model : loaded) release(model);
        models.clear();
        blueprints.clear();
        textureEpoch = System.nanoTime();
    }
}

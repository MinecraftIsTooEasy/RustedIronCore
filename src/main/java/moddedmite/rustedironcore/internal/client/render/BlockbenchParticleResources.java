package moddedmite.rustedironcore.internal.client.render;

import huix.glacier.util.Identifier;

import moddedmite.rustedironcore.api.model.blockbench.BlockbenchEffects;
import moddedmite.rustedironcore.api.model.blockbench.ParticleResources;

import net.minecraft.DynamicTexture;
import net.minecraft.Minecraft;
import net.minecraft.ResourceLocation;

import org.lwjgl.opengl.GL11;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

import javax.imageio.ImageIO;

/**
 * Actual resource/image loading for Wintersky, without browser Image or filesystem dependencies.
 */
public final class BlockbenchParticleResources implements ParticleResources, AutoCloseable {

    public static final BlockbenchParticleResources INSTANCE = new BlockbenchParticleResources();
    private final Map<String, BufferedImage> images = new HashMap<>();
    private final Map<String, DynamicTexture> textures = new HashMap<>();

    private BlockbenchParticleResources() {
    }

    @Override
    public String effect(String reference) {
        Identifier id = BlockbenchEffects.particle(reference);
        try (var stream =
                     Minecraft.getMinecraft()
                             .getResourceManager()
                             .getResource(new ResourceLocation(id.getNamespace(), id.getPath()))
                             .getInputStream()) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot load particle effect " + id, exception);
        }
    }

    private BufferedImage image(String source) {
        return images.computeIfAbsent(
                source,
                key -> {
                    try {
                        BufferedImage image;
                        if (key.startsWith("data:image/")) {
                            try (var bytes =
                                         new ByteArrayInputStream(
                                                 Base64.getDecoder()
                                                         .decode(key.substring(key.indexOf(',') + 1)))) {
                                image = ImageIO.read(bytes);
                            }
                        } else {
                            Identifier id =
                                    new Identifier(key.endsWith(".png") ? key : key + ".png");
                            try (var stream =
                                         Minecraft.getMinecraft()
                                                 .getResourceManager()
                                                 .getResource(
                                                         new ResourceLocation(
                                                                 id.getNamespace(), id.getPath()))
                                                 .getInputStream()) {
                                image = ImageIO.read(stream);
                            }
                        }
                        if (image == null) throw new IOException("Invalid particle image");
                        return image;
                    } catch (IOException exception) {
                        throw new IllegalStateException(
                                "Cannot load particle image " + key, exception);
                    }
                });
    }

    @Override
    public int[] imageSize(String source) {
        BufferedImage image = image(source);
        return new int[]{image.getWidth(), image.getHeight()};
    }

    public void bind(String source) {
        DynamicTexture texture =
                textures.computeIfAbsent(
                        source,
                        key -> {
                            BufferedImage image = image(key);
                            DynamicTexture loaded =
                                    new DynamicTexture(image.getWidth(), image.getHeight());
                            image.getRGB(
                                    0,
                                    0,
                                    image.getWidth(),
                                    image.getHeight(),
                                    loaded.getTextureData(),
                                    0,
                                    image.getWidth());
                            loaded.updateDynamicTexture();
                            return loaded;
                        });
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture.getGlTextureId());
    }

    @Override
    public void close() {
        for (DynamicTexture texture : textures.values())
            GL11.glDeleteTextures(texture.getGlTextureId());
        textures.clear();
        images.clear();
    }
}

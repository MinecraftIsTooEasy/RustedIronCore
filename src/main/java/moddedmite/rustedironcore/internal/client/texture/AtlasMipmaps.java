package moddedmite.rustedironcore.internal.client.texture;

import moddedmite.rustedironcore.internal.client.render.RenderUploadBuffer;

import net.minecraft.Minecraft;
import net.minecraft.TextureAtlasSprite;
import net.minecraft.TextureUtil;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.nio.IntBuffer;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

public final class AtlasMipmaps {

    private static final Map<Integer, Integer> LEVELS = new HashMap<>();
    private static boolean uploadingInterpolation;

    public static int getBoundLevels() {
        return LEVELS.getOrDefault(GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D), 0);
    }

    /**
     * Upload a cached SpriteContents mip chain without invoking the generic generator again.
     */
    public static void uploadSpriteFrame(
            int[][] images, int width, int height, int x, int y, boolean blur, boolean clamp) {
        uploadingInterpolation = true;
        try {
            TextureUtil.uploadTextureSub(images[0], width, height, x, y, blur, clamp);
        } finally {
            uploadingInterpolation = false;
        }
        // MITE's anaglyph mode historically generates mips after transforming the base image.
        // Preserve that order for ordinary frames; interpolation transforms each mixed level.
        int[][] mipmaps = images;
        if (Minecraft.getMinecraft().gameSettings.anaglyph)
            mipmaps =
                    MipmapGenerator.generateMipLevels(
                            TextureUtil.updateAnaglyph(images[0]),
                            width,
                            height,
                            images.length - 1);
        uploadLevels(mipmaps, width, height, x, y, false);
    }

    public static void uploadInterpolatedFrame(
            int[][] images, int width, int height, int x, int y) {
        uploadingInterpolation = true;
        try {
            TextureUtil.uploadTextureSub(images[0], width, height, x, y, false, false);
        } finally {
            uploadingInterpolation = false;
        }
        uploadLevels(images, width, height, x, y, Minecraft.getMinecraft().gameSettings.anaglyph);
    }

    public static void allocate(
            int texture, int width, int height, Collection<TextureAtlasSprite> sprites) {
        int levels = Math.min(4, Integer.numberOfTrailingZeros(width | height));
        for (TextureAtlasSprite sprite : sprites) {
            int dimensions = sprite.getIconWidth() | sprite.getIconHeight();
            if (dimensions != 0)
                levels = Math.min(levels, Integer.numberOfTrailingZeros(dimensions));
        }
        TextureUtil.allocateTexture(texture, width, height);
        LEVELS.put(texture, levels);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, levels);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, 0);
        for (int level = 1; level <= levels; level++) {
            GL11.glTexImage2D(
                    GL11.GL_TEXTURE_2D,
                    level,
                    GL11.GL_RGBA,
                    width >> level,
                    height >> level,
                    0,
                    GL12.GL_BGRA,
                    GL12.GL_UNSIGNED_INT_8_8_8_8_REV,
                    (IntBuffer) null);
        }
    }

    public static void uploadFrame(int[] pixels, int width, int height, int x, int y) {
        if (uploadingInterpolation) return;
        int texture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int levels = LEVELS.getOrDefault(texture, 0);
        if (levels == 0) return;
        // MITE's stitcher packs power-of-two sprite rectangles. Reject a broken
        // alignment rather than silently generating an atlas with bleeding mips.
        int alignment = (1 << levels) - 1;
        if (((width | height | x | y) & alignment) != 0) {
            throw new IllegalStateException(
                    "Unaligned mipmapped atlas sprite: "
                            + x
                            + ","
                            + y
                            + " "
                            + width
                            + "x"
                            + height);
        }
        int[] base =
                Minecraft.getMinecraft().gameSettings.anaglyph
                        ? TextureUtil.updateAnaglyph(pixels)
                        : pixels;
        int[][] images = MipmapGenerator.generateMipLevels(base, width, height, levels);
        uploadLevels(images, width, height, x, y, false);
    }

    private static void uploadLevels(
            int[][] images, int width, int height, int x, int y, boolean anaglyph) {
        for (int level = 1; level < images.length; level++) {
            IntBuffer data = RenderUploadBuffer.reserve(images[level].length);
            if (anaglyph) {
                for (int pixel : images[level]) {
                    int red = pixel >> 16 & 255, green = pixel >> 8 & 255, blue = pixel & 255;
                    data.put(
                            pixel & 0xFF000000
                                    | (red * 30 + green * 59 + blue * 11) / 100 << 16
                                    | (red * 30 + green * 70) / 100 << 8
                                    | (red * 30 + blue * 70) / 100);
                }
            } else data.put(images[level]);
            data.flip();
            GL11.glTexSubImage2D(
                    GL11.GL_TEXTURE_2D,
                    level,
                    x >> level,
                    y >> level,
                    width >> level,
                    height >> level,
                    GL12.GL_BGRA,
                    GL12.GL_UNSIGNED_INT_8_8_8_8_REV,
                    data);
        }
    }

    public static void setFilter(boolean mipmapped) {
        int texture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        boolean useMipmaps = mipmapped && LEVELS.getOrDefault(texture, 0) > 0;
        GL11.glTexParameteri(
                GL11.GL_TEXTURE_2D,
                GL11.GL_TEXTURE_MIN_FILTER,
                useMipmaps ? GL11.GL_NEAREST_MIPMAP_LINEAR : GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
    }

    public static void remove(int texture) {
        LEVELS.remove(texture);
    }
}

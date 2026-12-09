package moddedmite.rustedironcore.internal.client.texture;

import moddedmite.rustedironcore.api.model.blockbench.BlockbenchImage;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchTexture;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchTextureResolver;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchUvTransform;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchVector;

import net.minecraft.Stitcher;
import net.minecraft.TextureAtlasSprite;

import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/** Native stitching and per-sprite mip generation, with repeat borders at every mip level. */
public final class BlockbenchTextureAtlas implements BlockbenchTextureResolver, AutoCloseable {

    private List<BlockbenchImage> images;
    private final List<BlockbenchAtlasSprite> reservations = new ArrayList<>();
    private final List<TextureAtlasSprite> dimensions = new ArrayList<>();
    private final BlockbenchUvTransform[] transforms;
    private final int width, height, border;
    private int texture;
    private boolean closed;

    public BlockbenchTextureAtlas(List<BlockbenchImage> images) {
        this.images = List.copyOf(images);
        int levels = 4;
        for (BlockbenchImage image : images)
            levels = Math.min(levels, Integer.numberOfTrailingZeros(image.width() | image.height()));
        this.border = 1 << levels;
        int maximum = GL11.glGetInteger(GL11.GL_MAX_TEXTURE_SIZE);
        Stitcher stitcher = new Stitcher(maximum, maximum, true);
        for (int i = 0; i < images.size(); i++) {
            BlockbenchImage image = images.get(i);
            int size = ((Math.max(image.width(), image.height()) + this.border * 2
                    + this.border - 1) / this.border) * this.border;
            BlockbenchAtlasSprite slot = new BlockbenchAtlasSprite(i, size, size);
            this.reservations.add(slot);
            this.dimensions.add(new BlockbenchAtlasSprite(i, image.width(), image.height()));
            stitcher.addSprite(slot);
        }
        stitcher.doStitch();
        stitcher.getStichSlots(); // Publishes each reservation's origin.
        this.width = stitcher.getCurrentWidth();
        this.height = stitcher.getCurrentHeight();
        this.transforms = new BlockbenchUvTransform[images.size()];
        for (int i = 0; i < images.size(); i++) {
            BlockbenchImage image = images.get(i);
            BlockbenchAtlasSprite slot = this.reservations.get(i);
            this.transforms[i] = new BlockbenchUvTransform(
                    (double) image.width() / this.width, (double) image.height() / this.height,
                    (double) (slot.getOriginX() + this.border) / this.width,
                    (double) (slot.getOriginY() + this.border) / this.height);
        }
    }

    @Override
    public void bind(BlockbenchTexture texture) {
        if (this.closed) throw new IllegalStateException("Blockbench texture atlas has been released");
        if (this.texture == 0) {
            this.texture = GL11.glGenTextures();
            AtlasMipmaps.allocate(this.texture, this.width, this.height, this.dimensions);
            int levels = AtlasMipmaps.getBoundLevels();
            for (int i = 0; i < this.images.size(); i++) {
                BlockbenchImage image = this.images.get(i);
                int[][] mips = MipmapGenerator.generateMipLevels(
                        image.pixels(), image.width(), image.height(), levels);
                BlockbenchAtlasSprite slot = this.reservations.get(i);
                int tile = slot.getIconWidth();
                int[][] padded = new int[levels + 1][];
                for (int level = 0; level <= levels; level++) {
                    int size = tile >> level;
                    int sourceWidth = image.width() >> level, sourceHeight = image.height() >> level;
                    padded[level] = new int[size * size];
                    for (int y = 0; y < size; y++)
                        for (int x = 0; x < size; x++)
                            padded[level][y * size + x] = mips[level][
                                    Math.floorMod(y - (this.border >> level), sourceHeight) * sourceWidth
                                            + Math.floorMod(x - (this.border >> level), sourceWidth)];
                }
                AtlasMipmaps.uploadSpriteFrame(
                        padded, tile, tile, slot.getOriginX(), slot.getOriginY(), false, false);
            }
            this.images = null;
        } else GL11.glBindTexture(GL11.GL_TEXTURE_2D, this.texture);
    }

    @Override
    public Object textureKey(BlockbenchTexture texture) {
        return this;
    }

    @Override
    public BlockbenchVector mapUv(BlockbenchTexture texture, BlockbenchVector uv) {
        BlockbenchUvTransform transform = uvTransform(texture);
        return new BlockbenchVector(transform.u(uv.x()), transform.v(uv.y()), uv.z());
    }

    @Override
    public BlockbenchUvTransform uvTransform(BlockbenchTexture texture) {
        return this.transforms[texture.index()];
    }

    @Override
    public void close() {
        if (this.texture != 0) {
            AtlasMipmaps.remove(this.texture);
            GL11.glDeleteTextures(this.texture);
            this.texture = 0;
        }
        this.images = null;
        this.closed = true;
    }
}

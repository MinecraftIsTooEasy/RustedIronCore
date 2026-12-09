package moddedmite.rustedironcore.internal.client.texture;

import net.minecraft.TextureAtlasSprite;

/** Square reservations let MITE's native stitcher pack without rotating the source image. */
final class BlockbenchAtlasSprite extends TextureAtlasSprite {

    BlockbenchAtlasSprite(int index, int width, int height) {
        super("blockbench/" + index);
        setIconWidth(width);
        setIconHeight(height);
    }
}

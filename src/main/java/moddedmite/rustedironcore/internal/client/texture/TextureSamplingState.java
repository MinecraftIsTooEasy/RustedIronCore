package moddedmite.rustedironcore.internal.client.texture;

import org.lwjgl.opengl.GL11;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/**
 * Texture object parameters are restored even when a model switches between the two legacy atlases.
 */
public final class TextureSamplingState {

    private static final Deque<TextureSamplingState> STACK = new ArrayDeque<>();
    private final boolean mipmapped;
    private final Map<Integer, int[]> previous = new HashMap<>();

    private TextureSamplingState(boolean mipmapped) {
        this.mipmapped = mipmapped;
    }

    public static void push(boolean mipmapped) {
        STACK.push(new TextureSamplingState(mipmapped));
        apply();
    }

    public static void apply() {
        if (STACK.isEmpty()) return;
        TextureSamplingState state = STACK.peek();
        int texture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        state.previous.computeIfAbsent(
                texture,
                ignored ->
                        new int[]{
                                GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER),
                                GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER)
                        });
        AtlasMipmaps.setFilter(state.mipmapped);
    }

    public static void pop() {
        TextureSamplingState state = STACK.pop();
        int bound = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        state.previous.forEach(
                (texture, filters) -> {
                    GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
                    GL11.glTexParameteri(
                            GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filters[0]);
                    GL11.glTexParameteri(
                            GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filters[1]);
                });
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, bound);
    }
}

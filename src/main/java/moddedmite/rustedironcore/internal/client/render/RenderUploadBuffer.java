package moddedmite.rustedironcore.internal.client.render;

import org.lwjgl.BufferUtils;

import java.nio.IntBuffer;

/**
 * Render-thread staging storage, reused after synchronous GL uploads (ByteBufferBuilder).
 */
public final class RenderUploadBuffer {

    private static IntBuffer data;

    public static void clear() {
        data = null;
    }

    public static IntBuffer reserve(int size) {
        if (data == null || data.capacity() < size) {
            int capacity = data == null ? 1024 : data.capacity();
            data =
                    BufferUtils.createIntBuffer(
                            Math.max(size, capacity + Math.min(capacity, 524288)));
        }
        data.clear();
        data.limit(size);
        return data;
    }
}

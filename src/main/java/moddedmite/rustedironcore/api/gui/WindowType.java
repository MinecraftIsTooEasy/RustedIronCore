package moddedmite.rustedironcore.api.gui;

import net.minecraft.ResourceLocation;

/**
 * A fixed Packet100OpenWindow type, registered through {@link WindowTypes} on both sides.
 * Its network number identifies a screen kind, not an individual container session.
 */
public final class WindowType {

    private final ResourceLocation id;
    private final int networkId;
    private final boolean hasCoordinates;

    WindowType(ResourceLocation id, int networkId, boolean hasCoordinates) {
        this.id = id;
        this.networkId = networkId;
        this.hasCoordinates = hasCoordinates;
    }

    /** Returns this type's namespace-qualified registration name. */
    public ResourceLocation id() {
        return this.id;
    }

    /** Returns the fixed unsigned-byte inventory type, in the custom range 14-255. */
    public int networkId() {
        return this.networkId;
    }

    /** Whether opening packets for this type append the native x/y/z coordinate payload. */
    public boolean hasCoordinates() {
        return this.hasCoordinates;
    }
}

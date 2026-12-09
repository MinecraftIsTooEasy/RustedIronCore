package moddedmite.rustedironcore.api.gui;

import net.minecraft.ResourceLocation;

/**
 * A named screen type registered through {@link WindowTypes} on both sides.
 * New registrations use names on the wire; explicit numeric IDs support legacy native packets.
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

    /** Whether this registration explicitly claims a legacy Packet100OpenWindow type number. */
    public boolean hasFixedNetworkId() {
        return this.networkId >= 0;
    }

    /**
     * Returns the legacy unsigned-byte inventory type, in the custom range 14-255.
     *
     * @throws IllegalStateException if this type uses name-based opening without a numeric type ID
     */
    public int networkId() {
        if (!hasFixedNetworkId())
            throw new IllegalStateException("Named window type has no numeric network ID: " + this.id);
        return this.networkId;
    }

    /** Whether opening data for this type includes x/y/z block coordinates. */
    public boolean hasCoordinates() {
        return this.hasCoordinates;
    }
}

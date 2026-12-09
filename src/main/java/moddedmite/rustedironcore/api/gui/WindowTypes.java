package moddedmite.rustedironcore.api.gui;

import moddedmite.rustedironcore.internal.network.packets.S2COpenWindow;
import moddedmite.rustedironcore.network.Network;

import net.minecraft.Container;
import net.minecraft.Packet100OpenWindow;
import net.minecraft.ResourceLocation;
import net.minecraft.ServerPlayer;

import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Named window types. Register during common mod initialization, before packets are exchanged.
 * Name-based opening does not consume native type numbers or depend on registration order.
 * Open containers on the logical server thread after checking the player's permission to use them.
 */
public final class WindowTypes {

    private static final Map<ResourceLocation, WindowType> BY_NAME = new HashMap<>();
    private static final Map<Integer, WindowType> BY_NUMBER = new HashMap<>();

    /**
     * Registers a named window without coordinates. No numeric type ID is allocated or transmitted.
     *
     * @param id namespace-qualified registration name, identical on both sides
     * @return the registration used for server opening and client screen registration
     * @throws IllegalArgumentException if this name is already registered
     */
    public static WindowType register(ResourceLocation id) {
        return register(id, false);
    }

    /**
     * Registers a window opened through RIC's own packet channel by its full name.
     * Native and legacy mods' hardcoded Packet100OpenWindow numbers do not affect this path.
     *
     * @param id namespace-qualified registration name, identical on both sides
     * @param hasCoordinates whether opening data includes block coordinates; must match on both sides
     * @return the registration; register its screen separately on the client
     * @throws IllegalArgumentException if this name is already registered
     */
    public static synchronized WindowType register(ResourceLocation id, boolean hasCoordinates) {
        Objects.requireNonNull(id, "Window type name");
        if (BY_NAME.containsKey(id))
            throw new IllegalArgumentException("Window type already registered: " + id);
        WindowType type = new WindowType(id, -1, hasCoordinates);
        BY_NAME.put(id, type);
        return type;
    }

    /**
     * Registers a legacy fixed numeric window without coordinates. Prefer {@link #register(ResourceLocation)}.
     *
     * @return the shared registration used for opening and client screen registration
     * @throws IllegalArgumentException if the name/number is occupied or the number is outside 14-255
     */
    public static WindowType register(ResourceLocation id, int networkId) {
        return register(id, networkId, false);
    }

    /**
     * Claims a legacy byte-sized type. Prefer {@link #register(ResourceLocation, boolean)} for new windows.
     * Vanilla owns 0-13; legacy mods may also reserve fixed numbers.
     * Coordinate-bearing types append x/y/z using the native packet layout.
     * Duplicate claims fail instead of opening another mod's screen.
     *
     * @param id namespace-qualified registration name
     * @param networkId the fixed number written to Packet100OpenWindow.inventoryType
     * @param hasCoordinates whether packets append the native coordinate payload
     * @return the shared registration; register its screen separately on the client
     * @throws IllegalArgumentException if the name/number is occupied or the number is outside 14-255
     */
    public static synchronized WindowType register(
            ResourceLocation id, int networkId, boolean hasCoordinates) {
        Objects.requireNonNull(id, "Window type name");
        if (networkId <= Packet100OpenWindow.TYPE_HOPPER_MINECART || networkId > 255)
            throw new IllegalArgumentException("Custom window type must be in 14-255: " + networkId);
        if (BY_NAME.containsKey(id))
            throw new IllegalArgumentException("Window type already registered: " + id);
        WindowType owner = BY_NUMBER.get(networkId);
        if (owner != null)
            throw new IllegalArgumentException(
                    "Window type " + networkId + " is already owned by " + owner.id());
        WindowType type = new WindowType(id, networkId, hasCoordinates);
        BY_NAME.put(id, type);
        BY_NUMBER.put(networkId, type);
        return type;
    }

    /** Returns a custom registration by name, or null when absent. */
    @Nullable
    public static WindowType get(ResourceLocation id) {
        return BY_NAME.get(id);
    }

    /** Returns an explicitly numeric registration, or null for named-only/unregistered/vanilla types. */
    @Nullable
    public static WindowType get(int networkId) {
        return BY_NUMBER.get(networkId);
    }

    /**
     * Opens a new container without coordinates and attaches the native synchronization listener.
     * Closes the previously open container and advances the player's session number exactly once.
     *
     * @param useProvidedTitle true for a literal title, false for a translation key interpreted by the screen
     * @throws IllegalArgumentException if the type requires coordinates, the container is already open,
     *         the title exceeds 32 UTF-16 characters or the total slot count exceeds 255
     */
    public static void open(
            ServerPlayer player, WindowType type, Container container,
            String title, boolean useProvidedTitle) {
        requireRegistered(type);
        if (type.hasCoordinates())
            throw new IllegalArgumentException("Window type requires coordinates: " + type.id());
        open(player, type, container, packet(type, container, title, useProvidedTitle));
    }

    /**
     * Opens a coordinate-bearing container with the same lifecycle as the non-coordinate overload.
     *
     * @param x block x coordinate sent to the client screen factory
     * @param y block y coordinate sent to the client screen factory
     * @param z block z coordinate sent to the client screen factory
     * @throws IllegalArgumentException if the type has no coordinate payload or packet limits are exceeded
     */
    public static void open(
            ServerPlayer player, WindowType type, Container container,
            String title, boolean useProvidedTitle, int x, int y, int z) {
        requireRegistered(type);
        if (!type.hasCoordinates())
            throw new IllegalArgumentException("Window type has no coordinate payload: " + type.id());
        open(player, type, container, packet(type, container, title, useProvidedTitle).setCoords(x, y, z));
    }

    /** Also used by client registration to reject foreign/unregistered type instances. */
    @ApiStatus.Internal
    public static void requireRegistered(WindowType type) {
        Objects.requireNonNull(type, "Window type");
        if (BY_NAME.get(type.id()) != type)
            throw new IllegalArgumentException("Unregistered window type: " + type.id());
    }

    private static Packet100OpenWindow packet(
            WindowType type, Container container, String title, boolean useProvidedTitle) {
        Objects.requireNonNull(title, "Window title");
        if (title.length() > 32)
            throw new IllegalArgumentException("Window title exceeds the native 32-character limit");
        if (container.inventorySlots.size() > 255)
            throw new IllegalArgumentException("Window slot count exceeds the native byte limit");
        return new Packet100OpenWindow(
                0, type.hasFixedNetworkId() ? type.networkId() : -1,
                title, container.inventorySlots.size(), useProvidedTitle);
    }

    private static void open(
            ServerPlayer player, WindowType type, Container container, Packet100OpenWindow packet) {
        if (container == player.inventoryContainer || container == player.openContainer)
            throw new IllegalArgumentException("Opening a window requires a new container");
        if (player.openContainer != player.inventoryContainer) player.closeScreen();
        int windowId = Network.nextWindowId(player);
        packet.windowId = windowId;
        if (type.hasFixedNetworkId()) {
            player.playerNetServerHandler.sendPacketToPlayer(packet);
        } else {
            Network.sendToClient(player, new S2COpenWindow(type.id(), type.hasCoordinates(), packet));
        }
        player.openContainer = container;
        container.windowId = windowId;
        container.addCraftingToCrafters(player);
    }
}

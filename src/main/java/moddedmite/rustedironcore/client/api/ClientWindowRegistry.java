package moddedmite.rustedironcore.client.api;

import moddedmite.rustedironcore.api.gui.WindowType;
import moddedmite.rustedironcore.api.gui.WindowTypes;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.EntityClientPlayerMP;
import net.minecraft.GuiContainer;
import net.minecraft.Minecraft;
import net.minecraft.Packet100OpenWindow;
import net.minecraft.ResourceLocation;

import org.jetbrains.annotations.ApiStatus;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiFunction;

/**
 * Client factories for named and legacy fixed window types. Register once during client initialization.
 * Factories run on the client game thread and create a screen with the server's slot layout.
 */
@Environment(EnvType.CLIENT)
public final class ClientWindowRegistry {

    private static final Map<
            WindowType,
            BiFunction<EntityClientPlayerMP, Packet100OpenWindow, ? extends GuiContainer>>
            FACTORIES = new HashMap<>();

    /**
     * Registers a screen factory; the returned screen must own a newly constructed container.
     * RIC sets its windowId and the player's openContainer before showing it.
     *
     * @param type a type registered on both logical sides through WindowTypes
     * @param factory receives the client player and opening data, including optional coordinates;
     *                named windows use inventoryType -1 and identify the screen through type.id()
     * @throws IllegalArgumentException if this type already has a client factory
     */
    public static void register(
            WindowType type,
            BiFunction<EntityClientPlayerMP, Packet100OpenWindow, ? extends GuiContainer> factory) {
        WindowTypes.requireRegistered(type);
        Objects.requireNonNull(factory, "Window screen factory");
        if (FACTORIES.putIfAbsent(type, factory) != null)
            throw new IllegalArgumentException("Window screen already registered: " + type.id());
    }

    /** Native packet dispatch hook. Returns false for vanilla and unregistered legacy mod types. */
    @ApiStatus.Internal
    public static boolean handleOpenWindow(EntityClientPlayerMP player, Packet100OpenWindow packet) {
        WindowType type = WindowTypes.get(packet.inventoryType);
        if (type == null) return false;
        open(player, type, packet);
        return true;
    }

    /** Name-based packet dispatch; rejects missing registrations, factories and coordinate mismatches. */
    @ApiStatus.Internal
    public static void handleOpenWindow(
            EntityClientPlayerMP player, ResourceLocation id,
            boolean hasCoordinates, Packet100OpenWindow packet) {
        WindowType type = WindowTypes.get(id);
        if (type == null || type.hasFixedNetworkId())
            throw new IllegalStateException("No named client window type registered for " + id);
        if (type.hasCoordinates() != hasCoordinates)
            throw new IllegalStateException("Window coordinate layout differs between client and server: " + id);
        open(player, type, packet);
    }

    private static void open(EntityClientPlayerMP player, WindowType type, Packet100OpenWindow packet) {
        var factory = FACTORIES.get(type);
        if (factory == null)
            throw new IllegalStateException("No client screen registered for window type " + type.id());
        GuiContainer screen = Objects.requireNonNull(factory.apply(player, packet), "Window screen");
        if (screen.inventorySlots.inventorySlots.size() != packet.slotsCount)
            throw new IllegalStateException("Window slot count differs between client and server: " + type.id());
        screen.inventorySlots.windowId = packet.windowId;
        player.openContainer = screen.inventorySlots;
        Minecraft.getMinecraft().displayGuiScreen(screen);
    }
}

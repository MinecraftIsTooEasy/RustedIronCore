package moddedmite.rustedironcore.client.api;

import moddedmite.rustedironcore.api.gui.WindowType;
import moddedmite.rustedironcore.api.gui.WindowTypes;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.EntityClientPlayerMP;
import net.minecraft.GuiContainer;
import net.minecraft.Minecraft;
import net.minecraft.Packet100OpenWindow;

import org.jetbrains.annotations.ApiStatus;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiFunction;

/**
 * Client factories for fixed window types. Register once during client initialization.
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
     * @param factory receives the client player and native opening packet, including optional coordinates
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

    /** Native packet dispatch hook. Returns false for vanilla and legacy mod types. */
    @ApiStatus.Internal
    public static boolean handleOpenWindow(EntityClientPlayerMP player, Packet100OpenWindow packet) {
        WindowType type = WindowTypes.get(packet.inventoryType);
        if (type == null) return false;
        var factory = FACTORIES.get(type);
        if (factory == null)
            throw new IllegalStateException("No client screen registered for window type " + type.id());
        GuiContainer screen = Objects.requireNonNull(factory.apply(player, packet), "Window screen");
        screen.inventorySlots.windowId = packet.windowId;
        player.openContainer = screen.inventorySlots;
        Minecraft.getMinecraft().displayGuiScreen(screen);
        return true;
    }
}

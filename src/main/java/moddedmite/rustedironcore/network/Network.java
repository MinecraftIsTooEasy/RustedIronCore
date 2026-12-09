package moddedmite.rustedironcore.network;

import moddedmite.rustedironcore.api.gui.WindowTypes;
import moddedmite.rustedironcore.api.util.FabricUtil;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.ServerPlayer;
import net.minecraft.server.MinecraftServer;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

public class Network {

    private static BiConsumer<ServerPlayer, Packet> clientSender;

    private static Consumer<Packet> serverSender;

    /*
     * Internal api, do not call
     * */
    public static void initServer(BiConsumer<ServerPlayer, Packet> sender) {
        clientSender = sender;
    }

    /*
     * Internal api, do not call
     * */
    public static void initClient(Consumer<Packet> sender) {
        serverSender = sender;
    }

    /**
     * Advances the player's native container session ID (1-100) and returns the new value.
     * This is distinct from the named screen type or a legacy Packet100OpenWindow.inventoryType.
     * Use {@link WindowTypes} to send the opening packet
     * and attach container synchronization.
     */
    @Environment(EnvType.SERVER)
    public static int nextWindowId(ServerPlayer player) {
        player.incrementWindowID();
        return player.currentWindowId;
    }

    @Environment(EnvType.SERVER)
    public static void sendToClient(ServerPlayer player, Packet packet) {
        clientSender.accept(player, packet);
    }

    @Environment(EnvType.SERVER)
    public static void sendToAllPlayers(Packet packet) {
        MinecraftServer.getServer().getConfigurationManager().sendPacketToAllPlayers(packet.toVanilla());
    }

    @Environment(EnvType.CLIENT)
    public static void sendToServer(Packet packet) {
        if (FabricUtil.isServer()) {
            throw new IllegalCallerException("don't let the server send packet to itself: " + packet.getChannel());
        }
        serverSender.accept(packet);
    }
}

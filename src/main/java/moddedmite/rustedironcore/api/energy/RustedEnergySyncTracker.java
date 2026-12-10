package moddedmite.rustedironcore.api.energy;

import moddedmite.rustedironcore.internal.network.packets.S2CSyncRustedEnergy;
import moddedmite.rustedironcore.network.Network;
import net.minecraft.Container;
import net.minecraft.ServerPlayer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.IntSupplier;

/**
 * Server-side delta tracker that synchronizes 32-bit {@link RustedEnergy} values
 * inside {@link Container#detectAndSendChanges()} without hitting the 16-bit signed short
 * limit of vanilla {@link net.minecraft.Packet105UpdateProgressbar}.
 */
public final class RustedEnergySyncTracker {

    private final List<Entry> entries = new ArrayList<>();
    private final Map<Object, Map<Integer, Long>> sentByPlayer = new IdentityHashMap<>();

    public RustedEnergySyncTracker addStorage(RustedEnergyStorage storage) {
        return this.addStorage(0, storage);
    }

    public RustedEnergySyncTracker addStorage(int slotId, RustedEnergyStorage storage) {
        Objects.requireNonNull(storage, "storage");
        return this.addValues(slotId, storage::getEnergyStored, storage::getMaxEnergyStored);
    }

    public RustedEnergySyncTracker addValues(int slotId, IntSupplier energySupplier, IntSupplier capacitySupplier) {
        Objects.requireNonNull(energySupplier, "energySupplier");
        Objects.requireNonNull(capacitySupplier, "capacitySupplier");
        for (int i = 0; i < this.entries.size(); i++) {
            if (this.entries.get(i).slotId == slotId) {
                throw new IllegalArgumentException("Duplicate RustedEnergy sync slotId: " + slotId);
            }
        }
        this.entries.add(new Entry(slotId, energySupplier, capacitySupplier));
        return this;
    }

    /**
     * Checks all tracked energy slots and sends delta packets to any {@link ServerPlayer} crafters.
     */
    public void detectAndSendChanges(Container container, List<?> crafters) {
        Objects.requireNonNull(container, "container");
        if (crafters == null || crafters.isEmpty()) {
            this.sentByPlayer.clear();
            return;
        }
        List<ServerPlayer> players = new ArrayList<>(crafters.size());
        for (Object crafter : crafters) {
            if (crafter instanceof ServerPlayer player) {
                players.add(player);
            }
        }
        this.detectAndSendChanges(container.windowId, players, Network::sendToClient);
    }

    /**
     * Generic delta synchronization helper parameterized by viewer handle and packet sink.
     */
    public <P> void detectAndSendChanges(int windowId, Iterable<? extends P> players, BiConsumer<P, S2CSyncRustedEnergy> sender) {
        Objects.requireNonNull(sender, "sender");
        if (players == null) {
            this.sentByPlayer.clear();
            return;
        }

        Set<Object> activePlayers = Collections.newSetFromMap(new IdentityHashMap<>());
        for (P player : players) {
            if (player == null) {
                continue;
            }
            activePlayers.add(player);
            Map<Integer, Long> playerState = this.sentByPlayer.computeIfAbsent(player, key -> new HashMap<>());
            for (Entry entry : this.entries) {
                int energy = entry.energySupplier.getAsInt();
                int capacity = entry.capacitySupplier.getAsInt();
                long packed = pack(energy, capacity);
                Long previous = playerState.get(entry.slotId);
                if (previous == null || previous.longValue() != packed) {
                    playerState.put(entry.slotId, packed);
                    sender.accept(player, new S2CSyncRustedEnergy(windowId, entry.slotId, energy, capacity));
                }
            }
        }

        // Prune viewers that left crafters so closed containers do not retain ServerPlayer references.
        Iterator<Object> iterator = this.sentByPlayer.keySet().iterator();
        while (iterator.hasNext()) {
            if (!activePlayers.contains(iterator.next())) {
                iterator.remove();
            }
        }
    }

    /**
     * Sends an immediate 32-bit RustedEnergy sync packet to {@code player}.
     */
    public static void sendNow(ServerPlayer player, int windowId, int slotId, int energy, int capacity) {
        Objects.requireNonNull(player, "player");
        Network.sendToClient(player, new S2CSyncRustedEnergy(windowId, slotId, energy, capacity));
    }

    private static long pack(int energy, int capacity) {
        return ((long) energy << 32) | (capacity & 0xFFFFFFFFL);
    }

    private record Entry(int slotId, IntSupplier energySupplier, IntSupplier capacitySupplier) {
    }
}

package moddedmite.rustedironcore.api.energy;

/**
 * Implemented by {@link net.minecraft.Container} subclasses that receive 32-bit
 * {@link RustedEnergy} synchronization packets from the server.
 */
public interface RustedEnergyContainerSync {

    /**
     * Called on the client when the server sends an updated RustedEnergy value for {@code slotId}.
     */
    void ric$onRustedEnergySync(int slotId, int energy, int capacity);
}

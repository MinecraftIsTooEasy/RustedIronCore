package moddedmite.rustedironcore;

import moddedmite.rustedironcore.api.energy.RustedEnergy;
import moddedmite.rustedironcore.api.event.Handlers;
import moddedmite.rustedironcore.api.advancement.CriteriaTriggers;
import moddedmite.rustedironcore.api.util.FabricUtil;
import moddedmite.rustedironcore.internal.client.energy.RustedEnergyTooltipListener;
import moddedmite.rustedironcore.internal.config.RICConfig;
import moddedmite.rustedironcore.internal.advancement.AdvancementEvents;
import moddedmite.rustedironcore.internal.event.listeners.CommandRegistry;
import moddedmite.rustedironcore.internal.event.listeners.DimensionRegistry;
import moddedmite.rustedironcore.internal.event.listeners.ModelEntityRegistry;
import moddedmite.rustedironcore.internal.event.listeners.PlayerEventListener;
import moddedmite.rustedironcore.internal.event.listeners.TickListener;
import moddedmite.rustedironcore.internal.multiblock.MultiblockTrackerImpl;
import moddedmite.rustedironcore.internal.network.Packets;
import moddedmite.rustedironcore.network.Network;
import net.fabricmc.api.ModInitializer;
import net.minecraft.Minecraft;
import net.xiaoyu233.fml.ModResourceManager;
import net.xiaoyu233.fml.config.ConfigRegistry;
import net.xiaoyu233.fml.reload.event.MITEEvents;

import java.util.Optional;

public class RustedIronCore implements ModInitializer {

    public static final String MOD_ID = "rusted_iron_core";
    public static final String MOD_NAME = "RustedIronCore";
    /**
     * Namespace for RIC's bundled resources and namespaced API identifiers: {@code ric}.
     * Resource files live under {@code assets/ric/}; the FML resource domain is registered by RIC
     * during client initialization. Reading this constant requires no initialization or GL context.
     * The loader's mod ID remains {@link #MOD_ID}.
     */
    public static final String RESOURCE_NAMESPACE = "ric";

    @Override
    public Optional<ConfigRegistry> createConfig() {
        return Optional.of(RICConfig.INSTANCE);
    }

    @Override
    public void onInitialize() {
        if (!FabricUtil.isServer()) {
            this.initClient();
        }
        this.initServer();
        this.registerInternals();
    }

    private void initClient() {
        ModResourceManager.addResourcePackDomain(RESOURCE_NAMESPACE);
        Network.initClient(packet -> Minecraft.getMinecraft().getNetHandler().addToSendQueue(packet.toVanilla()));
        Packets.registerClientReaders();
        Handlers.Tooltip.register(new RustedEnergyTooltipListener());
    }

    private void initServer() {
        Network.initServer((serverPlayer, packet) -> serverPlayer.playerNetServerHandler.sendPacketToPlayer(packet.toVanilla()));
        Packets.registerServerReaders();
    }

    private void registerInternals() {
        ModelEntityRegistry modelEntities = new ModelEntityRegistry();
        MITEEvents.MITE_EVENT_BUS.register(modelEntities);
        Handlers.EntityTracker.register(modelEntities);
        RustedEnergy.init();
        MultiblockTrackerImpl.init();
        CriteriaTriggers.init();
        AdvancementEvents advancements = new AdvancementEvents();
        Handlers.Initialization.register(advancements);
        Handlers.PlayerEvent.register(advancements);
        Handlers.Tick.register(advancements);
        Handlers.Achievement.register(advancements);
        Handlers.EntityEvent.register(advancements);
        Handlers.PlayerEvent.register(new PlayerEventListener());
        Handlers.Tick.register(new TickListener());
        Handlers.Command.register(new CommandRegistry());
        if (RICConfig.UseCustomDimension.get()) {
            Handlers.Dimension.register(new DimensionRegistry());
        }
    }

}

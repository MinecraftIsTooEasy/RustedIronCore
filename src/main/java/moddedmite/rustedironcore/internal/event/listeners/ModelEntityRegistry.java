package moddedmite.rustedironcore.internal.event.listeners;

import com.google.common.eventbus.Subscribe;

import moddedmite.rustedironcore.RustedIronCore;
import moddedmite.rustedironcore.api.entity.Interaction;
import moddedmite.rustedironcore.api.event.events.EntityTrackerRegisterEvent;
import moddedmite.rustedironcore.internal.network.packets.S2CInteractionSpawn;

import net.xiaoyu233.fml.reload.event.EntityRegisterEvent;
import net.xiaoyu233.fml.reload.utils.IdUtil;

import java.util.function.Consumer;

public final class ModelEntityRegistry implements Consumer<EntityTrackerRegisterEvent> {

    @Subscribe
    public void onEntityRegister(EntityRegisterEvent event) {
        event.register(Interaction.class, RustedIronCore.MOD_ID, "interaction", IdUtil.getNextEntityID());
    }

    @Override
    public void accept(EntityTrackerRegisterEvent event) {
        // EntityType.INTERACTION uses ten chunks and a three-tick native update interval.
        event.registerEntityTracker(entity -> entity instanceof Interaction, 160, 3, false);
        event.registerEntityPacket(
                entity -> entity instanceof Interaction,
                entity -> new S2CInteractionSpawn((Interaction) entity));
    }
}

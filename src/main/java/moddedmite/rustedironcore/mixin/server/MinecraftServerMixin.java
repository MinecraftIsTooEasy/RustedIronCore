package moddedmite.rustedironcore.mixin.server;

import moddedmite.rustedironcore.api.event.Handlers;
import moddedmite.rustedironcore.api.event.events.PlayerLoggedInEvent;
import moddedmite.rustedironcore.api.event.events.PlayerLoggedOutEvent;
import moddedmite.rustedironcore.api.player.PlayerAPI;
import moddedmite.rustedironcore.internal.multiblock.MultiblockTrackerImpl;
import net.minecraft.EntityPlayer;
import net.minecraft.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftServer.class)
public abstract class MinecraftServerMixin {
    @Inject(method = "playerLoggedIn", at = @At("RETURN"))
    private void onPlayerLoggedIn(ServerPlayer player, CallbackInfo ci) {
        boolean firstLogin = (((PlayerAPI) (EntityPlayer) player)).ric$IsFirstLogin();
        Handlers.PlayerEvent.onPlayerLoggedIn(new PlayerLoggedInEvent(player, firstLogin));
        if (firstLogin) {
            ((PlayerAPI) ((EntityPlayer) player)).ric$SetFirstLogin(false);
        }
    }

    @Inject(method = "playerLoggedOut", at = @At("RETURN"))
    private void onPlayerLoggedOut(ServerPlayer player, CallbackInfo ci) {
        Handlers.PlayerEvent.onPlayerLoggedOut(new PlayerLoggedOutEvent(player));
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void onTick(CallbackInfo ci) {
        MultiblockTrackerImpl.onServerTick();
        Handlers.Tick.onServerTick(MinecraftServer.getServer());
    }

    @Inject(method = "stopServer", at = @At("RETURN"))
    private void ric$onStopServer(CallbackInfo ci) {
        MultiblockTrackerImpl.clearAll();
    }
}

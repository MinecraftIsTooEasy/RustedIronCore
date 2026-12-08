package moddedmite.rustedironcore.internal.command;

import moddedmite.rustedironcore.internal.advancement.AdvancementFunctions;

import net.minecraft.server.MinecraftServer;

/**
 * Shared execution for live rigs and persisted interaction entities.
 */
public final class AnimationFunctions {

    public static void run(String script, AnimationCommandSource source) {
        for (String line : script.lines().toList()) {
            String command = line.strip();
            if (command.isEmpty() || command.startsWith("#")) continue;
            if (command.startsWith("function "))
                AdvancementFunctions.run(command.substring(9).strip(), source);
            else
                MinecraftServer.getServer()
                        .getCommandManager()
                        .executeCommand(source, source.resolveSelf(command), false);
        }
    }
}

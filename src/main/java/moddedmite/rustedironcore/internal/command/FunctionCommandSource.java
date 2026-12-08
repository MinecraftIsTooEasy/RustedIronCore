package moddedmite.rustedironcore.internal.command;

import net.minecraft.ICommandSender;

/**
 * Native command sender plus the modern function executor's @s binding.
 */
public interface FunctionCommandSource extends ICommandSender {

    String resolveSelf(String command);
}

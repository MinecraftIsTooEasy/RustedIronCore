package moddedmite.rustedironcore.internal.command;

import moddedmite.rustedironcore.api.model.blockbench.BlockbenchAnimationContext;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchVector;

import net.minecraft.ChatMessageComponent;
import net.minecraft.ChunkCoordinates;
import net.minecraft.World;

/**
 * Function permission and locator position, with the actual rig owner as executor.
 */
public record AnimationCommandSource(BlockbenchAnimationContext context, BlockbenchVector position)
        implements FunctionCommandSource {

    @Override
    public String getCommandSenderName() {
        return context.entity() == null ? "Blockbench" : context.entity().getEntityName();
    }

    @Override
    public void sendChatToPlayer(ChatMessageComponent message) {
    }

    @Override
    public boolean canCommandSenderUseCommand(int level, String command) {
        return level <= 2;
    }

    @Override
    public ChunkCoordinates getPlayerCoordinates() {
        return new ChunkCoordinates(
                (int) Math.floor(position.x()),
                (int) Math.floor(position.y()),
                (int) Math.floor(position.z()));
    }

    @Override
    public World getEntityWorld() {
        return context.world();
    }

    @Override
    public String resolveSelf(String command) {
        StringBuilder result = new StringBuilder();
        char quote = 0;
        boolean escaped = false;
        for (int i = 0; i < command.length(); i++) {
            char c = command.charAt(i);
            if (escaped) {
                result.append(c);
                escaped = false;
                continue;
            }
            if (c == '\\' && quote != 0) {
                result.append(c);
                escaped = true;
                continue;
            }
            if (c == '\'' || c == '"') {
                if (quote == c) quote = 0;
                else if (quote == 0) quote = c;
            }
            if (quote == 0
                    && command.startsWith("@s", i)
                    && (i == 0 || Character.isWhitespace(command.charAt(i - 1)))
                    && (i + 2 == command.length()
                    || Character.isWhitespace(command.charAt(i + 2)))) {
                if (context.entity() == null)
                    throw new IllegalStateException("@s requires an animation entity executor");
                result.append(getCommandSenderName());
                i++;
            } else result.append(c);
        }
        return result.toString();
    }
}

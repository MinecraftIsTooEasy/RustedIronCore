package moddedmite.rustedironcore.internal.command;

import moddedmite.rustedironcore.api.multiblock.BlockPos;
import moddedmite.rustedironcore.api.multiblock.MatchFailure;
import moddedmite.rustedironcore.api.multiblock.MultiblockHandle;
import moddedmite.rustedironcore.api.multiblock.MultiblockMatch;
import moddedmite.rustedironcore.api.multiblock.MultiblockPattern;
import moddedmite.rustedironcore.api.multiblock.MultiblockTracker;
import moddedmite.rustedironcore.api.multiblock.Multiblocks;
import moddedmite.rustedironcore.internal.event.listeners.CommandRegistry;
import moddedmite.rustedironcore.internal.multiblock.MultiblockTrackerImpl;
import net.minecraft.ChatMessageComponent;
import net.minecraft.CommandBase;
import net.minecraft.EnumChatFormatting;
import net.minecraft.EnumFace;
import net.minecraft.ICommandSender;
import net.minecraft.ResourceLocation;
import net.minecraft.World;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MultiblockCommand extends CommandBase {

    private static final List<String> SUBCOMMANDS = List.of("list", "patterns", "at", "check", "stats");
    private static final List<String> CHECK_MODES = List.of("any", "mirrored", "north", "south", "east", "west");

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public String getCommandName() {
        return CommandRegistry.COMMAND_PREFIX + "multiblock";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "commands.ricmultiblock.usage";
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        if (args.length == 0) {
            this.sendInfo(sender, "Usage: /" + this.getCommandName()
                    + " <list|patterns|at [x y z]|check <patternId> [x y z] [any|mirrored|north|south|east|west]|stats>");
            return;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "list" -> this.handleList(sender);
            case "patterns" -> this.handlePatterns(sender);
            case "at" -> this.handleAt(sender, args);
            case "check" -> this.handleCheck(sender, args);
            case "stats" -> this.handleStats(sender);
            default -> this.sendError(sender, "Unknown subcommand '" + args[0]
                    + "'. Try: list, patterns, at, check, stats");
        }
    }

    private void handleList(ICommandSender sender) {
        World world = sender.getEntityWorld();
        if (world == null) {
            this.sendError(sender, "No active world for command sender.");
            return;
        }
        Collection<MultiblockHandle<?>> handles = MultiblockTracker.getAll(world);
        int dimId = world.provider != null ? world.provider.dimensionId : 0;
        this.sendHeader(sender, "Tracked multiblocks in dim " + dimId + ": " + handles.size()
                + " (registered patterns: " + Multiblocks.getPatterns().size() + ")");
        for (MultiblockHandle<?> handle : handles) {
            this.sendInfo(sender, "  " + formatHandleSummary(handle));
        }
    }

    private void handlePatterns(ICommandSender sender) {
        Map<ResourceLocation, MultiblockPattern> patterns = Multiblocks.getPatterns();
        this.sendHeader(sender, "Registered multiblock patterns: " + patterns.size());
        for (Map.Entry<ResourceLocation, MultiblockPattern> entry : patterns.entrySet()) {
            MultiblockPattern p = entry.getValue();
            String heightRange = p.minHeight() == p.maxHeight()
                    ? String.valueOf(p.minHeight())
                    : p.minHeight() + ".." + p.maxHeight();
            this.sendInfo(sender, "  - " + entry.getKey() + " [" + p.width() + "x" + heightRange + "x" + p.depth() + "]");
        }
    }

    private void handleAt(ICommandSender sender, String[] args) {
        World world = sender.getEntityWorld();
        if (world == null) {
            this.sendError(sender, "No active world for command sender.");
            return;
        }
        BlockPos pos;
        if (args.length == 1) {
            pos = BlockPos.fromChunkCoordinates(sender.getPlayerCoordinates());
        } else if (args.length == 4) {
            pos = new BlockPos(
                    parseInt(sender, args[1]),
                    parseInt(sender, args[2]),
                    parseInt(sender, args[3])
            );
        } else {
            this.sendError(sender, "Usage: /" + this.getCommandName() + " at [x y z]");
            return;
        }
        List<MultiblockHandle<?>> handles = MultiblockTracker.findAt(world, pos);
        if (handles.isEmpty()) {
            this.sendInfo(sender, "No tracked multiblocks cover (" + pos.toShortString() + ").");
            return;
        }
        this.sendHeader(sender, "Multiblocks at (" + pos.toShortString() + "): " + handles.size());
        for (MultiblockHandle<?> handle : handles) {
            this.sendInfo(sender, "  " + formatHandleSummary(handle));
        }
    }

    private void handleCheck(ICommandSender sender, String[] args) {
        if (args.length < 2) {
            this.sendError(sender, "Usage: /" + this.getCommandName()
                    + " check <patternId> [x y z] [any|mirrored|north|south|east|west]");
            return;
        }
        World world = sender.getEntityWorld();
        if (world == null) {
            this.sendError(sender, "No active world for command sender.");
            return;
        }
        ResourceLocation patternId = new ResourceLocation(args[1], false);
        MultiblockPattern pattern = Multiblocks.getPattern(patternId);
        if (pattern == null) {
            this.sendError(sender, "Unknown multiblock pattern: " + patternId);
            return;
        }

        BlockPos origin;
        String mode;
        if (args.length == 2) {
            origin = BlockPos.fromChunkCoordinates(sender.getPlayerCoordinates());
            mode = "any";
        } else if (args.length == 3) {
            origin = BlockPos.fromChunkCoordinates(sender.getPlayerCoordinates());
            mode = args[2];
        } else if (args.length == 5 || args.length == 6) {
            origin = new BlockPos(
                    parseInt(sender, args[2]),
                    parseInt(sender, args[3]),
                    parseInt(sender, args[4])
            );
            mode = args.length == 6 ? args[5] : "any";
        } else {
            this.sendError(sender, "Usage: /" + this.getCommandName()
                    + " check <patternId> [x y z] [any|mirrored|north|south|east|west]");
            return;
        }

        MultiblockMatch match = switch (mode.toLowerCase(Locale.ROOT)) {
            case "any" -> pattern.matchHorizontal(world, origin.x(), origin.y(), origin.z());
            case "mirrored" -> pattern.matchHorizontalMirrored(world, origin.x(), origin.y(), origin.z());
            case "north" -> pattern.match(world, origin.x(), origin.y(), origin.z(), EnumFace.NORTH);
            case "south" -> pattern.match(world, origin.x(), origin.y(), origin.z(), EnumFace.SOUTH);
            case "east" -> pattern.match(world, origin.x(), origin.y(), origin.z(), EnumFace.EAST);
            case "west" -> pattern.match(world, origin.x(), origin.y(), origin.z(), EnumFace.WEST);
            default -> {
                this.sendError(sender, "Invalid orientation mode '" + mode + "'. Expected: any, mirrored, north, south, east, west");
                yield null;
            }
        };
        if (match == null) {
            return;
        }

        if (match.isSuccess()) {
            this.sendSuccess(sender, "MATCHED " + patternId + " at (" + origin.toShortString() + ")"
                    + " [" + match.transform().rotation() + "/" + match.transform().mirror() + "]"
                    + " blocks=" + match.positions().size()
                    + " bounds=(" + match.minPos().toShortString() + ")->(" + match.maxPos().toShortString() + ")"
                    + " contextKeys=" + match.context().asMap().keySet()
                    + " positionKeys=" + match.context().allPositions().keySet());
        } else {
            MatchFailure failure = match.failure();
            this.sendError(sender, failure != null ? failure.toReadableString() : "Match failed");
        }
    }

    private void handleStats(ICommandSender sender) {
        List<MultiblockTrackerImpl.WorldStats> stats = MultiblockTrackerImpl.getAllWorldStats();
        this.sendHeader(sender, "Multiblock tracker stats (registered patterns: " + Multiblocks.getPatterns().size() + ")");
        if (stats.isEmpty()) {
            this.sendInfo(sender, "  No active multiblocks tracked in any dimension.");
            return;
        }
        for (MultiblockTrackerImpl.WorldStats worldStat : stats) {
            this.sendInfo(sender, "  dim " + worldStat.dimensionId()
                    + ": handles=" + worldStat.handleCount()
                    + ", pendingDirty=" + worldStat.pendingDirtyCount());
        }
    }

    private static String formatHandleSummary(MultiblockHandle<?> handle) {
        String patternText = handle.patternId() != null ? handle.patternId().toString() : "<custom>";
        String ownerText = handle.owner().getClass().getSimpleName();
        if (ownerText.isEmpty()) {
            ownerText = handle.owner().toString();
        }
        return "#" + handle.id()
                + " pattern=" + patternText
                + " owner=" + ownerText
                + " blocks=" + handle.positions().size()
                + " chunks=" + handle.chunkKeys().size()
                + " bounds=(" + handle.minPos().toShortString() + ")->(" + handle.maxPos().toShortString() + ")";
    }

    private void sendHeader(ICommandSender sender, String message) {
        sender.sendChatToPlayer(ChatMessageComponent.createFromText(message).setColor(EnumChatFormatting.AQUA));
    }

    private void sendSuccess(ICommandSender sender, String message) {
        sender.sendChatToPlayer(ChatMessageComponent.createFromText(message).setColor(EnumChatFormatting.GREEN));
    }

    private void sendInfo(ICommandSender sender, String message) {
        sender.sendChatToPlayer(ChatMessageComponent.createFromText(message).setColor(EnumChatFormatting.GRAY));
    }

    private void sendError(ICommandSender sender, String message) {
        sender.sendChatToPlayer(ChatMessageComponent.createFromText(message).setColor(EnumChatFormatting.RED));
    }

    @Override
    public List addTabCompletionOptions(ICommandSender sender, String[] args) {
        if (args.length == 1) {
            return getListOfStringsFromIterableMatchingLastWord(args, SUBCOMMANDS);
        }
        if (args.length == 2 && "check".equalsIgnoreCase(args[0])) {
            List<String> ids = new ArrayList<>(Multiblocks.getPatternIds().size());
            for (ResourceLocation id : Multiblocks.getPatternIds()) {
                ids.add(id.toString());
            }
            return getListOfStringsFromIterableMatchingLastWord(args, ids);
        }
        if ("check".equalsIgnoreCase(args[0]) && (args.length == 3 || args.length == 6)) {
            return getListOfStringsFromIterableMatchingLastWord(args, CHECK_MODES);
        }
        return null;
    }
}

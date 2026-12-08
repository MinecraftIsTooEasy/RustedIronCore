package moddedmite.rustedironcore.internal.command;

import com.google.gson.JsonObject;
import com.mojang.brigadier.StringReader;

import moddedmite.rustedironcore.api.advancement.AdvancementContext;
import moddedmite.rustedironcore.api.advancement.Advancements;
import moddedmite.rustedironcore.api.model.animatedjava.DisplayBlockState;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchVector;
import moddedmite.rustedironcore.internal.advancement.AdvancementLocationPredicates;
import moddedmite.rustedironcore.internal.advancement.AdvancementLootConditions;
import moddedmite.rustedironcore.internal.chat.NbtPathEvaluator;

import net.minecraft.Entity;
import net.minecraft.EntityPlayer;
import net.minecraft.NBTBase;
import net.minecraft.NBTTagCompound;
import net.minecraft.TileEntity;
import net.minecraft.World;
import net.minecraft.server.MinecraftServer;

import java.util.List;

/**
 * ExecuteCommand's conditional predicates, with actual world/entity/NBT/scoreboard queries.
 */
public final class AnimationConditions {

    public static boolean test(String condition, AnimationCommandSource source) {
        StringReader reader = new StringReader(condition);
        boolean result = true;
        reader.skipWhitespace();
        while (reader.canRead()) {
            String operator = AnimationArguments.token(reader);
            if (!operator.equals("if") && !operator.equals("unless"))
                throw new IllegalArgumentException("Expected execute if/unless: " + operator);
            String kind = AnimationArguments.token(reader);
            boolean match =
                    switch (kind) {
                        case "entity" -> !AnimationEntitySelector.select(
                                        AnimationArguments.token(reader), source)
                                .isEmpty();
                        case "score" -> score(reader, source);
                        case "block" -> block(reader, source);
                        case "blocks" -> blocks(reader, source);
                        case "loaded" -> loaded(reader, source);
                        case "dimension" -> dimension(
                                AnimationArguments.token(reader), source.context().world());
                        case "predicate" -> predicate(AnimationArguments.token(reader), source);
                        case "data" -> data(reader, source);
                        default -> throw new IllegalArgumentException(
                                "Unsupported execute condition: " + kind);
                    };
            result = operator.equals("if") == match;
            // ExecuteCommand forks no contexts after a failed condition.
            if (!result) return false;
            reader.skipWhitespace();
        }
        return result;
    }

    private static boolean score(StringReader reader, AnimationCommandSource source) {
        String holder = holder(AnimationArguments.token(reader), source);
        String objective = AnimationArguments.token(reader);
        Integer left = AnimationEntitySelector.score(source.context().world(), holder, objective);
        String operation = AnimationArguments.token(reader);
        if (operation.equals("matches")) {
            String range = AnimationArguments.token(reader);
            return left != null && AnimationArguments.range(range, left);
        }
        String other = holder(AnimationArguments.token(reader), source);
        Integer right =
                AnimationEntitySelector.score(
                        source.context().world(), other, AnimationArguments.token(reader));
        if (left == null || right == null) return false;
        return switch (operation) {
            case "=" -> left.intValue() == right;
            case "<" -> left < right;
            case "<=" -> left <= right;
            case ">" -> left > right;
            case ">=" -> left >= right;
            default -> throw new IllegalArgumentException(
                    "Invalid execute score comparison: " + operation);
        };
    }

    private static String holder(String token, AnimationCommandSource source) {
        if (!token.startsWith("@")) return AnimationArguments.unquote(token);
        List<Entity> entities = AnimationEntitySelector.select(token, source);
        if (entities.size() != 1)
            throw new IllegalArgumentException("Score condition requires one entity");
        return AnimationEntitySelector.scoreName(entities.get(0));
    }

    private static boolean block(StringReader reader, AnimationCommandSource source) {
        BlockbenchVector position = position(reader, source);
        String argument = AnimationArguments.token(reader);
        int compound = argument.indexOf('{');
        String state = compound < 0 ? argument : argument.substring(0, compound);
        boolean tag = state.startsWith("#");
        DisplayBlockState parsed = DisplayBlockState.parse(tag ? state.substring(1) : state);
        World world = source.context().world();
        int x = floor(position.x()), y = floor(position.y()), z = floor(position.z());
        requireLoaded(world, x, y, z);
        if (!AdvancementLocationPredicates.blockId(
                (tag ? "#" : "") + parsed.block(), world, x, y, z)) return false;
        var actual = Advancements.blockState(world, x, y, z);
        for (var property : parsed.properties().entrySet())
            if (!property.getValue().equals(actual.get(property.getKey()))) return false;
        if (compound < 0) return true;
        TileEntity tile = world.getBlockTileEntity(x, y, z);
        if (tile == null) return false;
        NBTTagCompound nbt = new NBTTagCompound();
        tile.writeToNBT(nbt);
        return NbtPathEvaluator.predicate(argument.substring(compound)).test(nbt);
    }

    private static boolean loaded(StringReader reader, AnimationCommandSource source) {
        BlockbenchVector position = position(reader, source);
        return source.context()
                .world()
                .blockExists(floor(position.x()), floor(position.y()), floor(position.z()));
    }

    private static boolean dimension(String id, World world) {
        String normalized = id.contains(":") ? id : "minecraft:" + id;
        return switch (normalized) {
            case "minecraft:overworld" -> world.provider.dimensionId == 0;
            case "minecraft:the_nether" -> world.provider.dimensionId == -1;
            case "minecraft:the_end" -> world.provider.dimensionId == 1;
            default -> throw new IllegalArgumentException("Unknown dimension resource: " + id);
        };
    }

    private static boolean predicate(String id, AnimationCommandSource source) {
        JsonObject reference = new JsonObject();
        reference.addProperty("condition", "minecraft:reference");
        reference.addProperty("name", id);
        AdvancementLootConditions.validate(reference);
        Entity owner = source.context().entity();
        return AdvancementLootConditions.matches(
                reference,
                new AdvancementContext(
                        source.context().world(),
                        owner instanceof EntityPlayer player ? player : null,
                        owner,
                        null,
                        source.position().x(),
                        source.position().y(),
                        source.position().z()));
    }

    private static boolean data(StringReader reader, AnimationCommandSource source) {
        String type = AnimationArguments.token(reader);
        NBTBase tag;
        switch (type) {
            case "entity" -> {
                var selected =
                        AnimationEntitySelector.select(AnimationArguments.token(reader), source);
                if (selected.size() != 1)
                    throw new IllegalArgumentException("Data condition requires one entity");
                tag = AnimationEntitySelector.nbt(selected.get(0));
            }
            case "block" -> {
                BlockbenchVector position = position(reader, source);
                TileEntity tile =
                        source.context()
                                .world()
                                .getBlockTileEntity(
                                        floor(position.x()),
                                        floor(position.y()),
                                        floor(position.z()));
                NBTTagCompound data = new NBTTagCompound();
                if (tile != null) tile.writeToNBT(data);
                tag = data;
            }
            case "storage" -> {
                String id = AnimationArguments.token(reader);
                if (source.context().world().isRemote)
                    throw new IllegalStateException("Command storage is server-owned");
                tag =
                        CommandStorageData.get(
                                        MinecraftServer.getServer().worldServerForDimension(0))
                                .get(id);
            }
            default -> throw new IllegalArgumentException("Unknown data accessor: " + type);
        }
        return !NbtPathEvaluator.get(tag, AnimationArguments.token(reader)).isEmpty();
    }

    private static boolean blocks(StringReader reader, AnimationCommandSource source) {
        BlockbenchVector start = position(reader, source),
                end = position(reader, source),
                destination = position(reader, source);
        String mode = AnimationArguments.token(reader);
        if (!mode.equals("all") && !mode.equals("masked"))
            throw new IllegalArgumentException("Unknown blocks comparison mode: " + mode);
        int minX = Math.min(floor(start.x()), floor(end.x())),
                minY = Math.min(floor(start.y()), floor(end.y())),
                minZ = Math.min(floor(start.z()), floor(end.z()));
        int width = Math.abs(floor(start.x()) - floor(end.x())) + 1,
                height = Math.abs(floor(start.y()) - floor(end.y())) + 1,
                depth = Math.abs(floor(start.z()) - floor(end.z())) + 1;
        if ((long) width * height * depth > 32768)
            throw new IllegalArgumentException("Execute blocks comparison exceeds 32768 blocks");
        World world = source.context().world();
        for (int dx = 0; dx < width; dx++)
            for (int dy = 0; dy < height; dy++)
                for (int dz = 0; dz < depth; dz++) {
                    int x = minX + dx, y = minY + dy, z = minZ + dz;
                    int tx = floor(destination.x()) + dx,
                            ty = floor(destination.y()) + dy,
                            tz = floor(destination.z()) + dz;
                    requireLoaded(world, x, y, z);
                    requireLoaded(world, tx, ty, tz);
                    int block = world.getBlockId(x, y, z);
                    if (mode.equals("masked") && block == 0) continue;
                    if (block != world.getBlockId(tx, ty, tz)
                            || world.getBlockMetadata(x, y, z)
                            != world.getBlockMetadata(tx, ty, tz)) return false;
                    TileEntity first = world.getBlockTileEntity(x, y, z),
                            second = world.getBlockTileEntity(tx, ty, tz);
                    if (first != null) {
                        if (second == null) return false;
                        NBTTagCompound a = new NBTTagCompound(), b = new NBTTagCompound();
                        first.writeToNBT(a);
                        second.writeToNBT(b);
                        for (String key : List.of("x", "y", "z")) {
                            a.removeTag(key);
                            b.removeTag(key);
                        }
                        if (!a.equals(b)) return false;
                    }
                }
        return true;
    }

    private static BlockbenchVector position(StringReader reader, AnimationCommandSource source) {
        String x = AnimationArguments.token(reader),
                y = AnimationArguments.token(reader),
                z = AnimationArguments.token(reader);
        if (x.startsWith("^") || y.startsWith("^") || z.startsWith("^")) {
            if (!x.startsWith("^") || !y.startsWith("^") || !z.startsWith("^"))
                throw new IllegalArgumentException("Cannot mix local and world coordinates");
            BlockbenchVector offset = new BlockbenchVector(local(x), local(y), local(z));
            return source.position()
                    .add(source.context().modelToWorld().get().rotation().transform(offset));
        }
        return new BlockbenchVector(
                AnimationArguments.coordinate(x, source.position().x()),
                AnimationArguments.coordinate(y, source.position().y()),
                AnimationArguments.coordinate(z, source.position().z()));
    }

    private static double local(String value) {
        return value.length() == 1 ? 0 : Double.parseDouble(value.substring(1));
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }

    private static void requireLoaded(World world, int x, int y, int z) {
        if (!world.blockExists(x, y, z))
            throw new IllegalArgumentException("Execute condition references an unloaded position");
    }
}

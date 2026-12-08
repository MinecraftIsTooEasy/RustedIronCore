package moddedmite.rustedironcore.internal.command;

import com.google.gson.JsonObject;

import moddedmite.rustedironcore.api.advancement.AdvancementContext;
import moddedmite.rustedironcore.api.advancement.Advancements;
import moddedmite.rustedironcore.api.entity.EntityTagAccess;
import moddedmite.rustedironcore.internal.advancement.AdvancementAdapters;
import moddedmite.rustedironcore.internal.advancement.AdvancementLootConditions;
import moddedmite.rustedironcore.internal.chat.NbtPathEvaluator;
import moddedmite.rustedironcore.mixin.accessor.ScoreboardScoresAccessor;

import net.minecraft.Entity;
import net.minecraft.EntityPlayer;
import net.minecraft.NBTTagCompound;
import net.minecraft.ResourceLocation;
import net.minecraft.Score;
import net.minecraft.ScoreObjective;
import net.minecraft.World;
import net.minecraft.server.MinecraftServer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * EntitySelector/EntitySelectorOptions predicates evaluated against MITE's actual entities.
 */
public final class AnimationEntitySelector {

    public static List<Entity> select(String input, AnimationCommandSource source) {
        World world = source.context().world();
        if (!input.startsWith("@")) {
            String name = AnimationArguments.unquote(input);
            return entities(source, false).stream()
                    .filter(
                            entity ->
                                    entity.getUniqueID().toString().equals(name)
                                            || entity instanceof EntityPlayer
                                            && entity.getEntityName().equals(name))
                    .limit(1)
                    .toList();
        }
        if (input.length() < 2 || "parens".indexOf(input.charAt(1)) < 0)
            throw new IllegalArgumentException("Unknown entity selector: " + input);
        char type = input.charAt(1);
        List<Map.Entry<String, String>> options = List.of();
        if (input.length() > 2) {
            if (input.charAt(2) != '[' || !input.endsWith("]"))
                throw new IllegalArgumentException("Invalid entity selector: " + input);
            options = AnimationArguments.options(input.substring(3, input.length() - 1));
        }
        double x = source.position().x(), y = source.position().y(), z = source.position().z();
        Double dx = null, dy = null, dz = null;
        int limit =
                type == 'p' || type == 'r' || type == 's' || type == 'n' ? 1 : Integer.MAX_VALUE;
        String sort = type == 'p' || type == 'n' ? "nearest" : type == 'r' ? "random" : "arbitrary";
        boolean local = type == 's';
        List<Predicate<Entity>> predicates = new ArrayList<>();
        Set<String> single =
                Set.of(
                        "x",
                        "y",
                        "z",
                        "dx",
                        "dy",
                        "dz",
                        "distance",
                        "level",
                        "x_rotation",
                        "y_rotation",
                        "limit",
                        "sort",
                        "scores",
                        "advancements");
        Set<String> seen = new HashSet<>();
        for (var option : options) {
            String key = option.getKey(), raw = option.getValue();
            if (single.contains(key) && !seen.add(key))
                throw new IllegalArgumentException("Repeated selector option: " + key);
            boolean invert = raw.startsWith("!");
            if (invert
                    && !Set.of("name", "type", "tag", "team", "gamemode", "nbt", "predicate")
                    .contains(key))
                throw new IllegalArgumentException(
                        "This selector option cannot be negated: " + key);
            String value = AnimationArguments.unquote(invert ? raw.substring(1) : raw);
            Predicate<Entity> predicate = null;
            switch (key) {
                case "x" -> {
                    x = Double.parseDouble(value);
                    local = true;
                }
                case "y" -> {
                    y = Double.parseDouble(value);
                    local = true;
                }
                case "z" -> {
                    z = Double.parseDouble(value);
                    local = true;
                }
                case "dx" -> {
                    dx = Double.parseDouble(value);
                    local = true;
                }
                case "dy" -> {
                    dy = Double.parseDouble(value);
                    local = true;
                }
                case "dz" -> {
                    dz = Double.parseDouble(value);
                    local = true;
                }
                case "distance" -> {
                    AnimationArguments.nonnegativeRange(value);
                    local = true; // evaluated after coordinate options
                }
                case "limit" -> {
                    limit = Integer.parseInt(value);
                    if (limit < 1 || type == 's')
                        throw new IllegalArgumentException("Invalid selector limit");
                }
                case "sort" -> {
                    if (!Set.of("nearest", "furthest", "random", "arbitrary").contains(value)
                            || type == 's')
                        throw new IllegalArgumentException("Invalid selector sort: " + value);
                    sort = value;
                }
                case "name" -> predicate = entity -> entity.getEntityName().equals(value);
                case "type" -> predicate = entity -> AdvancementAdapters.entityType(value, entity);
                case "tag" -> predicate =
                        entity ->
                                value.isEmpty()
                                        ? ((EntityTagAccess) entity).ric$getTags().isEmpty()
                                        : ((EntityTagAccess) entity)
                                        .ric$getTags()
                                        .contains(value);
                case "team" -> predicate =
                        entity -> {
                            var team =
                                    entity.worldObj
                                            .getScoreboard()
                                            .getPlayersTeam(scoreName(entity));
                            return value.isEmpty()
                                    ? team == null
                                    : team != null && team.func_96661_b().equals(value);
                        };
                case "level" -> {
                    AnimationArguments.nonnegativeRange(value);
                    predicate =
                            entity ->
                                    entity instanceof EntityPlayer player
                                            && AnimationArguments.range(
                                            value, player.getExperienceLevel());
                }
                case "gamemode" -> predicate =
                        entity ->
                                entity instanceof EntityPlayer player
                                        && switch (value) {
                                    case "creative" -> player.capabilities.isCreativeMode;
                                    case "survival" -> !player.capabilities.isCreativeMode
                                            && player.capabilities
                                            .allowEdit;
                                    case "adventure" -> !player.capabilities.isCreativeMode
                                            && !player.capabilities
                                            .allowEdit;
                                    case "spectator" -> false; // MITE has no spectator game
                                    // mode.
                                    default -> throw new IllegalArgumentException(
                                            "Unknown game mode: " + value);
                                };
                case "x_rotation" -> predicate = entity -> rotationRange(value, entity.rotationPitch);
                case "y_rotation" -> predicate = entity -> rotationRange(value, entity.rotationYaw);
                case "nbt" -> {
                    var pattern = NbtPathEvaluator.predicate(value);
                    predicate = entity -> pattern.test(nbt(entity));
                }
                case "scores" -> {
                    var ranges = compound(value);
                    predicate =
                            entity ->
                                    ranges.stream()
                                            .allMatch(
                                                    range -> {
                                                        Integer score =
                                                                score(
                                                                        entity.worldObj,
                                                                        scoreName(entity),
                                                                        range.getKey());
                                                        return score != null
                                                                && AnimationArguments.range(
                                                                range.getValue(), score);
                                                    });
                }
                case "advancements" -> {
                    var required = compound(value);
                    predicate =
                            entity ->
                                    entity instanceof EntityPlayer player
                                            && required.stream()
                                            .allMatch(
                                                    entry -> {
                                                        var id =
                                                                new ResourceLocation(
                                                                        entry.getKey());
                                                        var advancement =
                                                                Advancements.get(id);
                                                        var progress =
                                                                Advancements.getProgress(
                                                                                player)
                                                                        .getProgress(id);
                                                        if (advancement == null)
                                                            return false;
                                                        String requirement =
                                                                entry.getValue();
                                                        if (requirement.startsWith("{"))
                                                            return compound(requirement)
                                                                    .stream()
                                                                    .allMatch(
                                                                            criterion ->
                                                                                    (progress
                                                                                            != null
                                                                                            && progress
                                                                                            .hasCriterion(
                                                                                                    criterion
                                                                                                            .getKey()))
                                                                                            == Boolean
                                                                                            .parseBoolean(
                                                                                                    criterion
                                                                                                            .getValue()));
                                                        return (progress != null
                                                                && progress.isDone(
                                                                advancement))
                                                                == Boolean.parseBoolean(
                                                                requirement);
                                                    });
                }
                case "predicate" -> {
                    JsonObject reference = new JsonObject();
                    reference.addProperty("condition", "minecraft:reference");
                    reference.addProperty("name", value);
                    AdvancementLootConditions.validate(reference);
                    predicate =
                            entity ->
                                    AdvancementLootConditions.matches(
                                            reference,
                                            new AdvancementContext(
                                                    world,
                                                    entity instanceof EntityPlayer player
                                                            ? player
                                                            : null,
                                                    entity,
                                                    null,
                                                    entity.posX,
                                                    entity.posY,
                                                    entity.posZ));
                }
                default -> throw new IllegalArgumentException("Unknown selector option: " + key);
            }
            if (predicate != null) predicates.add(invert ? predicate.negate() : predicate);
        }
        final double ox = x, oy = y, oz = z;
        if (dx != null || dy != null || dz != null) {
            double a = dx == null ? 0 : dx, b = dy == null ? 0 : dy, c = dz == null ? 0 : dz;
            predicates.add(
                    entity ->
                            entity.boundingBox.maxX > ox + Math.min(0, a)
                                    && entity.boundingBox.minX < ox + Math.max(0, a) + 1
                                    && entity.boundingBox.maxY > oy + Math.min(0, b)
                                    && entity.boundingBox.minY < oy + Math.max(0, b) + 1
                                    && entity.boundingBox.maxZ > oz + Math.min(0, c)
                                    && entity.boundingBox.minZ < oz + Math.max(0, c) + 1);
        }
        for (var option : options)
            if (option.getKey().equals("distance")) {
                String range = option.getValue();
                predicates.add(
                        entity ->
                                AnimationArguments.range(
                                        range, Math.sqrt(distanceSquared(entity, ox, oy, oz))));
            }
        List<Entity> result = new ArrayList<>();
        List<Entity> candidates =
                type == 's'
                        ? source.context().entity() == null
                          ? List.of()
                          : List.of(source.context().entity())
                        : entities(source, local);
        for (Entity entity : candidates) {
            if (entity.isDead
                    || type != 'e'
                    && type != 's'
                    && type != 'n'
                    && !(entity instanceof EntityPlayer)) continue;
            if (predicates.stream().allMatch(predicate -> predicate.test(entity)))
                result.add(entity);
        }
        Comparator<Entity> nearest =
                Comparator.comparingDouble(entity -> distanceSquared(entity, ox, oy, oz));
        switch (sort) {
            case "nearest" -> result.sort(nearest);
            case "furthest" -> result.sort(nearest.reversed());
            case "random" -> Collections.shuffle(result, world.rand);
        }
        return List.copyOf(result.subList(0, Math.min(limit, result.size())));
    }

    private static List<Map.Entry<String, String>> compound(String value) {
        if (!value.startsWith("{") || !value.endsWith("}"))
            throw new IllegalArgumentException("Expected selector option compound");
        return AnimationArguments.options(value.substring(1, value.length() - 1));
    }

    private static List<Entity> entities(AnimationCommandSource source, boolean local) {
        List<Entity> result = new ArrayList<>();
        if (local || source.context().world().isRemote) {
            for (Object entity : source.context().world().loadedEntityList)
                result.add((Entity) entity);
        } else {
            for (World world : MinecraftServer.getServer().worldServers)
                if (world != null)
                    for (Object entity : world.loadedEntityList) result.add((Entity) entity);
        }
        return result;
    }

    private static double distanceSquared(Entity entity, double x, double y, double z) {
        return Math.pow(entity.posX - x, 2)
                + Math.pow(entity.posY - y, 2)
                + Math.pow(entity.posZ - z, 2);
    }

    private static boolean rotationRange(String range, double degrees) {
        int separator = range.indexOf("..");
        double value = wrap(degrees);
        if (separator < 0) return value == wrap(Double.parseDouble(range));
        String low = range.substring(0, separator), high = range.substring(separator + 2);
        double min = low.isEmpty() ? -180 : wrap(Double.parseDouble(low));
        double max = high.isEmpty() ? 180 : wrap(Double.parseDouble(high));
        return min > max ? value >= min || value <= max : value >= min && value <= max;
    }

    private static double wrap(double angle) {
        return (angle % 360 + 540) % 360 - 180;
    }

    public static String scoreName(Entity entity) {
        return entity instanceof EntityPlayer
                ? entity.getEntityName()
                : entity.getUniqueID().toString();
    }

    public static Integer score(World world, String holder, String objective) {
        var board = world.getScoreboard();
        var definition = board.getObjective(objective);
        if (definition == null) return null;
        Map<ScoreObjective, Score> scores =
                ((ScoreboardScoresAccessor) board).ric$getScores().get(holder);
        Score score = scores == null ? null : scores.get(definition);
        return score == null ? null : score.getScorePoints();
    }

    public static NBTTagCompound nbt(Entity entity) {
        NBTTagCompound data = new NBTTagCompound();
        entity.writeToNBT(data);
        if (entity instanceof EntityPlayer player && player.getHeldItemStack() != null)
            data.setTag("SelectedItem", player.getHeldItemStack().writeToNBT(new NBTTagCompound()));
        return data;
    }
}

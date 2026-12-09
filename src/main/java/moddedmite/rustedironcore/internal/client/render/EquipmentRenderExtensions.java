package moddedmite.rustedironcore.internal.client.render;

import huix.glacier.util.Identifier;
import moddedmite.rustedironcore.api.model.JsonModelRenderType;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchTextureResolver;
import moddedmite.rustedironcore.api.model.equipment.EquipmentModelDraw;
import moddedmite.rustedironcore.api.model.equipment.EquipmentGlint;
import moddedmite.rustedironcore.api.model.equipment.EquipmentRenderContext;
import moddedmite.rustedironcore.api.model.equipment.EquipmentRenderExtension;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Ordered optional appearance decorators; no third-party dependencies. */
public final class EquipmentRenderExtensions {

    private static final Map<Identifier, EquipmentRenderExtension> BY_ID = new LinkedHashMap<>();
    private static List<EquipmentRenderExtension> extensions = List.of();

    public static void register(Identifier id, EquipmentRenderExtension extension) {
        if (BY_ID.putIfAbsent(Objects.requireNonNull(id), Objects.requireNonNull(extension)) != null)
            throw new IllegalStateException("Equipment appearance extension already registered: " + id);
        extensions = List.copyOf(BY_ID.values());
    }

    public static void render(EquipmentRenderContext context, BlockbenchTextureResolver textures,
                              JsonModelRenderType material, int light, int color, EquipmentModelDraw draw) {
        render(0, context, textures, material, light, color, draw);
    }

    public static EquipmentGlint glint(EquipmentRenderContext context, EquipmentGlint glint) {
        for (EquipmentRenderExtension extension : extensions)
            glint = Objects.requireNonNull(extension.glint(context, glint), "Equipment glint selection");
        return glint;
    }

    private static void render(int index, EquipmentRenderContext context, BlockbenchTextureResolver textures,
                               JsonModelRenderType material, int light, int color, EquipmentModelDraw draw) {
        if (index == extensions.size()) {
            draw.draw(textures, material, light, color);
            return;
        }
        extensions.get(index).render(context, textures, material, light, color,
                (nextTextures, nextMaterial, nextLight, nextColor) ->
                        render(index + 1, context, nextTextures, nextMaterial, nextLight, nextColor, draw));
    }
}

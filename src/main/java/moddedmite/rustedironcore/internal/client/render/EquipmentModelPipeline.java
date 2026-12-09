package moddedmite.rustedironcore.internal.client.render;

import huix.glacier.util.Identifier;

import moddedmite.rustedironcore.api.model.BuiltInEntityRenderer;
import moddedmite.rustedironcore.api.model.JsonBlockModel;
import moddedmite.rustedironcore.api.model.JsonBlockModelManager;
import moddedmite.rustedironcore.api.model.JsonModelDisplayContext;
import moddedmite.rustedironcore.api.model.JsonModelRenderContext;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchAppearance;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchHumanoidModel;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchModel;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchModelRenderer;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchModels;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchPose;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchRenderContext;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchTextureResolver;
import moddedmite.rustedironcore.api.model.equipment.BlockbenchEquipmentModel;
import moddedmite.rustedironcore.api.model.equipment.EquipmentRenderContext;
import moddedmite.rustedironcore.api.model.equipment.EquipmentSlot;
import moddedmite.rustedironcore.api.model.equipment.EquipmentStackProvider;
import moddedmite.rustedironcore.api.model.equipment.HumanoidPart;
import moddedmite.rustedironcore.api.model.equipment.HumanoidPose;
import moddedmite.rustedironcore.api.model.equipment.EquipmentModelDraw;
import moddedmite.rustedironcore.api.model.equipment.EquipmentGlint;
import moddedmite.rustedironcore.mixin.accessor.OpenGlHelperAccessor;

import net.minecraft.EntityLivingBase;
import net.minecraft.Item;
import net.minecraft.ItemArmor;
import net.minecraft.ItemStack;
import net.minecraft.ModelBase;
import net.minecraft.ModelBiped;
import net.minecraft.ResourceManager;

import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/** Modern equipment layer lifecycle under the native living renderer's model-space matrix. */
public final class EquipmentModelPipeline {

    private static final Map<ItemArmor, Function<EquipmentRenderContext, List<BlockbenchEquipmentModel>>> ARMOR =
            new IdentityHashMap<>();
    private static final Map<Identifier, Attachment> ATTACHMENTS = new LinkedHashMap<>();
    private static final Map<BlockbenchEquipmentModel, LoadedModel> MODELS = new IdentityHashMap<>();
    private static final Set<Item> ITEMS = Collections.newSetFromMap(new IdentityHashMap<>());
    private static final EquipmentSlot[] ARMOR_ORDER = {
            EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.HEAD};

    private record Attachment(
            EquipmentStackProvider stacks,
            Function<EquipmentRenderContext, List<BlockbenchEquipmentModel>> layers) {}

    private record LoadedModel(
            BlockbenchModel model, BlockbenchTextureResolver textures, BlockbenchHumanoidModel rig) {}

    private record FoilGeometry(
            BlockbenchModel model, BlockbenchPose pose, Map<String, HumanoidPart> bindings) {}

    public static void registerArmor(
            ItemArmor item, Function<EquipmentRenderContext, List<BlockbenchEquipmentModel>> layers) {
        Objects.requireNonNull(item);
        Objects.requireNonNull(layers);
        if (ARMOR.putIfAbsent(item, layers) != null)
            throw new IllegalStateException("Equipment armor already registered: " + item.itemID);
    }

    public static void registerAttachment(
            Identifier id, EquipmentStackProvider stacks,
            Function<EquipmentRenderContext, List<BlockbenchEquipmentModel>> layers) {
        Objects.requireNonNull(id);
        Objects.requireNonNull(stacks);
        Objects.requireNonNull(layers);
        if (ATTACHMENTS.putIfAbsent(id, new Attachment(stacks, layers)) != null)
            throw new IllegalStateException("Equipment attachment already registered: " + id);
    }

    public static boolean replacesArmor(EntityLivingBase wearer, ModelBase model, int nativeType) {
        if (!(model instanceof ModelBiped)) return false;
        ItemStack stack = EquipmentSlot.armor(nativeType).getItem(wearer);
        return stack != null && stack.getItem() instanceof ItemArmor armor
                && armor.armorType == nativeType && ARMOR.containsKey(armor);
    }

    public static boolean hasEquipment(EntityLivingBase entity) {
        if (ARMOR.isEmpty() && ATTACHMENTS.isEmpty()) return false;
        for (EquipmentSlot slot : ARMOR_ORDER) {
            ItemStack stack = slot.getItem(entity);
            if (stack != null && stack.getItem() instanceof ItemArmor armor && ARMOR.containsKey(armor)) return true;
        }
        for (Attachment attachment : ATTACHMENTS.values())
            if (attachment.stacks.getItem(entity) != null) return true;
        return false;
    }

    public static void render(EntityLivingBase entity, ModelBase parent, float partialTick) {
        render(entity, parent, partialTick, null);
    }

    public static void render(EntityLivingBase entity, ModelBase parent, float partialTick, HumanoidPose finalPose) {
        if (!(parent instanceof ModelBiped humanoid) || ARMOR.isEmpty() && ATTACHMENTS.isEmpty()) return;
        HumanoidPose pose = finalPose == null ? HumanoidPose.fromModel(humanoid) : finalPose;
        int light = currentLight();
        // HumanoidArmorLayer.render order: chest, legs, feet, head.
        for (EquipmentSlot slot : ARMOR_ORDER) {
            ItemStack stack = slot.getItem(entity);
            if (stack == null || !(stack.getItem() instanceof ItemArmor armor)
                    || EquipmentSlot.armor(armor.armorType) != slot) continue;
            Function<EquipmentRenderContext, List<BlockbenchEquipmentModel>> layers = ARMOR.get(armor);
            if (layers == null) continue;
            EquipmentRenderContext context = new EquipmentRenderContext(
                    entity, stack, humanoid, slot, JsonModelDisplayContext.NONE, partialTick, light);
            drawLayers(layers.apply(context), context, pose);
        }
        for (Attachment attachment : ATTACHMENTS.values()) {
            ItemStack stack = attachment.stacks.getItem(entity);
            if (stack == null) continue;
            EquipmentRenderContext context = new EquipmentRenderContext(
                    entity, stack, humanoid, null, JsonModelDisplayContext.NONE, partialTick, light);
            drawLayers(attachment.layers.apply(context), context, pose);
        }
    }

    private static void drawLayers(List<BlockbenchEquipmentModel> layers, EquipmentRenderContext context, HumanoidPose finalPose) {
        Map<FoilGeometry, Runnable> foil = new LinkedHashMap<>();
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glPushMatrix();
        try {
            // HumanoidArmorLayer uses armorCutoutNoCull and NO_OVERLAY, independent of skin opacity.
            GL11.glDisable(GL11.GL_CULL_FACE);
            // Blockbench modded_entity Java export: [-x, 24-y, z], in model-space blocks.
            GL11.glTranslated(0, 1.5, 0);
            GL11.glScaled(-1, -1, 1);
            for (BlockbenchEquipmentModel definition : layers) {
                LoadedModel loaded = load(definition, true);
                BlockbenchPose sampled = definition.pose(loaded.model, context);
                BlockbenchPose pose = loaded.rig.pose(sampled, finalPose, context.slot());
                BlockbenchAppearance appearance = definition.appearance(loaded.model, context);
                Runnable geometry = () -> draw(definition, loaded, pose, appearance, context);
                geometry.run();
                if (definition.hasFoil(context))
                    foil.putIfAbsent(new FoilGeometry(loaded.model, sampled, definition.bindings()), geometry);
            }
            if (!foil.isEmpty()) GlintPipeline.render(true,
                    EquipmentRenderExtensions.glint(context, EquipmentGlint.ARMOR),
                    () -> foil.values().forEach(Runnable::run));
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    public static BuiltInEntityRenderer itemRenderer(BlockbenchEquipmentModel definition) {
        Objects.requireNonNull(definition);
        return new BuiltInEntityRenderer() {
            @Override
            public void render(ItemStack stack, JsonModelDisplayContext view) {
                render(null, stack, view);
            }

            @Override
            public void render(EntityLivingBase entity, ItemStack stack, JsonModelDisplayContext view) {
                EquipmentRenderContext context = new EquipmentRenderContext(
                        entity, stack, null, null, view, JsonModelRenderContext.partialTick(), currentLight());
                LoadedModel loaded = load(definition, false);
                BlockbenchPose pose = definition.pose(loaded.model, context);
                BlockbenchAppearance appearance = definition.appearance(loaded.model, context);
                Runnable geometry = () -> draw(definition, loaded, pose, appearance, context);
                geometry.run();
                if (definition.hasFoil(context)) GlintPipeline.render(false,
                        EquipmentRenderExtensions.glint(context, EquipmentGlint.ITEM), geometry);
            }
        };
    }

    public static void registerItem(Item item) {
        ITEMS.add(Objects.requireNonNull(item));
    }

    public static boolean skipLegacyItemPass(
            EntityLivingBase entity, ItemStack stack, JsonModelDisplayContext context, int pass) {
        return pass > 0 && ITEMS.contains(stack.getItem())
                && JsonBlockModelManager.INSTANCE.getItemModel(stack, entity, context)
                .map(JsonBlockModel::isBuiltInEntity).orElse(false);
    }

    private static void draw(
            BlockbenchEquipmentModel definition, LoadedModel loaded, BlockbenchPose pose,
            BlockbenchAppearance appearance, EquipmentRenderContext context) {
        EquipmentModelDraw draw = (textures, material, light, color) ->
                BlockbenchModelRenderer.render(loaded.model, pose, textures, material, light,
                        tint -> context.stack().getItem().getColorFromItemStack(context.stack(), tint), appearance,
                        BlockbenchRenderContext.DEFAULT, color);
        if (GlintPipeline.isRendering() || OutlinePipeline.isCapturing()) {
            draw.draw(loaded.textures, definition.material(context), context.packedLight(), definition.color(context));
        } else EquipmentRenderExtensions.render(context, loaded.textures, definition.material(context),
                context.packedLight(), definition.color(context), draw);
    }

    private static LoadedModel load(BlockbenchEquipmentModel definition, boolean wearable) {
        LoadedModel loaded = MODELS.get(definition);
        if (loaded == null || wearable && loaded.rig == null) {
            try {
                BlockbenchModel model = BlockbenchModels.INSTANCE.load(definition.resource());
                BlockbenchHumanoidModel rig = definition.bindings().isEmpty() ? null
                        : new BlockbenchHumanoidModel(model, definition.bindings());
                if (wearable && rig == null)
                    throw new IllegalArgumentException("Wearable equipment has no bone bindings: " + definition.resource());
                loaded = new LoadedModel(model, BlockbenchModels.INSTANCE.textures(model), rig);
                MODELS.put(definition, loaded);
            } catch (IOException exception) {
                throw new IllegalStateException("Cannot load equipment model " + definition.resource(), exception);
            }
        }
        return loaded;
    }

    private static int currentLight() {
        return (int) OpenGlHelperAccessor.ric$getBlockLight()
                | (int) OpenGlHelperAccessor.ric$getSkyLight() << 16;
    }

    public static void reload(ResourceManager resources) {
        MODELS.clear();
    }
}

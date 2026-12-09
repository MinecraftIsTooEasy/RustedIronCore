package moddedmite.rustedironcore.api.model.equipment;

import huix.glacier.util.Identifier;

import moddedmite.rustedironcore.api.model.JsonModelRegistry;
import moddedmite.rustedironcore.internal.client.render.EquipmentModelPipeline;
import moddedmite.rustedironcore.internal.client.render.EquipmentRenderExtensions;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.Item;
import net.minecraft.ItemArmor;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * Client setup API for BB armor, held items and addon-owned body attachments. Register after the
 * owning items exist, before rendering; registrations survive resource reload. Resource/rig caches
 * are rebuilt automatically. No server registration, gameplay slot or inventory synchronization
 * is created by this API. Other-mod armor models keep their native path unless explicitly bound.
 * All arguments and list entries must be non-null; selectors must be pure render-thread queries.
 */
@Environment(EnvType.CLIENT)
public final class EquipmentModels {

    /**
     * Registers a shared appearance adapter during client initialization. Registrations survive
     * resource reload; the adapter must query current resources and keep entity state render-local.
     * Base-layer decorators and pure glint selectors share this registration and its ordering.
     * Optional integrations must register only when their dependencies are available.
     * @param id unique namespaced extension ID; non-null
     * @param extension texture/material decorator; non-null, render-thread calls only
     * @throws IllegalStateException if the extension ID is already registered
     */
    public static void registerRenderExtension(Identifier id, EquipmentRenderExtension extension) {
        EquipmentRenderExtensions.register(id, extension);
    }

    /**
     * Replaces one armor item's worn geometry. Slot masks follow HumanoidArmorLayer; armorType
     * must match its actual slot. The item model in inventory/hands is registered independently.
     * @param item owning armor item
     * @param model wearable definition with explicit humanoid bindings
     * @throws IllegalArgumentException if this definition has no humanoid bindings
     * @throws IllegalStateException if the item is already registered
     */
    public static void registerArmor(ItemArmor item, BlockbenchEquipmentModel model) {
        Objects.requireNonNull(model);
        if (model.bindings().isEmpty()) throw new IllegalArgumentException("Armor geometry requires bone bindings");
        registerArmor(item, context -> List.of(model));
    }

    /**
     * Selects ordered base/dye/overlay/trim geometry for an armor stack. Each layer defines its
     * color/material/appearance; foil-enabled geometry receives entity glint after all base layers.
     * Repeated references to the same model/pose/bindings share that glint submission.
     * An empty list suppresses this armor's geometry. MITE has no native trim component; addons
     * resolve their own synchronized trim/NBT into these layers rather than inventing vanilla data.
     * @param item owning armor item
     * @param layers pure selector; called once for each selected armor piece per rendered entity
     * @throws IllegalStateException if the item is already registered
     */
    public static void registerArmor(
            ItemArmor item, Function<EquipmentRenderContext, List<BlockbenchEquipmentModel>> layers) {
        EquipmentModelPipeline.registerArmor(item, layers);
    }

    /**
     * Adds a third-person body layer, for example a backpack or an accessory. It follows native
     * joints even when the skin is invisible, as Java equipment layers do. First-person worn body
     * geometry is absent, matching Java 1.21.1; held item views use registerItem instead.
     * @param id unique namespaced layer ID
     * @param stacks reads current synchronized addon slot; null return skips this layer
     * @param layers ordered model selector; context.slot is null
     * @throws IllegalStateException if the ID is already registered
     */
    public static void registerAttachment(
            Identifier id, EquipmentStackProvider stacks,
            Function<EquipmentRenderContext, List<BlockbenchEquipmentModel>> layers) {
        EquipmentModelPipeline.registerAttachment(id, stacks, layers);
    }

    /**
     * Registers a BB custom item renderer under the existing Java JSON display pipeline. Call in
     * IJsonModelListener.onJsonModelRegister, using a JSON model with parent builtin/entity and the
     * original display transforms. Handles GUI/ground/fixed/head and both first/third-person hand
     * contexts, light and item glint. Worn armor/attachments are independent registrations.
     * @param registry current JSON registration event
     * @param item owning item
     * @param displayModel Java JSON ID relative to models/, without extension
     * @param model item geometry definition (bindings are not applied to item views)
     */
    public static void registerItem(
            JsonModelRegistry registry, Item item, Identifier displayModel, BlockbenchEquipmentModel model) {
        registry.registerItemModel(item, displayModel);
        registry.registerBuiltInRenderer(item, EquipmentModelPipeline.itemRenderer(model));
        EquipmentModelPipeline.registerItem(item);
    }
}

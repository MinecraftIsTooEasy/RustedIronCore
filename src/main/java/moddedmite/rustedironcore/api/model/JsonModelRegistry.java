package moddedmite.rustedironcore.api.model;

import huix.glacier.util.Identifier;
import net.minecraft.Block;
import net.minecraft.Item;

import java.util.Collection;

/**
 * Client model bindings supplied to {@code IJsonModelListener.onJsonModelRegister} before stitching.
 * Register only blocks/items owned by the addon. World models and item models are independent
 * bindings. Model IDs are relative to {@code models/}, blockstate IDs to {@code blockstates/};
 * prefer explicit paths such as {@code example:block/device} without a file extension.
 * Metadata overloads bind one legacy subtype; the owning block/item's ordinary binding remains
 * available for other subtypes. See {@code docs/en/rendering/json-models.md} for resource layout and examples.
 */
public interface JsonModelRegistry {

    /**
     * Replaces an owner's model texture dependencies without claiming any block or item renderer.
     */
    void registerAuxiliaryModels(String owner, Collection<Identifier> modelIds);

    void registerBlockModel(Block block, String modelId);

    void registerBlockModel(Block block, Identifier modelId);

    void registerBlockModel(Block block, int metadata, String modelId);

    void registerBlockModel(Block block, int metadata, Identifier modelId);

    void registerBlockState(Block block, String blockStateId);

    void registerBlockState(Block block, Identifier blockStateId);

    void registerBlockState(Block block, int metadata, String blockStateId);

    void registerBlockState(Block block, int metadata, Identifier blockStateId);

    /**
     * Supplies authoritative world/metadata properties for variants and multipart selection.
     */
    void registerBlockStateProperties(Block block, JsonBlockStatePropertyResolver resolver);

    void registerItemModel(Item item, String modelId);

    void registerItemModel(Item item, Identifier modelId);

    void registerItemModel(Block block, String modelId);

    void registerItemModel(Block block, Identifier modelId);

    void registerItemModel(Item item, int metadata, String modelId);

    void registerItemModel(Item item, int metadata, Identifier modelId);

    void registerItemModel(Block block, int metadata, String modelId);

    void registerItemModel(Block block, int metadata, Identifier modelId);

    void registerItemModelPredicate(Item item, String property, JsonItemModelPredicate predicate);

    void registerItemModelPredicate(Item item, Identifier property, JsonItemModelPredicate predicate);

    void registerItemModelPredicate(Block block, String property, JsonItemModelPredicate predicate);

    void registerItemModelPredicate(Block block, Identifier property, JsonItemModelPredicate predicate);

    /**
     * Replaces one owner's explicit legacy-item bindings to modern {@code items/*.json} definitions.
     */
    void registerItemDefinitions(String owner, Collection<JsonItemDefinitionBinding> bindings);

    /**
     * Binds a client callback for a model declaring {@code parent: builtin/entity}.
     */
    void registerBuiltInRenderer(Item item, BuiltInEntityRenderer renderer);

    void registerBuiltInRenderer(Item item, int metadata, BuiltInEntityRenderer renderer);

    void registerBuiltInRenderer(Block block, BuiltInEntityRenderer renderer);
}

package moddedmite.rustedironcore.internal.event;

import moddedmite.rustedironcore.api.event.events.CraftingRecipeRegisterEvent;
import moddedmite.rustedironcore.mixin.accessor.CraftingManagerAccessor;
import net.minecraft.CraftingManager;
import net.minecraft.IRecipe;
import net.minecraft.Item;
import net.minecraft.ItemStack;
import net.minecraft.RecipeSorter;
import net.minecraft.ShapedRecipes;
import net.minecraft.ShapelessRecipes;
import net.xiaoyu233.fml.api.item.recipe.RecipesArgs;
import net.xiaoyu233.fml.reload.event.RecipeModifyEvent;
import net.xiaoyu233.fml.reload.event.RecipeRegistryEvent;
import net.xiaoyu233.fml.reload.event.recipe.RecipeModifier;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

public class BootstrapRecipes {

    public static void dispatchRicRecipes(CraftingManager manager, CraftingRecipeRegisterEvent event,
                                          List<Consumer<CraftingRecipeRegisterEvent>> listeners) {
        List<IRecipe> before = new ArrayList<>(manager.getRecipeList());
        listeners.forEach(listener -> listener.accept(event));
        before.stream().filter(recipe -> !manager.getRecipeList().contains(recipe)).forEach(BootstrapRecipes::unlinkRecipe);
    }

    public static void applyRicRecipes(CraftingManager manager, CraftingRecipeRegisterEvent event) {
        for (CraftingRecipeRegisterEvent.RecipeArgs args : event.getShaped()) {
            args.modifyShapedRecipe(manager.addRecipe(args.result, args.include_in_lowest_crafting_difficulty_determination, args.inputs));
        }
        for (CraftingRecipeRegisterEvent.RecipeArgs args : event.getShapeless()) {
            args.modifyShapelessRecipe(manager.addShapelessRecipe(args.result, args.include_in_lowest_crafting_difficulty_determination, args.inputs));
        }
        finish(manager);
    }

    public static void applyRecipes(CraftingManager manager, RecipeRegistryEvent event) {
        for (RecipesArgs args : event.getShapedRecipes()) {
            ShapedRecipes recipe = manager.addRecipe(args.result, args.include_in_lowest_crafting_difficulty_determination, args.inputs);
            args.getDifficulty().ifPresent(recipe::setDifficulty);
            if (args.isExtendsNBT()) recipe.func_92100_c();
        }
        for (RecipesArgs args : event.getShapelessRecipe()) {
            ShapelessRecipes recipe = manager.addShapelessRecipe(args.result, args.include_in_lowest_crafting_difficulty_determination, args.inputs);
            args.getDifficulty().ifPresent(recipe::setDifficulty);
            if (args.isExtendsNBT()) recipe.propagateTagCompound();
        }
        if (!event.getShapedRecipes().isEmpty() || !event.getShapelessRecipe().isEmpty()) finish(manager);
    }

    public static void applyModifiers(CraftingManager manager, RecipeModifyEvent event) {
        Set<RecipeModifier> replacements = new LinkedHashSet<>();
        List<IRecipe> recipes = manager.getRecipeList();
        for (Iterator<IRecipe> iterator = recipes.iterator(); iterator.hasNext();) {
            IRecipe recipe = iterator.next();
            ItemStack output = recipe.getRecipeOutput();
            if (output == null) continue;
            RecipeModifier modifier = event.getModifiers().get(new RecipeModifyEvent.ItemInfo(output.getItem(), output.stackSize, output.getItemSubtype()));
            if (modifier != null) {
                iterator.remove();
                unlinkRecipe(recipe);
                replacements.add(modifier);
            }
        }
        for (RecipeModifier modifier : replacements) {
            switch (modifier.getType()) {
                case SHAPED -> {
                    ShapedRecipes recipe = manager.addRecipe(modifier.getOutput(), modifier.isIncludeInLowestCraftingDifficultyDetermination(), modifier.toObjArgs());
                    modifier.getCraftingDifficulty().ifPresent(recipe::setDifficulty);
                }
                case SHAPELESS -> {
                    ShapelessRecipes recipe = manager.addShapelessRecipe(modifier.getOutput(), modifier.isIncludeInLowestCraftingDifficultyDetermination(), modifier.toObjArgs());
                    modifier.getCraftingDifficulty().ifPresent(recipe::setDifficulty);
                }
                case REMOVE -> {}
            }
        }
        if (!replacements.isEmpty()) finish(manager);
    }

    private static void unlinkRecipe(IRecipe recipe) {
        if (recipe.getRecipeOutput() == null) return;
        Item item = recipe.getRecipeOutput().getItem();
        for (int index = 0; index < item.num_recipes; index++) {
            if (item.recipes[index] == recipe) {
                int remaining = item.num_recipes - index - 1;
                System.arraycopy(item.recipes, index + 1, item.recipes, index, remaining);
                item.recipes[--item.num_recipes] = null;
                return;
            }
        }
    }

    public static void finish(CraftingManager manager) {
        List<IRecipe> recipes = manager.getRecipeList();
        recipes.sort(new RecipeSorter(manager));
        for (Item item : Item.itemsList) {
            if (item == null) continue;
            for (int subtype = 0; subtype < Math.max(1, item.getNumSubtypes()); subtype++) {
                ((CraftingManagerAccessor) manager).ric$checkRecipe(item, subtype);
            }
        }
    }
}

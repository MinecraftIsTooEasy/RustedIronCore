package moddedmite.rustedironcore.mixin.accessor;

import net.minecraft.CraftingManager;
import net.minecraft.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(CraftingManager.class)
public interface CraftingManagerAccessor {

    @Invoker("checkRecipe")
    void ric$checkRecipe(Item item, int subtype);
}

package moddedmite.rustedironcore.mixin.accessor;

import net.minecraft.Enchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Enchantment.class)
public interface EnchantmentAccessor {

    @Mutable
    @Accessor("enchantmentsBookList")
    static void ric$setEnchantmentsBookList(Enchantment[] enchantments) {
        throw new AssertionError();
    }
}

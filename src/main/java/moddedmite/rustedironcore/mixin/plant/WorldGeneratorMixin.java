package moddedmite.rustedironcore.mixin.plant;

import moddedmite.rustedironcore.api.event.Handlers;
import moddedmite.rustedironcore.internal.plant.NativeSoilHooks;
import net.minecraft.World;
import net.minecraft.WorldGenBigTree;
import net.minecraft.WorldGenForest;
import net.minecraft.WorldGenHugeTrees;
import net.minecraft.WorldGenTaiga2;
import net.minecraft.WorldGenTrees;
import net.minecraft.WorldGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldGenerator.class)
public abstract class WorldGeneratorMixin {

    @Inject(method = "setBlockAndMetadata", at = @At("HEAD"), cancellable = true)
    private void preserveTreeSoil(World world, int x, int y, int z, int id, int metadata, CallbackInfo ci) {
        if (!NativeSoilHooks.preserveTreeSoil(world, x, y, z, id)) return;
        WorldGenerator generator = (WorldGenerator) (Object) this;
        if (generator instanceof WorldGenTrees || generator instanceof WorldGenForest
                || generator instanceof WorldGenBigTree || generator instanceof WorldGenHugeTrees
                || generator instanceof WorldGenTaiga2 || Handlers.Plant.isRegisteredTreeGenerator(generator)) {
            ci.cancel();
        }
    }
}

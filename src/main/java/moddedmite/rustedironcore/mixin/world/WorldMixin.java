package moddedmite.rustedironcore.mixin.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import moddedmite.rustedironcore.internal.multiblock.MultiblockTrackerImpl;
import net.minecraft.Chunk;
import net.minecraft.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(World.class)
public abstract class WorldMixin {

    @Shadow
    public boolean isRemote;

    @WrapOperation(
            method = "setBlock(IIIIII)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/Chunk;setBlockIDWithMetadata(IIIIII)Z")
    )
    private boolean ric$trackSetBlock(
            Chunk chunk,
            int localX,
            int y,
            int localZ,
            int newBlockId,
            int newMeta,
            int oldBlockId,
            Operation<Boolean> original
    ) {
        World self = (World) (Object) this;
        boolean shouldTrack = !this.isRemote && MultiblockTrackerImpl.hasTracked(self);
        int oldMeta = shouldTrack ? chunk.getBlockMetadata(localX, y, localZ) : -1;
        boolean changed = original.call(chunk, localX, y, localZ, newBlockId, newMeta, oldBlockId);
        if (changed && shouldTrack) {
            int wx = (chunk.xPosition << 4) | (localX & 15);
            int wz = (chunk.zPosition << 4) | (localZ & 15);
            MultiblockTrackerImpl.onBlockChanged(self, wx, y, wz, oldBlockId, oldMeta, newBlockId, newMeta);
        }
        return changed;
    }

    @WrapOperation(
            method = "setBlockMetadataWithNotify(IIIII)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/Chunk;setBlockMetadata(IIII)Z")
    )
    private boolean ric$trackSetBlockMetadata(
            Chunk chunk,
            int localX,
            int y,
            int localZ,
            int newMeta,
            Operation<Boolean> original
    ) {
        World self = (World) (Object) this;
        boolean shouldTrack = !this.isRemote && MultiblockTrackerImpl.hasTracked(self);
        int oldMeta = shouldTrack ? chunk.getBlockMetadata(localX, y, localZ) : -1;
        boolean changed = original.call(chunk, localX, y, localZ, newMeta);
        if (changed && shouldTrack) {
            int blockId = chunk.getBlockID(localX, y, localZ);
            int wx = (chunk.xPosition << 4) | (localX & 15);
            int wz = (chunk.zPosition << 4) | (localZ & 15);
            MultiblockTrackerImpl.onBlockChanged(self, wx, y, wz, blockId, oldMeta, blockId, newMeta);
        }
        return changed;
    }
}

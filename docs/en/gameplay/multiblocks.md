# Multiblock patterns and tracking

[Simplified Chinese](../../zh-CN/gameplay/multiblocks.md) | [Documentation index](../README.md)

`api.multiblock` supplies matching and event-driven spatial tracking. It does not supply a machine controller, recipe, inventory, or energy network. Register definitions during common setup; validate/register/update/unregister world structures on the logical server game thread.

## Define a pattern

Save as `MachinePattern.java`. Call `register(casing, controller)` once after those blocks exist, retaining the returned pattern:

```java
import moddedmite.rustedironcore.api.multiblock.BlockMatcher;
import moddedmite.rustedironcore.api.multiblock.MultiblockPattern;
import moddedmite.rustedironcore.api.multiblock.Multiblocks;
import net.minecraft.Block;
import net.minecraft.ResourceLocation;

public final class MachinePattern {

    public static MultiblockPattern register(Block casing, Block controller) {
        return Multiblocks.registerPattern(new ResourceLocation("example", "machine"),
                MultiblockPattern.builder()
                        .layer("SSS", "SCS", "SSS")
                        .where('S', BlockMatcher.block(casing))
                        .where('C', BlockMatcher.block(controller))
                        .anchor('C')
                        .build());
    }
}
```

`layer` calls run bottom-to-top (+Y); rows run north-to-south (+Z); characters run west-to-east (+X), before rotation/mirroring. All rows/layers need consistent dimensions. An explicit anchor must occur exactly once in a fixed layer and maps to the world origin passed to matching. Without one, the origin is the pattern's local origin.

Unmapped spaces are wildcards that are skipped and **not tracked**. Map a space explicitly with `BlockMatcher.air()` when the empty cell must remain empty and changes there must invalidate the structure. `BlockMatcher.any()` also tracks a mapped cell. Undefined non-space symbols, invalid repeats, ambiguous anchors, or inconsistent dimensions fail during building.

`repeatableLayer(min,max,rows...)` supports vertical repetitions; anchors cannot occur inside repeatable groups. `preferMaxRepeats` selects search preference. Matchers support block IDs/instances, metadata, TileEntity types, combinators, custom predicates, and `onMatch` collection. `MatchContext` collects values/counts/positions; `whereContext` validates whole-structure requirements. Matching explores alternatives: callbacks must collect context, not change the world or consume inventory.

## Match and track

`matchHorizontal` tries horizontal rotations, `matchHorizontalMirrored` includes mirrors, and explicit `StructureTransform` / facing overloads select orientations. `BlockView` allows controlled queries; matching requires available cells and must not be used to force-load chunks.

Save as `MachineTracking.java`. Call `track` after the controller's world is available, retaining the non-null handle. Null means validation failed:

```java
import moddedmite.rustedironcore.api.multiblock.MultiblockHandle;
import moddedmite.rustedironcore.api.multiblock.MultiblockListener;
import moddedmite.rustedironcore.api.multiblock.MultiblockMatch;
import moddedmite.rustedironcore.api.multiblock.MultiblockPattern;
import moddedmite.rustedironcore.api.multiblock.MultiblockTracker;
import net.minecraft.TileEntity;
import net.minecraft.World;

public final class MachineTracking {

    public static MultiblockHandle<TileEntity> track(
            World world, TileEntity owner, MultiblockPattern pattern, MultiblockListener listener) {
        MultiblockMatch match = pattern.matchHorizontal(world, owner.xCoord, owner.yCoord, owner.zCoord);
        if (!match.isSuccess()) return null;
        return MultiblockTracker.register(world, owner, match, listener);
    }
}
```

Inspect `match.failure()` only on failure, and successful `positions`, bounds, transform, and `context` only after checking `isSuccess`. `MultiblockTracker.register` rejects a failed match. A successful match describes tracked cells; it does not turn blocks into a formed machine automatically.

## Lifecycle and callbacks

| Entry | Contract |
| --- | --- |
| `onBlockChanged` | Immediate server callback for a tracked cell's ID/metadata change. |
| `onDirty` | End-of-server-tick callback with deduplicated changed cells. Revalidate expensive structures here. |
| `onChunkUnloaded` / `onChunkLoaded` | Notify overlapping chunk lifecycle; the owner decides validity and activity. |
| `onUnregistered` | Handle removal notification. |
| `handle.updatePositions` | Replace footprint after successful revalidation; keeps owner/handle ID. |
| `handle.unregister` | Idempotent removal; call when the controller is permanently removed. |

On controller chunk unload, release registrations that retain its instance and revalidate/re-register when loaded. Registration is not persistent NBT or automatic controller restoration. Avoid retaining obsolete TileEntities through handles. Native block/meta changes and chunk/server hooks feed the tracker; changes only inside TileEntity NBT require the owner to request its own revalidation.

`findAt`, `findInChunk`, `getAll`, and `count` inspect active tracked structures. A handle's world may be null after its lifetime ends; check `isRegistered`. `clear(world)` clears the world index and is normally reserved for lifecycle management, not routine removal of one machine.

## Persistence and debugging

`Multiblocks.writePos/readPos`, `writeTransform/readTransform`, and `writeMatchSummary` serialize helper data. A summary does not reconstruct machine inventory, owner, listener, or tracker handle. Store the information your controller needs, then revalidate the world on load. Named pattern IDs are unique; duplicate registration fails.

`/ricmultiblock` exposes server debug inspection; see command usage for available operations. It does not replace validation or lifecycle handling in your machine.

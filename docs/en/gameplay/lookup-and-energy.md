# Capability lookup and RustedEnergy

[Simplified Chinese](../../zh-CN/gameplay/lookup-and-energy.md) | [Documentation index](../README.md)

## Capability lookup

`BlockApiLookup<A,C>` and `ItemApiLookup<A,C>` are independent of `Handlers`. Call `get(id, apiClass, contextClass)` during common setup to obtain a shared lookup. Reusing the ID with different API/context classes fails; use your namespace for custom capabilities.

| Lookup | Registration / query |
| --- | --- |
| Blocks | `registerForBlocks`, `registerForBlockEntity` / `registerForBlockEntities`, `registerSelf`, `registerFallback`; query `find(world,x,y,z,context)`. |
| Items | `registerForItems`, `registerSelf`, `registerFallback`; query `find(stack,context)`. |

Block providers are tried before exact-runtime-class TileEntity providers, then fallbacks; item providers precede fallbacks. A provider returns null to decline. TileEntity providers are registered by exact runtime class, not automatically for subclasses. `registerSelf` requires registered objects/classes to implement the API. `Void.class` with null is suitable for no context; sided queries commonly use `EnumFace`.

The world-coordinate block query returns null for null worlds, invalid Y, or unloaded positions. Item queries return null for absent/empty stacks. The prefetched block overload expects callers to supply appropriate world/block/metadata/TileEntity values. Registration does not synchronize capabilities or load chunks. Providers must not force unrelated world changes just to query an API; use the game thread for world/stack operations. Keep returned views tied to their actual storage lifetime.

## RustedEnergy (RE) - WIP

RE is under active development; API details and behavior may change. `RustedEnergyStorage` uses nonnegative 32-bit integer amounts, capacities up to `Integer.MAX_VALUE`, and `receiveEnergy` / `extractEnergy` returning the amount transferred. `simulate=true` must leave storage unchanged. Nonpositive requests return zero in the bundled implementations.

`RustedEnergy.SIDED` and `.ITEM` are shared standard lookups. Built-in fallbacks recognize `RustedEnergyProvider`, TileEntities implementing storage, and `RustedEnergyItem`. Otherwise register providers during common initialization. Save as `ExampleEnergy.java`; call `registerBattery` once after the item exists. `transfer()` is a standalone transfer example:

```java
import moddedmite.rustedironcore.api.energy.ItemStackRustedEnergyStorage;
import moddedmite.rustedironcore.api.energy.RustedEnergy;
import moddedmite.rustedironcore.api.energy.SimpleRustedEnergyStorage;
import net.minecraft.Item;

public final class ExampleEnergy {

    public static void registerBattery(Item battery) {
        RustedEnergy.ITEM.registerForItems(
                (stack, context) -> new ItemStackRustedEnergyStorage(stack, 10000, 100), battery);
    }

    public static int transfer() {
        SimpleRustedEnergyStorage source = new SimpleRustedEnergyStorage(10000, 100, 100, 500);
        SimpleRustedEnergyStorage target = new SimpleRustedEnergyStorage(10000, 100);
        return RustedEnergy.move(source, target, 100);
    }
}
```

`SimpleRustedEnergyStorage` clamps capacity/rates/initial values, supports change callbacks, and exposes insert-only/extract-only/read-only views. `writeToNBT/readFromNBT` save/load energy under `ric_re` by default; the owning machine still invokes those methods from its NBT lifecycle and marks itself dirty when changes occur. Internal receive/extract helpers bypass external transfer limits for machine-owned generation/consumption.

`ItemStackRustedEnergyStorage` stores energy in the actual stack's NBT. Recreate wrappers for the current stack instead of caching a wrapper after inventory replacement. The provider does not create machine ticks or item synchronization.

Run mutations and neighbor transfer on the logical server; do not transfer again on the client. `move`, `pushToSide`, and `pushToNeighbors` are explicit calls, not an automatic energy network. Their simulation/commit flow assumes storage obeys its contract; it is not a transaction rollback system for arbitrary providers.

## Container synchronization and presentation

The server container owns a `RustedEnergySyncTracker`: add storages/values with matching slot IDs and call `detectAndSendChanges(container,crafters)` from its native change-detection lifecycle. Client containers implement `RustedEnergyContainerSync` to receive the synchronized 32-bit energy/capacity values. Use the same slots on both sides; this is separate from persistent NBT and does not replace window registration. New listeners receive their initial values through the tracker.

Energy item providers can expose Tooltip/GUI bar behavior through `RustedEnergyItem`; format helpers and `getComparatorOutput` are available. RIC does not decide machine recipes, power generation, wiring, or conversion to another mod's energy unit.

package moddedmite.rustedironcore.internal.client.render;

import net.minecraft.WorldRenderer;

public interface TerrainRenderAccess {

    WorldRenderer[] ric$getSortedSections();

    boolean ric$isOcclusionEnabled();
}

package moddedmite.rustedironcore.api.model.blockbench;

/**
 * Per-instance appearance; evaluated geometry and shared project definitions remain immutable.
 */
public interface BlockbenchAppearance {

    BlockbenchAppearance DEFAULT = new BlockbenchAppearance() {
    };

    default boolean isVisible(BlockbenchNode node) {
        return true;
    }

    default BlockbenchTexture texture(BlockbenchNode node, BlockbenchTexture original) {
        return original;
    }

    default int packedLight(BlockbenchNode node, int worldLight) {
        return worldLight;
    }

    default String billboard(BlockbenchNode node) {
        return "fixed";
    }

    default boolean isGlowing(BlockbenchNode node) {
        return false;
    }

    default int glowColor(BlockbenchNode node) {
        return 0xFFFFFF;
    }

    default boolean isEnchanted(BlockbenchNode node) {
        return false;
    }

    default float shadowRadius(BlockbenchNode node) {
        return 0;
    }

    default float shadowStrength(BlockbenchNode node) {
        return 1;
    }

    default String shadowOwner(BlockbenchNode node) {
        return node.id();
    }
}

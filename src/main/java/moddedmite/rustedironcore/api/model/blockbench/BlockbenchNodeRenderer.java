package moddedmite.rustedironcore.api.model.blockbench;

/**
 * Extends rendering for a plugin-owned node type such as item_display or text_display.
 */
@FunctionalInterface
public interface BlockbenchNodeRenderer {

    void render(BlockbenchModel model, BlockbenchNode node, BlockbenchPose pose);
}

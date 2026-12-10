/**
 * Blockbench project parsing, pose evaluation, per-instance playback and client rendering.
 *
 * <p>Project and pose coordinates use Blockbench pixels. Baked primitive positions use blocks
 * (16 pixels per block); animation deltas and timestamps use seconds, not game ticks.
 * Model definitions may be shared, but each host owns its player/controller, expression variables
 * and effects. Mutable playback objects are not thread-safe.
 *
 * <p>{@link moddedmite.rustedironcore.api.model.blockbench.BlockbenchModelLoader} and pose
 * evaluation do not require OpenGL. Resource loading through
 * {@link moddedmite.rustedironcore.api.model.blockbench.BlockbenchModels} and drawing through
 * {@link moddedmite.rustedironcore.api.model.blockbench.BlockbenchModelRenderer} are client-only.
 * Close host-owned playback/effects on removal and recreate resource-backed instances after a
 * resource reload. See {@code docs/en/rendering/blockbench-models.md} for registration and lifecycle examples.
 */
package moddedmite.rustedironcore.api.model.blockbench;

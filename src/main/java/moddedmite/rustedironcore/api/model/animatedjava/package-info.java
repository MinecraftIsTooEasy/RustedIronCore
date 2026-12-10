/**
 * Animated Java Blueprint definitions and host-owned Rig instances.
 *
 * <p>A blueprint is shared project data; each entity or block entity needs its own
 * {@link moddedmite.rustedironcore.api.model.animatedjava.AnimatedJavaRig}. The host supplies world
 * context, persistence and animation synchronization. Server-side lifecycle work creates and
 * moves locator/interaction entities and executes supported commands; client-side rendering uses
 * the rig as a Blockbench appearance provider.
 *
 * <p>Advance each instance once per game tick in seconds. Save before detaching an unloaded host;
 * close a permanently removed host to remove its owned node entities. Loading a blueprint does
 * not install the editor plugin, generate a datapack or add arbitrary modern Minecraft commands.
 * See {@code docs/en/rendering/blockbench-models.md} for the supported integration contract.
 */
package moddedmite.rustedironcore.api.model.animatedjava;

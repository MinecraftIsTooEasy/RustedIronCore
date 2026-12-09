package moddedmite.rustedironcore.api.model.blockbench;

/**
 * Opts a native {@code TileEntitySpecialRenderer} into shared world Blockbench buffers.
 * Implement this on the registered renderer, then submit geometry through
 * {@link BlockbenchModelRenderer#renderBlock}. RIC owns the batch lifecycle; no registration
 * beyond the normal native block entity renderer registration is required.
 *
 * <p>Client render thread only. The renderer must not issue raw GL/Tessellator operations,
 * change scene matrices, or call another renderer directly. Positions are the camera-relative
 * coordinates supplied by the native callback. Consecutive compatible draws share a buffer;
 * another renderer, texture/material/topology boundary, or end of the world pass flushes it.
 * Geometry is consumed during submission, so poses may be changed after the call returns.
 *
 * <p>Only ordinary fixed cube/mesh geometry with opaque/cutout materials is batched.
 * Other model features and calls outside the native world block entity loop render immediately.
 * Item and carried-block renderers therefore retain their caller's scene transforms.
 */
public interface BatchedBlockEntityRenderer {

}

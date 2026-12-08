package moddedmite.rustedironcore.api.model;

/**
 * World queries consumed by the vanilla model-face AO algorithm.
 */
interface AmbientOcclusionAccess {

    int getLightColor(int x, int y, int z);

    float getShadeBrightness(int x, int y, int z);

    boolean isViewBlocking(int x, int y, int z);

    boolean isSolidRender(int x, int y, int z);

    boolean isCollisionShapeFullBlock(int x, int y, int z);
}

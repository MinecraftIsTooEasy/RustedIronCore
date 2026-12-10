package moddedmite.rustedironcore.api.model;

/** All model-state inputs that alter an element face's baked positions or normalized UVs. */
record JsonQuadKey(JsonModelDirection direction, int x, int y, boolean uvLock, int textureWidth, int textureHeight) {

}

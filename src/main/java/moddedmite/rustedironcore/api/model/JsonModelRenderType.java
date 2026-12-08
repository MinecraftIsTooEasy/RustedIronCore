package moddedmite.rustedironcore.api.model;

import huix.glacier.util.Identifier;

/**
 * NeoForge's built-in named render types, including their distinct terrain and item contracts.
 */
public enum JsonModelRenderType {

    SOLID("solid", 0, false),
    CUTOUT("cutout", 0, false),
    CUTOUT_MIPPED("cutout_mipped", 0, false),
    CUTOUT_MIPPED_ALL("cutout_mipped_all", 0, false),
    TRANSLUCENT("translucent", 1, true),
    TRIPWIRE("tripwire", 1, true);

    private final String name;
    private final int terrainPass;
    private final boolean translucent;

    JsonModelRenderType(String name, int terrainPass, boolean translucent) {
        this.name = name;
        this.terrainPass = terrainPass;
        this.translucent = translucent;
    }

    /**
     * Resolves a built-in render type, with optional {@code minecraft:} prefix; unknown names throw.
     */
    public static JsonModelRenderType getByName(String name) {
        Identifier id = new Identifier(name);
        if ("minecraft".equals(id.getNamespace())) {
            for (JsonModelRenderType type : values()) {
                if (type.name.equals(id.getPath())) return type;
            }
        }
        throw new IllegalArgumentException("Unsupported JSON model render_type: " + name);
    }

    /**
     * Legacy pass group: zero for opaque/cutout geometry and one for transparent layers.
     */
    public int getTerrainPass() {
        return this.terrainPass;
    }

    public boolean isTranslucent() {
        return this.translucent;
    }

    /**
     * Selects the chunk mesh layer; both cutout-mipped variants share one terrain layer.
     */
    public TerrainRenderLayer getTerrainLayer() {
        return switch (this) {
            case SOLID -> TerrainRenderLayer.SOLID;
            case CUTOUT -> TerrainRenderLayer.CUTOUT;
            case CUTOUT_MIPPED, CUTOUT_MIPPED_ALL -> TerrainRenderLayer.CUTOUT_MIPPED;
            case TRANSLUCENT -> TerrainRenderLayer.TRANSLUCENT;
            case TRIPWIRE -> TerrainRenderLayer.TRIPWIRE;
        };
    }

    /**
     * Only {@code cutout_mipped_all} also requests mipmap sampling for item rendering.
     */
    public boolean isItemMipmapped() {
        return this == CUTOUT_MIPPED_ALL;
    }
}

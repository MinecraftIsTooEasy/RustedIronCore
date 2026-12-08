package moddedmite.rustedironcore.api.model;

final class JsonModelLighting {

    /**
     * A model's emission is a lightmap floor, not a world light source.
     */
    static int lightCoordsWithEmission(int light, int emission) {
        if (emission == 0) return light;
        int minimum = emission << 4;
        int block = Math.max(light & 0xFFFF, minimum);
        int sky = Math.max((light >>> 16) & 0xFFFF, minimum);
        return block | sky << 16;
    }
}

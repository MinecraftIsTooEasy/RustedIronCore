package moddedmite.rustedironcore.api.model;

public enum JsonModelDirection {

    DOWN(0),
    UP(1),
    NORTH(2),
    SOUTH(3),
    WEST(4),
    EAST(5);

    private final int side;

    JsonModelDirection(int side) {
        this.side = side;
    }

    public int getSide() {
        return this.side;
    }

    public int getStepX() {
        return this == WEST ? -1 : this == EAST ? 1 : 0;
    }

    public int getStepY() {
        return this == DOWN ? -1 : this == UP ? 1 : 0;
    }

    public int getStepZ() {
        return this == NORTH ? -1 : this == SOUTH ? 1 : 0;
    }

    public static JsonModelDirection fromName(String name) {
        return switch (name) {
            case "down" -> DOWN;
            case "up" -> UP;
            case "north" -> NORTH;
            case "south" -> SOUTH;
            case "west" -> WEST;
            case "east" -> EAST;
            default -> null;
        };
    }
}

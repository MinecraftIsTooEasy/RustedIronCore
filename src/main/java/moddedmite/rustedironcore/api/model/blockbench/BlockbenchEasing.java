package moddedmite.rustedironcore.api.model.blockbench;

/**
 * Animated Java's easing names and argument conventions, not generic CSS/Penner substitutes.
 */
public final class BlockbenchEasing {

    public static double apply(String easing, double t, double argument) {
        if ("linear".equals(easing)) return t;
        if ("step".equals(easing)) {
            if (argument < 2 || argument != Math.floor(argument))
                throw new IllegalArgumentException("Easing step count must be an integer >= 2");
            return Math.min(argument - 1, Math.floor(t * argument)) / argument;
        }
        String family;
        if (easing.startsWith("easeInOut")) {
            family = easing.substring(9);
            return t < 0.5
                    ? base(family, t * 2, argument) / 2
                    : 1 - base(family, (1 - t) * 2, argument) / 2;
        }
        if (easing.startsWith("easeOut")) return 1 - base(easing.substring(7), 1 - t, argument);
        if (easing.startsWith("easeIn")) return base(easing.substring(6), t, argument);
        throw new IllegalArgumentException("Unknown Animated Java easing: " + easing);
    }

    public static double defaultArgument(String easing) {
        if (easing.equals("step")) return 5;
        if (easing.endsWith("Bounce")) return 0.25;
        return 1;
    }

    private static double base(String family, double t, double argument) {
        return switch (family) {
            case "Quad" -> t * t;
            case "Cubic" -> t * t * t;
            case "Quart" -> Math.pow(t, 4);
            case "Quint" -> Math.pow(t, 5);
            case "Sine" -> 1 - Math.cos(t * Math.PI / 2);
            case "Circ" -> 1 - Math.sqrt(1 - t * t);
            case "Expo" -> Math.pow(2, 10 * (t - 1));
            case "Back" -> t * t * ((1.70158 * argument + 1) * t - 1.70158 * argument);
            case "Elastic" -> 1 - Math.pow(Math.cos(t * Math.PI / 2), 3) * Math.cos(t * argument * Math.PI);
            case "Bounce" -> Math.min(
                    Math.min(
                            121.0 / 16 * t * t,
                            121.0 / 4 * argument * Math.pow(t - 6.0 / 11, 2)
                                    + 1
                                    - argument),
                    Math.min(
                            121 * argument * argument * Math.pow(t - 9.0 / 11, 2)
                                    + 1
                                    - argument * argument,
                            484 * Math.pow(argument, 3) * Math.pow(t - 10.5 / 11, 2)
                                    + 1
                                    - Math.pow(argument, 3)));
            default -> throw new IllegalArgumentException("Unknown easing family: " + family);
        };
    }
}

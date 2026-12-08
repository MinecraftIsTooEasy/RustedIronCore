package moddedmite.rustedironcore.internal.command;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Balanced command tokens preserve selector options, SNBT compounds and quoted strings.
 */
final class AnimationArguments {

    static String token(StringReader reader) {
        reader.skipWhitespace();
        int start = reader.getCursor(), depth = 0;
        char quote = 0;
        boolean escaped = false;
        while (reader.canRead()) {
            char c = reader.peek();
            if (escaped) escaped = false;
            else if (quote != 0 && c == '\\') escaped = true;
            else if (quote != 0) {
                if (c == quote) quote = 0;
            } else if (c == '\'' || c == '"') quote = c;
            else if (c == '[' || c == '{') depth++;
            else if (c == ']' || c == '}') depth--;
            else if (Character.isWhitespace(c) && depth == 0) break;
            reader.skip();
        }
        if (quote != 0 || depth != 0 || start == reader.getCursor())
            throw new IllegalArgumentException("Invalid command token at " + start);
        return reader.getString().substring(start, reader.getCursor());
    }

    static List<Map.Entry<String, String>> options(String content) {
        StringReader reader = new StringReader(content);
        List<Map.Entry<String, String>> result = new ArrayList<>();
        while (reader.canRead()) {
            reader.skipWhitespace();
            int keyStart = reader.getCursor();
            while (reader.canRead() && reader.peek() != '=') reader.skip();
            if (!reader.canRead())
                throw new IllegalArgumentException("Missing selector option value");
            String key = content.substring(keyStart, reader.getCursor()).trim();
            reader.skip();
            int start = reader.getCursor(), depth = 0;
            char quote = 0;
            boolean escaped = false;
            while (reader.canRead()) {
                char c = reader.peek();
                if (escaped) escaped = false;
                else if (quote != 0 && c == '\\') escaped = true;
                else if (quote != 0) {
                    if (c == quote) quote = 0;
                } else if (c == '\'' || c == '"') quote = c;
                else if (c == '[' || c == '{') depth++;
                else if (c == ']' || c == '}') depth--;
                else if (c == ',' && depth == 0) break;
                reader.skip();
            }
            result.add(Map.entry(key, content.substring(start, reader.getCursor()).trim()));
            if (reader.canRead()) reader.skip();
        }
        return result;
    }

    static String unquote(String value) {
        if (!value.startsWith("\"") && !value.startsWith("'")) return value;
        try {
            return new StringReader(value).readString();
        } catch (CommandSyntaxException exception) {
            throw new IllegalArgumentException(exception);
        }
    }

    static boolean range(String range, double value) {
        double[] bounds = bounds(range);
        return value >= bounds[0] && value <= bounds[1];
    }

    static double[] bounds(String range) {
        int separator = range.indexOf("..");
        if (separator < 0) {
            double exact = Double.parseDouble(range);
            if (!Double.isFinite(exact)) throw new IllegalArgumentException("Non-finite range");
            return new double[]{exact, exact};
        }
        String low = range.substring(0, separator), high = range.substring(separator + 2);
        if (low.isEmpty() && high.isEmpty()) throw new IllegalArgumentException("Empty range");
        double min = low.isEmpty() ? Double.NEGATIVE_INFINITY : Double.parseDouble(low);
        double max = high.isEmpty() ? Double.POSITIVE_INFINITY : Double.parseDouble(high);
        if (Double.isNaN(min) || Double.isNaN(max) || min > max)
            throw new IllegalArgumentException("Invalid range: " + range);
        return new double[]{min, max};
    }

    static void nonnegativeRange(String range) {
        double[] bounds = bounds(range);
        if (bounds[0] < 0 && bounds[0] != Double.NEGATIVE_INFINITY || bounds[1] < 0)
            throw new IllegalArgumentException("Negative selector range: " + range);
    }

    static double coordinate(String value, double origin) {
        if (value.startsWith("~"))
            return origin + (value.length() == 1 ? 0 : Double.parseDouble(value.substring(1)));
        return Double.parseDouble(value);
    }
}

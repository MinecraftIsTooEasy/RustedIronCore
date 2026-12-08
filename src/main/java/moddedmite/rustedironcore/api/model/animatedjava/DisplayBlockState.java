package moddedmite.rustedironcore.api.model.animatedjava;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import huix.glacier.util.Identifier;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A display's explicitly declared block state, independent of legacy world metadata.
 */
public record DisplayBlockState(Identifier block, Map<String, String> properties) {

    public DisplayBlockState {
        properties = Map.copyOf(properties);
    }

    public static DisplayBlockState parse(String input) {
        StringReader reader = new StringReader(input);
        while (reader.canRead()
                && (Character.isLowerCase(reader.peek())
                || Character.isDigit(reader.peek())
                || "_:-./".indexOf(reader.peek()) >= 0)) reader.skip();
        if (reader.getCursor() == 0)
            throw new IllegalArgumentException("Missing display block identifier");
        Identifier id = new Identifier(input.substring(0, reader.getCursor()));
        Map<String, String> properties = new LinkedHashMap<>();
        try {
            reader.skipWhitespace();
            if (reader.canRead() && reader.peek() == '[') {
                reader.skip();
                reader.skipWhitespace();
                while (reader.canRead() && reader.peek() != ']') {
                    String name = reader.readString();
                    reader.skipWhitespace();
                    reader.expect('=');
                    reader.skipWhitespace();
                    String value = reader.readString();
                    if (name.isEmpty()
                            || value.isEmpty()
                            || properties.putIfAbsent(name, value) != null)
                        throw new IllegalArgumentException(
                                "Invalid/duplicate block state property: " + name);
                    reader.skipWhitespace();
                    if (!reader.canRead() || reader.peek() == ']') break;
                    reader.expect(',');
                    reader.skipWhitespace();
                    if (reader.canRead() && reader.peek() == ']')
                        throw new IllegalArgumentException("Trailing block state comma");
                }
                reader.expect(']');
            }
            reader.skipWhitespace();
            if (reader.canRead())
                throw new IllegalArgumentException(
                        "Unexpected block state input at " + reader.getCursor());
        } catch (CommandSyntaxException exception) {
            throw new IllegalArgumentException("Invalid display block state: " + input, exception);
        }
        return new DisplayBlockState(id, properties);
    }
}

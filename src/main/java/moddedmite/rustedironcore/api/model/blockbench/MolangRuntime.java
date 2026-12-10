package moddedmite.rustedironcore.api.model.blockbench;

import moddedmite.rustedironcore.RustedIronCore;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.Entity;

import org.mozilla.javascript.BaseFunction;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.Function;
import org.mozilla.javascript.Script;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.Undefined;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Runs Blockbench's actual MolangJS 1.7.1 parser. One runtime owns one rig's variables.
 */
public final class MolangRuntime implements BlockbenchExpressionEvaluator {

    private static final Script SOURCE = compileSource();
    private final Map<String, Supplier<Object>> values = new HashMap<>();
    private final Map<String, MolangFunction> functions = new HashMap<>();
    private final Scriptable scope;
    private final Scriptable parser;
    private final Function parse;
    private double animationTime;

    public MolangRuntime() {
        this(null);
    }

    public MolangRuntime(BlockbenchModel model) {
        Context context = enter();
        try {
            scope = context.initSafeStandardObjects();
            context.evaluateString(scope, "var module = {exports:{}};", "molang-module", 1, null);
            SOURCE.exec(context, scope);
            Function constructor =
                    (Function)
                            ScriptableObject.getProperty(
                                    (Scriptable) ScriptableObject.getProperty(scope, "module"),
                                    "exports");
            parser = constructor.construct(context, scope, new Object[0]);
            parse = (Function) ScriptableObject.getProperty(parser, "parse");
            ScriptableObject.putProperty(
                    parser,
                    "variableHandler",
                    new BaseFunction() {
                        @Override
                        public Object call(
                                Context cx, Scriptable callScope, Scriptable self, Object[] args) {
                            String name = Context.toString(args[0]);
                            MolangFunction function = functions.get(name);
                            if (function != null) {
                                List<Object> arguments = new ArrayList<>();
                                if (args.length > 2 && args[2] instanceof Scriptable array) {
                                    int length =
                                            (int)
                                                    Context.toNumber(
                                                            ScriptableObject.getProperty(
                                                                    array, "length"));
                                    for (int i = 0; i < length; i++)
                                        arguments.add(
                                                unwrap(ScriptableObject.getProperty(array, i)));
                                }
                                return Context.javaToJS(
                                        function.call(List.copyOf(arguments)), scope);
                            }
                            Supplier<Object> value = values.get(name);
                            return value == null
                                    ? Undefined.instance
                                    : Context.javaToJS(value.get(), scope);
                        }
                    });
        } finally {
            Context.exit();
        }
        bind("query.anim_time", () -> animationTime);
        bind("query.life_time", () -> animationTime);
        bind("query.time_stamp", () -> Math.floor(animationTime * 20));
        bind("query.model_scale", () -> 1.0 / 16);
        bind("time", () -> animationTime);
        if (model != null)
            function(
                    "query.get_default_bone_pivot",
                    args -> {
                        String name = args.get(0).toString().toLowerCase(Locale.ROOT);
                        int axis = ((Number) args.get(1)).intValue();
                        for (BlockbenchNode node : model.nodes().values())
                            if (node.name().toLowerCase(Locale.ROOT).equals(name)) {
                                return axis < 0 || axis > 2
                                        ? 0
                                        : node.origin().component(axis) * (axis == 0 ? -1 : 1);
                            }
                        return 0;
                    });
    }

    public MolangRuntime bind(String name, Supplier<Object> value) {
        values.put(normalize(name), value);
        return this;
    }

    public MolangRuntime bindEntity(Entity entity) {
        MolangEntityQueries.bind(this, entity);
        return this;
    }

    public MolangRuntime set(String name, Object value) {
        return bind(name, () -> value);
    }

    public MolangRuntime function(String name, MolangFunction function) {
        functions.put(normalize(name), function);
        return this;
    }

    public synchronized Object query(String name, List<Object> args) {
        String key = normalize(name);
        MolangFunction function = functions.get(key);
        if (function != null) return function.call(args);
        Supplier<Object> value = values.get(key);
        return value == null ? getVariable(key) : value.get();
    }

    public synchronized void setVariable(String name, double value) {
        Context context = enter();
        try {
            ScriptableObject.putProperty(
                    (Scriptable) ScriptableObject.getProperty(parser, "variables"),
                    normalize(name),
                    value);
        } finally {
            Context.exit();
        }
    }

    public synchronized double getVariable(String name) {
        Context context = enter();
        try {
            Object value =
                    ScriptableObject.getProperty(
                            (Scriptable) ScriptableObject.getProperty(parser, "variables"),
                            normalize(name));
            return value == Scriptable.NOT_FOUND ? 0 : Context.toNumber(value);
        } finally {
            Context.exit();
        }
    }

    public synchronized void resetVariables() {
        Context context = enter();
        try {
            ((Function) ScriptableObject.getProperty(parser, "resetVariables"))
                    .call(context, scope, parser, new Object[0]);
        } finally {
            Context.exit();
        }
    }

    /**
     * Persistent variables only; bound live queries/functions are rebuilt by the host context.
     */
    public synchronized JsonObject saveVariables() {
        Context context = enter();
        try {
            Scriptable variables = (Scriptable) ScriptableObject.getProperty(parser, "variables");
            Scriptable jsonObject = (Scriptable) ScriptableObject.getProperty(scope, "JSON");
            Function stringify = (Function) ScriptableObject.getProperty(jsonObject, "stringify");
            return new JsonParser()
                    .parse(
                            Context.toString(
                                    stringify.call(
                                            context, scope, jsonObject, new Object[]{variables})))
                    .getAsJsonObject();
        } finally {
            Context.exit();
        }
    }

    public synchronized void restoreVariables(JsonObject variables) {
        Context context = enter();
        try {
            Scriptable jsonObject = (Scriptable) ScriptableObject.getProperty(scope, "JSON");
            Function parse = (Function) ScriptableObject.getProperty(jsonObject, "parse");
            ScriptableObject.putProperty(
                    parser,
                    "variables",
                    parse.call(context, scope, jsonObject, new Object[]{variables.toString()}));
        } finally {
            Context.exit();
        }
    }

    @Override
    public synchronized double evaluate(String expression, double animationSeconds) {
        animationTime = animationSeconds;
        Context context = enter();
        try {
            Object result =
                    parse.call(
                            context,
                            scope,
                            parser,
                            new Object[]{expression, context.newObject(scope)});
            return Context.toNumber(result);
        } finally {
            Context.exit();
        }
    }

    private static Context enter() {
        Context context = Context.enter();
        context.setLanguageVersion(Context.VERSION_ES6);
        context.setInterpretedMode(true);
        return context;
    }

    private static String normalize(String name) {
        String value = name.toLowerCase(Locale.ROOT);
        if (value.length() > 2 && value.charAt(1) == '.')
            value =
                    switch (value.charAt(0)) {
                        case 'q' -> "query" + value.substring(1);
                        case 'v' -> "variable" + value.substring(1);
                        case 't' -> "temp" + value.substring(1);
                        case 'c' -> "context" + value.substring(1);
                        default -> value;
                    };
        return value;
    }

    private static Object unwrap(Object value) {
        if (value == Undefined.instance || value == Scriptable.NOT_FOUND) return 0.0;
        if (value instanceof CharSequence) return value.toString();
        return value;
    }

    private static String readSource() {
        try (var stream =
                     MolangRuntime.class.getResourceAsStream(
                             "/assets/" + RustedIronCore.RESOURCE_NAMESPACE + "/runtime/molangjs.cjs")) {
            if (stream == null) throw new IllegalStateException("Missing bundled MolangJS parser");
            try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                StringBuilder source = new StringBuilder();
                char[] buffer = new char[8192];
                int count;
                while ((count = reader.read(buffer)) >= 0) source.append(buffer, 0, count);
                return source.toString();
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load MolangJS", e);
        }
    }

    private static Script compileSource() {
        Context context = enter();
        try {
            return context.compileString(readSource(), "MolangJS-1.7.1", 1, null);
        } finally {
            Context.exit();
        }
    }
}

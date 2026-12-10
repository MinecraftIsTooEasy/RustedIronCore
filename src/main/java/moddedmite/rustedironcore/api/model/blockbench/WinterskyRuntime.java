package moddedmite.rustedironcore.api.model.blockbench;

import moddedmite.rustedironcore.RustedIronCore;
import moddedmite.rustedironcore.api.math.Vector3;

import com.google.gson.JsonParser;

import org.mozilla.javascript.BaseFunction;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.Function;
import org.mozilla.javascript.Script;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Runs Blockbench's actual Wintersky particle runtime, including its THREE math/scene graph.
 */
public final class WinterskyRuntime implements AutoCloseable {

    private static final Script LIBRARIES = compile("particles.cjs");
    private static final Script BRIDGE = compile("particle_bridge.js");
    private final Scriptable scope, world;

    public WinterskyRuntime(
            ParticleResources resources,
            MolangRuntime expressions,
            Consumer<ParticleSoundEvent> sounds) {
        Context context = enter();
        try {
            scope = context.initSafeStandardObjects();
            BRIDGE.exec(context, scope);
            LIBRARIES.exec(context, scope);
            Scriptable host = context.newObject(scope);
            function(host, "effect", (cx, args) -> resources.effect(Context.toString(args[0])));
            function(
                    host,
                    "imageSize",
                    (cx, args) -> {
                        int[] size = resources.imageSize(Context.toString(args[0]));
                        return cx.newArray(scope, new Object[]{size[0], size[1]});
                    });
            function(
                    host,
                    "query",
                    (cx, args) -> {
                        List<Object> values = new ArrayList<>();
                        Scriptable array = (Scriptable) args[1];
                        int length =
                                (int)
                                        Context.toNumber(
                                                ScriptableObject.getProperty(array, "length"));
                        for (int i = 0; i < length; i++)
                            values.add(ScriptableObject.getProperty(array, i));
                        return expressions.query(Context.toString(args[0]), values);
                    });
            function(
                    host,
                    "sound",
                    (cx, args) -> {
                        sounds.accept(
                                new ParticleSoundEvent(
                                        Context.toString(args[0]),
                                        new Vector3(
                                                Context.toNumber(args[1]),
                                                Context.toNumber(args[2]),
                                                Context.toNumber(args[3]))));
                        return 0;
                    });
            function(
                    host,
                    "log",
                    (cx, args) -> {
                        System.getLogger(WinterskyRuntime.class.getName())
                                .log(System.Logger.Level.WARNING, Context.toString(args[0]));
                        return 0;
                    });
            world =
                    ((Function) ScriptableObject.getProperty(scope, "RICParticleWorld"))
                            .construct(context, scope, new Object[]{host});
        } finally {
            Context.exit();
        }
    }

    public synchronized int start(String json, boolean locator, double[] matrix, String script) {
        return ((Number) call("start", json, locator, matrix(matrix), script)).intValue();
    }

    public synchronized void transform(int id, double[] matrix) {
        call("transform", id, matrix(matrix));
    }

    public synchronized void stop(int id, boolean clear) {
        call("stop", id, clear);
    }

    public synchronized void advance(double seconds) {
        if (!Double.isFinite(seconds) || seconds < 0)
            throw new IllegalArgumentException("Invalid particle delta");
        call("advance", seconds);
    }

    public synchronized int particleCount() {
        return ((Number) call("count")).intValue();
    }

    public synchronized List<ParticleMesh> frame(
            Vector3 camera, double yawRadians, double pitchRadians) {
        String json =
                Context.toString(
                        call(
                                "frame",
                                camera.x(),
                                camera.y(),
                                camera.z(),
                                yawRadians,
                                pitchRadians));
        List<ParticleMesh> meshes = new ArrayList<>();
        for (var entry : new JsonParser().parse(json).getAsJsonArray()) {
            var object = entry.getAsJsonObject();
            var data = object.getAsJsonArray("vertices");
            double[] vertices = new double[data.size()];
            for (int i = 0; i < vertices.length; i++) vertices[i] = data.get(i).getAsDouble();
            meshes.add(
                    new ParticleMesh(
                            object.get("texture").getAsString(),
                            object.get("material").getAsInt(),
                            vertices));
        }
        return List.copyOf(meshes);
    }

    @Override
    public synchronized void close() {
        call("clear");
    }

    private Scriptable matrix(double[] values) {
        Context context = enter();
        try {
            Object[] boxed = new Object[values.length];
            for (int i = 0; i < values.length; i++) boxed[i] = values[i];
            return context.newArray(scope, boxed);
        } finally {
            Context.exit();
        }
    }

    private Object call(String method, Object... args) {
        Context context = enter();
        try {
            Object result =
                    ((Function) ScriptableObject.getProperty(world, method))
                            .call(context, scope, world, args);
            context.processMicrotasks();
            return result;
        } finally {
            Context.exit();
        }
    }

    private void function(Scriptable host, String name, ParticleHostFunction function) {
        ScriptableObject.putProperty(
                host,
                name,
                new BaseFunction() {
                    @Override
                    public Object call(
                            Context cx, Scriptable callScope, Scriptable self, Object[] args) {
                        return function.call(cx, args);
                    }
                });
    }

    private static Context enter() {
        Context context = Context.enter();
        context.setLanguageVersion(Context.VERSION_ES6);
        context.setInterpretedMode(true);
        return context;
    }

    private static Script compile(String resource) {
        Context context = enter();
        try (var stream =
                     WinterskyRuntime.class.getResourceAsStream(
                             "/assets/" + RustedIronCore.RESOURCE_NAMESPACE + "/runtime/" + resource)) {
            if (stream == null)
                throw new IllegalStateException("Missing particle runtime " + resource);
            return context.compileString(
                    new String(stream.readAllBytes(), StandardCharsets.UTF_8), resource, 1, null);
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        } finally {
            Context.exit();
        }
    }
}

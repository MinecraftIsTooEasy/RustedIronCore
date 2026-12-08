package moddedmite.rustedironcore.api.model.blockbench;

import org.mozilla.javascript.Context;

@FunctionalInterface
interface ParticleHostFunction {

    Object call(Context context, Object[] args);
}

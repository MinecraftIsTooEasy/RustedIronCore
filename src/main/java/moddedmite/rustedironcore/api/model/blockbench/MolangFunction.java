package moddedmite.rustedironcore.api.model.blockbench;

import java.util.List;

@FunctionalInterface
public interface MolangFunction {

    Object call(List<Object> arguments);
}

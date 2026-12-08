package moddedmite.rustedironcore.api.model.blockbench;

/**
 * Host-provided Molang evaluation receives the actual local animation time.
 */
@FunctionalInterface
public interface BlockbenchExpressionEvaluator {

    BlockbenchExpressionEvaluator NUMBERS =
            (expression, time) -> {
                try {
                    return Double.parseDouble(expression);
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException(
                            "This animation requires a Molang evaluator: " + expression, e);
                }
            };

    double evaluate(String expression, double animationSeconds);
}

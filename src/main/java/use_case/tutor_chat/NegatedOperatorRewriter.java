package use_case.tutor_chat;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;

/**
 * Rewrites NAND, NOR and XNOR, which {@code ExpressionParser} does not read, into NOT of AND, OR
 * and XOR: {@code A NAND B} becomes {@code !(A & B)}. NAND binds like AND, XNOR like XOR and NOR
 * like OR, and all binary operators group from the left, matching the parser.
 *
 * <p>It converts the expression to postfix with the shunting-yard algorithm, then rebuilds it
 * fully parenthesised, so {@code A NAND B | C} becomes {@code (!(A & B) | C)}.
 */
final class NegatedOperatorRewriter {

    /** How {@link ExpressionWriter} writes NAND, NOR and XNOR before this rewrite. */
    static final String NAND = "N&";
    static final String NOR = "N|";
    static final String XNOR = "N^";

    private static final String NOT = "!";
    private static final Map<String, Integer> PRECEDENCE = Map.of(
            "|", 1, NOR, 1, "^", 2, XNOR, 2, "&", 3, NAND, 3, NOT, 4);
    private static final Map<String, String> BASE = Map.of(NAND, "&", NOR, "|", XNOR, "^");

    private NegatedOperatorRewriter() {
    }

    /** @return true when the expression uses NAND, NOR or XNOR */
    static boolean needed(List<String> tokens) {
        return tokens.stream().anyMatch(BASE::containsKey);
    }

    /**
     * Rewrites the expression.
     *
     * @param tokens operands, "(", ")", "!" and the binary operators
     * @return parser input without NAND, NOR or XNOR, or null when the tokens are not an expression
     */
    static String rewrite(List<String> tokens) {
        final List<String> postfix = toPostfix(tokens);
        return postfix == null ? null : toInfix(postfix);
    }

    private static List<String> toPostfix(List<String> tokens) {
        final List<String> output = new ArrayList<>();
        final Deque<String> operators = new ArrayDeque<>();
        for (String token : tokens) {
            if ("(".equals(token) || NOT.equals(token)) {
                operators.push(token);
            } else if (")".equals(token)) {
                if (!popUntilOpen(operators, output)) {
                    return null;
                }
                operators.pop();
            } else if (PRECEDENCE.containsKey(token)) {
                popWhileStronger(operators, output, PRECEDENCE.get(token));
                operators.push(token);
            } else {
                output.add(token);
            }
        }
        if (operators.contains("(")) {
            return null;
        }
        while (!operators.isEmpty()) {
            output.add(operators.pop());
        }
        return output;
    }

    /** @return false when there is no "(" to close */
    private static boolean popUntilOpen(Deque<String> operators, List<String> output) {
        while (!operators.isEmpty() && !"(".equals(operators.peek())) {
            output.add(operators.pop());
        }
        return !operators.isEmpty();
    }

    /** Binary operators group from the left, so equal precedence also pops. */
    private static void popWhileStronger(Deque<String> operators, List<String> output, int precedence) {
        while (!operators.isEmpty() && !"(".equals(operators.peek())
                && PRECEDENCE.get(operators.peek()) >= precedence) {
            output.add(operators.pop());
        }
    }

    private static String toInfix(List<String> postfix) {
        final Deque<String> stack = new ArrayDeque<>();
        for (String token : postfix) {
            if (NOT.equals(token)) {
                if (stack.isEmpty()) {
                    return null;
                }
                stack.push("!(" + stack.pop() + ")");
            } else if (PRECEDENCE.containsKey(token)) {
                if (stack.size() < 2) {
                    return null;
                }
                final String right = stack.pop();
                final String left = stack.pop();
                final String base = BASE.getOrDefault(token, token);
                final String combined = "(" + left + " " + base + " " + right + ")";
                stack.push(BASE.containsKey(token) ? "!" + combined : combined);
            } else {
                stack.push(token);
            }
        }
        return stack.size() == 1 ? stack.pop() : null;
    }
}

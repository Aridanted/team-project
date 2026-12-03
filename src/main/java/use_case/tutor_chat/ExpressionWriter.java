package use_case.tutor_chat;

import java.util.ArrayList;
import java.util.List;

import use_case.tutor_chat.AnswerLeakDetector.Kind;
import use_case.tutor_chat.AnswerLeakDetector.Token;

/**
 * Rewrites textbook Boolean notation as the syntax {@code ExpressionParser} reads: a prime
 * ({@code A'}, {@code (A+B)'}) becomes a leading {@code !}, and two operands next to each other
 * ({@code AB}, {@code A'B}, {@code A(B+C)}) get an explicit {@code &} between them. NAND, NOR and
 * XNOR are rewritten by {@link NegatedOperatorRewriter}.
 */
final class ExpressionWriter {

    private ExpressionWriter() {
    }

    /**
     * Writes the tokens as parser input.
     *
     * @param tokens a run of tokens without BREAKs
     * @return the parser input, or null when the tokens contain no operator or cannot be rewritten
     */
    static String write(List<Token> tokens) {
        final List<String> out = new ArrayList<>();
        boolean hasOperator = false;
        boolean afterOperand = false;
        int lastOperandStart = -1;
        for (Token token : tokens) {
            final Kind kind = token.kind();
            if (afterOperand && startsOperand(kind)) {
                out.add("&");
                hasOperator = true;
            }
            switch (kind) {
                case VARIABLE, CONSTANT -> {
                    lastOperandStart = out.size();
                    out.add(token.text());
                }
                case LPAREN -> out.add("(");
                case RPAREN -> {
                    lastOperandStart = matchingOpen(out);
                    if (lastOperandStart < 0) {
                        return null;
                    }
                    out.add(")");
                }
                case PRIME -> {
                    if (lastOperandStart < 0) {
                        return null;
                    }
                    out.add(lastOperandStart, "!");
                }
                default -> out.add(symbol(kind));
            }
            hasOperator |= isOperator(kind);
            afterOperand = endsOperand(kind);
        }
        if (!hasOperator) {
            return null;
        }
        return NegatedOperatorRewriter.needed(out) ? NegatedOperatorRewriter.rewrite(out) : String.join(" ", out);
    }

    private static boolean isOperator(Kind kind) {
        return kind != Kind.VARIABLE && kind != Kind.CONSTANT && kind != Kind.LPAREN && kind != Kind.RPAREN
                && kind != Kind.BREAK;
    }

    private static boolean endsOperand(Kind kind) {
        return kind == Kind.VARIABLE || kind == Kind.CONSTANT || kind == Kind.RPAREN || kind == Kind.PRIME;
    }

    private static boolean startsOperand(Kind kind) {
        return kind == Kind.VARIABLE || kind == Kind.CONSTANT || kind == Kind.LPAREN || kind == Kind.NOT;
    }

    private static String symbol(Kind kind) {
        return switch (kind) {
            case AND -> "&";
            case OR -> "|";
            case XOR -> "^";
            case NOT -> "!";
            case NAND -> NegatedOperatorRewriter.NAND;
            case NOR -> NegatedOperatorRewriter.NOR;
            case XNOR -> NegatedOperatorRewriter.XNOR;
            default -> "?";
        };
    }

    /** @return the index of the "(" that a ")" appended now would close, or -1 */
    private static int matchingOpen(List<String> out) {
        int depth = 0;
        for (int i = out.size() - 1; i >= 0; i--) {
            if (")".equals(out.get(i))) {
                depth++;
            } else if ("(".equals(out.get(i))) {
                if (depth == 0) {
                    return i;
                }
                depth--;
            }
        }
        return -1;
    }
}

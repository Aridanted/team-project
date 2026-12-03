package use_case.tutor_chat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import entity.expression.BooleanExpression;
import entity.expression.ExpressionParser;
import entity.simulation.Logic;
import entity.truthtable.TruthTable;

/**
 * Finds Boolean expressions in a tutor reply that <em>are</em> the answer: expressions that
 * produce exactly an output column of the student's expected truth table.
 *
 * <p>A purely textual filter has to block anything that looks like a formula, which also blocks
 * harmless sentences such as "an AND gate outputs 1 only when A and B are both 1" when the answer
 * is an XOR. This detector understands the notation instead: it reads the usual ways of writing
 * Boolean algebra ({@code A & B}, {@code A AND B}, {@code A·B}, {@code AB}, {@code A + B},
 * {@code A'}, {@code ¬A}, {@code A ⊕ B}, ...), parses every candidate with the project's
 * {@link ExpressionParser}, evaluates it on every row of the expected truth table and reports it
 * only when it matches an output on every row whose value is not "don't care".
 */
public final class AnswerLeakDetector {

    /** Runs longer than this many tokens are cut, to keep the search small. */
    static final int MAX_RUN_TOKENS = 40;
    /** A match on fewer known rows than this is a coincidence, not an answer. */
    static final int MIN_COMPARED_ROWS = 2;

    private final ExpressionParser parser = new ExpressionParser();

    /**
     * Where an answer appears in a reply.
     *
     * @param output the output whose answer was given
     * @param start  index of the first character of the expression
     * @param end    index just after its last character
     */
    public record Leak(String output, int start, int end) {
    }

    /**
     * Finds every expression in {@code text} that equals an output column of {@code expected}.
     *
     * @param text     the tutor's reply
     * @param expected the student's expected truth table
     * @return the leaks, in order of appearance; empty when the reply is safe
     */
    public List<Leak> findLeaks(String text, TruthTable expected) {
        Objects.requireNonNull(expected, "expected");
        final List<Leak> leaks = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return leaks;
        }
        final List<Token> tokens = new Tokenizer(text, expected.inputLabels()).tokenize();
        int runStart = 0;
        for (int i = 0; i <= tokens.size(); i++) {
            if (i == tokens.size() || tokens.get(i).kind() == Kind.BREAK) {
                final int runEnd = Math.min(i, runStart + MAX_RUN_TOKENS);
                findLeakInRun(tokens.subList(runStart, runEnd), expected).ifPresent(leaks::add);
                runStart = i + 1;
            }
        }
        return leaks;
    }

    /**
     * Tries the longest candidates first, so "A ^ B ^ Cin" is tested before "A ^ B". Once a
     * candidate parses, the expressions inside it are not tested on their own: "!(A & B)" is not
     * the answer just because the answer happens to be "A & B".
     */
    private Optional<Leak> findLeakInRun(List<Token> run, TruthTable expected) {
        final List<int[]> parsed = new ArrayList<>();
        for (int length = run.size(); length >= 2; length--) {
            for (int start = 0; start + length <= run.size(); start++) {
                final int end = start + length;
                if (!canStart(run.get(start)) || !canEnd(run.get(end - 1)) || inside(parsed, start, end)) {
                    continue;
                }
                final Optional<BooleanExpression> expression = parse(run.subList(start, end));
                if (expression.isEmpty()) {
                    continue;
                }
                parsed.add(new int[] {start, end});
                final Optional<String> output = matchingOutput(expression.get(), expected);
                if (output.isPresent()) {
                    return Optional.of(new Leak(output.get(), run.get(start).start(), run.get(end - 1).end()));
                }
            }
        }
        return Optional.empty();
    }

    private static boolean inside(List<int[]> ranges, int start, int end) {
        return ranges.stream().anyMatch(range -> range[0] <= start && end <= range[1]);
    }

    private Optional<BooleanExpression> parse(List<Token> candidate) {
        final String source = ExpressionWriter.write(candidate);
        if (source == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(parser.parse(source));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private static Optional<String> matchingOutput(BooleanExpression expression, TruthTable expected) {
        for (int column = 0; column < expected.outputLabels().size(); column++) {
            if (matchesColumn(expression, expected, column)) {
                return Optional.of(expected.outputLabels().get(column));
            }
        }
        return Optional.empty();
    }

    /**
     * Checks whether the expression produces the given output column.
     *
     * @param expression a parsed expression over the table's input labels
     * @param expected   the expected truth table
     * @param column     the output column
     * @return true when it agrees on every row with a known inputs and output
     */
    static boolean matchesColumn(BooleanExpression expression, TruthTable expected, int column) {
        int compared = 0;
        for (TruthTable.Row row : expected.rows()) {
            final Logic want = row.outputs().get(column);
            final Optional<Map<String, Boolean>> values = values(expected.inputLabels(), row.inputs());
            if (!want.isKnown() || values.isEmpty()) {
                continue;
            }
            if (expression.evaluate(values.get()) != (want == Logic.ONE)) {
                return false;
            }
            compared++;
        }
        return compared >= MIN_COMPARED_ROWS;
    }

    private static Optional<Map<String, Boolean>> values(List<String> labels, List<Logic> inputs) {
        final Map<String, Boolean> values = new HashMap<>();
        for (int i = 0; i < labels.size(); i++) {
            if (!inputs.get(i).isKnown()) {
                return Optional.empty();
            }
            values.put(labels.get(i), inputs.get(i) == Logic.ONE);
        }
        return Optional.of(values);
    }

    private static boolean canStart(Token token) {
        return token.kind() == Kind.VARIABLE || token.kind() == Kind.CONSTANT
                || token.kind() == Kind.NOT || token.kind() == Kind.LPAREN;
    }

    private static boolean canEnd(Token token) {
        return token.kind() == Kind.VARIABLE || token.kind() == Kind.CONSTANT
                || token.kind() == Kind.RPAREN || token.kind() == Kind.PRIME;
    }

    /** What a piece of the reply means in Boolean algebra. */
    enum Kind {
        VARIABLE, CONSTANT, NOT, AND, OR, XOR, NAND, NOR, XNOR, LPAREN, RPAREN, PRIME, BREAK
    }

    /**
     * One piece of the reply.
     *
     * @param kind  what it means
     * @param text  the input label for a variable, "0"/"1" for a constant
     * @param start first character in the reply
     * @param end   just after its last character
     */
    record Token(Kind kind, String text, int start, int end) {
    }

    /** Splits a reply into tokens; anything that is not Boolean notation becomes a BREAK. */
    static final class Tokenizer {
        private static final Map<String, Kind> WORDS = Map.of(
                "AND", Kind.AND, "OR", Kind.OR, "XOR", Kind.XOR, "NOT", Kind.NOT,
                "NAND", Kind.NAND, "NOR", Kind.NOR, "XNOR", Kind.XNOR);
        /** Symbols for each operator; NAND, NOR and XNOR as the Sheffer stroke, Peirce arrow and odot. */
        private static final Map<Character, Kind> SYMBOLS = Map.ofEntries(
                Map.entry('&', Kind.AND), Map.entry('*', Kind.AND), Map.entry('\u00B7', Kind.AND),
                Map.entry('\u2227', Kind.AND), Map.entry('\u22C5', Kind.AND),
                Map.entry('|', Kind.OR), Map.entry('+', Kind.OR), Map.entry('\u2228', Kind.OR),
                Map.entry('^', Kind.XOR), Map.entry('\u2295', Kind.XOR),
                Map.entry('!', Kind.NOT), Map.entry('~', Kind.NOT), Map.entry('\u00AC', Kind.NOT),
                Map.entry('\u2191', Kind.NAND), Map.entry('\u2193', Kind.NOR), Map.entry('\u2299', Kind.XNOR),
                Map.entry('(', Kind.LPAREN), Map.entry(')', Kind.RPAREN));
        private static final String PRIME_SYMBOLS = "'’′";

        private final String text;
        private final Map<String, String> labelsByLower = new HashMap<>();
        private final List<String> labels;
        private final List<Token> tokens = new ArrayList<>();
        private int position;

        Tokenizer(String text, List<String> labels) {
            this.text = text;
            this.labels = List.copyOf(labels);
            labels.forEach(label -> labelsByLower.put(label.toLowerCase(Locale.ROOT), label));
        }

        List<Token> tokenize() {
            while (position < text.length()) {
                final char current = text.charAt(position);
                if (Character.isWhitespace(current)) {
                    position++;
                } else if (Character.isLetter(current) || current == '_') {
                    readWord();
                } else if (Character.isDigit(current)) {
                    readNumber();
                } else {
                    readSymbol(current);
                }
            }
            return tokens;
        }

        private void readWord() {
            final int start = position;
            while (position < text.length()
                    && (Character.isLetterOrDigit(text.charAt(position)) || text.charAt(position) == '_')) {
                position++;
            }
            final String word = text.substring(start, position);
            final Kind operator = WORDS.get(word.toUpperCase(Locale.ROOT));
            final Optional<String> label = label(word);
            if (operator != null && label.isEmpty()) {
                add(operator, word, start, position);
            } else if (label.isPresent()) {
                add(Kind.VARIABLE, label.get(), start, position);
            } else if (!splitIntoLabels(word, start)) {
                add(Kind.BREAK, word, start, position);
            }
        }

        /** "AB" means A AND B when A and B are single-letter inputs. */
        private boolean splitIntoLabels(String word, int start) {
            if (word.length() < 2) {
                return false;
            }
            for (char letter : word.toCharArray()) {
                if (!labels.contains(String.valueOf(letter))) {
                    return false;
                }
            }
            for (int i = 0; i < word.length(); i++) {
                add(Kind.VARIABLE, String.valueOf(word.charAt(i)), start + i, start + i + 1);
            }
            return true;
        }

        /** Exact match first; ignoring case, except for the English words "a" and "I". */
        private Optional<String> label(String word) {
            if (labels.contains(word)) {
                return Optional.of(word);
            }
            if ("a".equals(word) || "I".equals(word)) {
                return Optional.empty();
            }
            return Optional.ofNullable(labelsByLower.get(word.toLowerCase(Locale.ROOT)));
        }

        private void readNumber() {
            final int start = position;
            while (position < text.length() && Character.isLetterOrDigit(text.charAt(position))) {
                position++;
            }
            final String number = text.substring(start, position);
            add("0".equals(number) || "1".equals(number) ? Kind.CONSTANT : Kind.BREAK, number, start, position);
        }

        private void readSymbol(char current) {
            final int start = position++;
            final String symbol = String.valueOf(current);
            final Kind kind = SYMBOLS.get(current);
            if (kind != null) {
                add(kind, symbol, start, position);
            } else if (PRIME_SYMBOLS.indexOf(current) >= 0 && followsOperand(start)) {
                add(Kind.PRIME, symbol, start, position);
            } else {
                add(Kind.BREAK, symbol, start, position);
            }
        }

        /** A prime only counts straight after a variable, constant, ")" or another prime. */
        private boolean followsOperand(int start) {
            if (tokens.isEmpty() || tokens.get(tokens.size() - 1).end() != start) {
                return false;
            }
            final Kind previous = tokens.get(tokens.size() - 1).kind();
            return previous == Kind.VARIABLE || previous == Kind.CONSTANT
                    || previous == Kind.RPAREN || previous == Kind.PRIME;
        }

        private void add(Kind kind, String value, int start, int end) {
            tokens.add(new Token(kind, value, start, end));
        }
    }
}

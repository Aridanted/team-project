package use_case.tutor_chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import entity.expression.ExpressionParser;
import entity.truthtable.TruthTable;

class AnswerLeakDetectorTest {

    private static final TruthTable HALF_ADDER = TutorTestCircuits.table(TutorTestCircuits.HALF_ADDER_TABLE);

    private final AnswerLeakDetector detector = new AnswerLeakDetector();

    @ParameterizedTest
    @ValueSource(strings = {
        "Sum = A ^ B",
        "Sum = A XOR B",
        "Just use A xor B for the sum.",
        "Sum is A'B + AB'",
        "Try (A + B)(A' + B') for Sum.",
        "Sum = (A | B) & !(A & B)",
        "Sum = A ⊕ B",
        "Sum = ¬A·B + A·¬B",
    })
    void findsEveryWayOfWritingTheSumAnswer(String reply) {
        final List<AnswerLeakDetector.Leak> leaks = detector.findLeaks(reply, HALF_ADDER);

        assertEquals("Sum", leaks.get(0).output());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Cout = A & B", "Cout is simply AB.", "Cout = A AND B", "Cout = A · B"})
    void findsTheCarryAnswer(String reply) {
        assertEquals("Cout", detector.findLeaks(reply, HALF_ADDER).get(0).output());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "An OR gate outputs 1 when A OR B is 1.",
        "What does !(A & B) give in row 4?",
        "Look at A and then at B.",
        "Don't worry, row 4 is the only one that fails.",
        "A = 1, B = 1 gives Sum = 1 in your circuit.",
        "Your circuit computes A | B for Sum.",
        "",
    })
    void letsSafeSentencesThrough(String reply) {
        assertTrue(detector.findLeaks(reply, HALF_ADDER).isEmpty(), reply);
    }

    @Test
    void reportsWhereTheAnswerIs() {
        final String reply = "Hmm. Sum = A ^ B. Right?";

        final AnswerLeakDetector.Leak leak = detector.findLeaks(reply, HALF_ADDER).get(0);

        assertEquals("A ^ B", reply.substring(leak.start(), leak.end()));
    }

    @Test
    void matchesLabelsIgnoringCase() {
        final TruthTable table = TutorTestCircuits.table("""
                inputs: Cin X
                outputs: Y
                0 0 | 0
                0 1 | 1
                1 0 | 1
                1 1 | 1
                """);

        assertFalse(detector.findLeaks("Y = cin + x", table).isEmpty());
    }

    @Test
    void dontCareRowsAreIgnored() {
        final TruthTable table = TutorTestCircuits.table("""
                inputs: A B
                outputs: Y
                0 0 | 0
                0 1 | x
                1 0 | 0
                1 1 | 1
                """);

        assertTrue(AnswerLeakDetector.matchesColumn(new ExpressionParser().parse("A & B"), table, 0));
        assertTrue(AnswerLeakDetector.matchesColumn(new ExpressionParser().parse("B"), table, 0));
    }

    @Test
    void aSingleKnownRowIsNotEnoughToCallItTheAnswer() {
        final TruthTable table = TutorTestCircuits.table("""
                inputs: A B
                outputs: Y
                1 1 | 1
                """);

        assertTrue(detector.findLeaks("Y = A & B", table).isEmpty());
    }

    @Test
    void writesPrimesAndImplicitAndsForTheParser() {
        final List<AnswerLeakDetector.Token> tokens =
                new AnswerLeakDetector.Tokenizer("(A+B)'C", List.of("A", "B", "C")).tokenize();

        assertEquals("! ( A | B ) & C", ExpressionWriter.write(tokens));
    }

    @Test
    void aLoneVariableIsNotAnExpression() {
        assertEquals(null, ExpressionWriter.write(
                new AnswerLeakDetector.Tokenizer("A", List.of("A")).tokenize()));
    }
}

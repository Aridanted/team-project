package use_case.tutor_chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

import entity.truthtable.TruthTable;

/** Review of the tutor PR: NAND, NOR and XNOR answers slipped through the checked-table filter. */
class NegatedOperatorLeakTest {

    private static final TruthTable NAND = table("1", "1", "1", "0");
    private static final TruthTable NOR = table("1", "0", "0", "0");
    private static final TruthTable XNOR = table("1", "0", "0", "1");

    private final AnswerLeakDetector detector = new AnswerLeakDetector();
    private final TutorSafetyFilter filter = new TutorSafetyFilter();

    private static TruthTable table(String y00, String y01, String y10, String y11) {
        return TutorTestCircuits.table("inputs: A B\noutputs: Y\n0 0 | " + y00 + "\n0 1 | " + y01
                + "\n1 0 | " + y10 + "\n1 1 | " + y11 + "\n");
    }

    @Test
    void theReviewersNandReplyIsNoLongerShown() {
        final String shown = filter.filter("The answer is Y = A NAND B.", Optional.of(NAND));

        assertFalse(shown.contains("NAND B"), shown);
        assertTrue(shown.contains("step by step"), shown);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Y = A NAND B", "Y = A nand B", "Y = A ↑ B", "Y = !(A & B)", "Y = A' + B'",
        "Y = NOT A OR NOT B"})
    void findsNandAnswers(String reply) {
        assertEquals("Y", detector.findLeaks(reply, NAND).get(0).output(), reply);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Y = A NOR B", "Y = A ↓ B", "Y = A'B'", "Y = !(A | B)"})
    void findsNorAnswers(String reply) {
        assertEquals("Y", detector.findLeaks(reply, NOR).get(0).output(), reply);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Y = A XNOR B", "Y = A ⊙ B", "Y = AB + A'B'", "Y = !(A ^ B)"})
    void findsXnorAnswers(String reply) {
        assertEquals("Y", detector.findLeaks(reply, XNOR).get(0).output(), reply);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Your circuit computes A NOR B.", "An AND gate gives A AND B.",
        "What is NOT (A NAND B) in row 4?", "Compare A NOR B with A XNOR B in row 2."})
    void keepsNegatedExpressionsThatAreNotTheNandAnswer(String reply) {
        assertTrue(detector.findLeaks(reply, NAND).isEmpty(), reply);
        assertEquals(reply, filter.filter(reply, Optional.of(NAND)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Your circuit computes A NAND B.", "A XNOR B is not it either."})
    void keepsExpressionsThatAreNotTheNorAnswer(String reply) {
        assertTrue(detector.findLeaks(reply, NOR).isEmpty(), reply);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Your circuit computes A XOR B.", "Try thinking about A NOR B first."})
    void keepsExpressionsThatAreNotTheXnorAnswer(String reply) {
        assertTrue(detector.findLeaks(reply, XNOR).isEmpty(), reply);
    }

    @Test
    void rewritesWithTheParsersPrecedence() {
        assertEquals("(!(A & B) | C)", NegatedOperatorRewriter.rewrite(List.of("A", "N&", "B", "|", "C")));
        // XOR and XNOR bind tighter than OR in ExpressionParser.
        assertEquals("(A | !(B ^ C))", NegatedOperatorRewriter.rewrite(List.of("A", "|", "B", "N^", "C")));
        assertEquals("!((A & !(B)) | C)",
                NegatedOperatorRewriter.rewrite(List.of("A", "&", "!", "B", "N|", "C")));
        assertEquals("!(!(A & B) & C)",
                NegatedOperatorRewriter.rewrite(List.of("A", "N&", "B", "N&", "C")));
    }

    @Test
    void rejectsTokensThatAreNotAnExpression() {
        assertNull(NegatedOperatorRewriter.rewrite(List.of("A", "N&")));
        assertNull(NegatedOperatorRewriter.rewrite(List.of("(", "A", "N&", "B")));
        assertNull(NegatedOperatorRewriter.rewrite(List.of("A", "N&", "B", ")")));
    }
}

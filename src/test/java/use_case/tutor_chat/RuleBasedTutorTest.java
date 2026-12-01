package use_case.tutor_chat;

import entity.simulation.CircuitSimulator;
import entity.circuit.GateType;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import entity.simulation.Logic;
import entity.truthtable.CheckResult;
import entity.truthtable.TruthTable;

class RuleBasedTutorTest {

    private final RuleBasedTutor tutor = new RuleBasedTutor();

    @Test
    void asksForACheckWhenThereIsNone() {
        final String reply = tutor.generateOfflineResponse("help", Optional.empty());

        assertTrue(reply.contains("Run a check"));
    }

    @Test
    void namesTheFailingOutputsWhenSomeRowsFail() {
        final CheckResult check = new CheckResult(
                new TruthTable(List.of("A"), List.of("Y"), List.of()),
                List.of(
                        row(0, List.of()),
                        row(1, List.of("Y"))
                )
        );

        final String reply = tutor.generateOfflineResponse("help", Optional.of(check));

        assertTrue(reply.contains("1 of 2 rows failed"));
        assertTrue(reply.contains("Y"));
    }

    @Test
    void saysChecksPassedWhenEveryRowPasses() {
        final CheckResult check = new CheckResult(
                new TruthTable(List.of("A"), List.of("Y"), List.of()),
                List.of(row(0, List.of()))
        );

        final String reply = tutor.generateOfflineResponse("help", Optional.of(check));

        assertTrue(reply.contains("passed"));
    }

    @Test
    void addsATopicNoteForXorQuestions() {
        final String reply = tutor.generateOfflineResponse("How does XOR work?", Optional.empty());

        assertTrue(reply.contains("inputs differ"));
    }

    @Test
    void eachHintLevelGivesADifferentMessage() {
        final Optional<CheckResult> check = Optional.of(failingCheck());

        final String normal = tutor.generateOfflineResponse("help", check, 0);
        final String hint1 = tutor.generateOfflineResponse("help", check, 1);
        final String hint2 = tutor.generateOfflineResponse("help", check, 2);
        final String hint3 = tutor.generateOfflineResponse("help", check, 3);

        assertEquals(4, java.util.Set.of(normal, hint1, hint2, hint3).size());
        assertTrue(hint1.contains("Hint 1"));
        assertTrue(hint2.contains("Hint 2"));
        assertTrue(hint3.contains("Hint 3"));
    }

    @Test
    void hintTwoPointsAtTheFirstFailingRowAndItsInputs() {
        final String hint = tutor.generateOfflineResponse("help", Optional.of(failingCheck()), 2);

        assertTrue(hint.contains("row 2"));
        assertTrue(hint.contains("A is 1"));
        assertTrue(hint.contains("Y"));
    }

    @Test
    void hintLevelsAlsoDifferWithoutACheck() {
        final String hint1 = tutor.generateOfflineResponse("help", Optional.empty(), 1);
        final String hint2 = tutor.generateOfflineResponse("help", Optional.empty(), 2);
        final String hint3 = tutor.generateOfflineResponse("help", Optional.empty(), 3);

        assertEquals(3, java.util.Set.of(hint1, hint2, hint3).size());
    }

    @Test
    void hintThreeUsesTheTopicOfTheQuestion() {
        final String hint = tutor.generateOfflineResponse("How does an XOR work?", Optional.empty(), 3);

        assertTrue(hint.contains("inputs differ"));
    }

    @Test
    void twoArgumentOverloadIsNormalChat() {
        assertEquals(tutor.generateOfflineResponse("help", Optional.empty(), 0),
                tutor.generateOfflineResponse("help", Optional.empty()));
    }

    private static CheckResult failingCheck() {
        return new CheckResult(
                new TruthTable(List.of("A"), List.of("Y"), List.of()),
                List.of(
                        row(0, List.of()),
                        new CheckResult.RowResult(1, List.of(Logic.ONE), List.of(Logic.ONE), List.of(Logic.ZERO),
                                List.of("Y"))
                )
        );
    }

    private static CheckResult.RowResult row(int index, List<String> failingOutputs) {
        return new CheckResult.RowResult(index, List.of(Logic.ZERO), List.of(Logic.ONE), List.of(Logic.ONE),
                failingOutputs);
    }

    @Test
    void hintTwoNamesTheSuspectGateAndWhatItOutputs() {
        final FaultReport report = wrongHalfAdderReport();
        final String gate = report.topSuspect().orElseThrow().gateName();

        final String hint = tutor.generateOfflineResponse("help", Optional.of(wrongHalfAdderCheck()), 2, report);

        assertTrue(hint.contains("Look closely at " + gate + " (the OR gate feeding Sum)"), hint);
        assertTrue(hint.contains("On row 4 (A = 1, B = 1) it outputs 1."), hint);
    }

    @Test
    void hintThreeExplainsTheSuspectTypeWithoutNamingTheFix() {
        final String hint = tutor.generateOfflineResponse("help", Optional.of(wrongHalfAdderCheck()), 3,
                wrongHalfAdderReport());

        assertTrue(hint.contains("An OR gate outputs 1 when at least one of its inputs is 1"), hint);
        assertTrue(hint.contains("which gate type behaves exactly like that"), hint);
        assertFalse(hint.contains("XOR"), hint);
    }

    @Test
    void hintOneMentionsInputsSharedByTheFailingRows() {
        final FaultReport report = new FaultReport(List.of("Y"),
                List.of(new FaultReport.InputPattern("A", Logic.ONE)), List.of(), Optional.empty());

        final String hint = tutor.generateOfflineResponse("help", Optional.of(failingCheck()), 1, report);

        assertTrue(hint.contains("Every failing row has A = 1."), hint);
    }

    @Test
    void diagnosedHintsSurviveTheSafetyFilter() {
        final TutorSafetyFilter filter = new TutorSafetyFilter();
        final Optional<CheckResult> check = Optional.of(wrongHalfAdderCheck());
        for (int level = 1; level <= 3; level++) {
            final String hint = tutor.generateOfflineResponse("help", check, level, wrongHalfAdderReport());

            assertEquals(hint, filter.filter(hint, check.map(CheckResult::expected)));
        }
    }

    @Test
    void describesEveryGateType() {
        for (GateType type : GateType.values()) {
            assertFalse(RuleBasedTutor.behaviour(type).isBlank());
        }
    }

    private static CheckResult wrongHalfAdderCheck() {
        return TutorTestCircuits.check(TutorTestCircuits.halfAdderWithOrForSum(), TutorTestCircuits.HALF_ADDER_TABLE);
    }

    private static FaultReport wrongHalfAdderReport() {
        return new FaultLocator(new CircuitSimulator()).analyse(
                Optional.of(TutorTestCircuits.halfAdderWithOrForSum()), Optional.of(wrongHalfAdderCheck()));
    }
}

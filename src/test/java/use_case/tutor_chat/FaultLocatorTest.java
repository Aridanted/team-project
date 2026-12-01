package use_case.tutor_chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import entity.circuit.Circuit;
import entity.circuit.CircuitTestFactory;
import entity.circuit.Gate;
import entity.circuit.GateType;
import entity.design.CircuitDescriber;
import entity.simulation.CircuitSimulator;
import entity.simulation.Logic;
import entity.truthtable.CheckResult;

class FaultLocatorTest {

    private final FaultLocator locator = new FaultLocator(new CircuitSimulator());

    @Test
    void findsTheGateWithTheWrongType() {
        final Circuit circuit = TutorTestCircuits.halfAdderWithOrForSum();
        final CheckResult check = TutorTestCircuits.check(circuit, TutorTestCircuits.HALF_ADDER_TABLE);

        final FaultReport report = locator.analyse(Optional.of(circuit), Optional.of(check));

        final FaultReport.Suspect suspect = report.topSuspect().orElseThrow();
        assertEquals(GateType.OR, suspect.type());
        assertEquals(List.of("Sum"), suspect.drives());
        assertEquals(FaultReport.FixKind.GATE_TYPE, suspect.fixKind());
        assertTrue(suspect.fixesAllRows());
        assertEquals(1, suspect.rowsFixed());
    }

    @Test
    void namesTheSuspectLikeTheAiDoes() {
        final Circuit circuit = TutorTestCircuits.halfAdderWithOrForSum();
        final CheckResult check = TutorTestCircuits.check(circuit, TutorTestCircuits.HALF_ADDER_TABLE);
        final Gate orGate = circuit.gates().stream().filter(g -> g.type() == GateType.OR).findFirst().orElseThrow();

        final FaultReport report = locator.analyse(Optional.of(circuit), Optional.of(check));

        assertEquals(CircuitDescriber.gateNames(circuit).get(orGate.id()),
                report.topSuspect().orElseThrow().gateName());
    }

    @Test
    void onlyLooksAtGatesFeedingFailingOutputs() {
        final Circuit circuit = TutorTestCircuits.halfAdderWithOrForSum();
        final CheckResult check = TutorTestCircuits.check(circuit, TutorTestCircuits.HALF_ADDER_TABLE);

        assertEquals(1, FaultLocator.gatesFeedingFailingOutputs(circuit, check).size());
        assertTrue(locator.analyse(Optional.of(circuit), Optional.of(check)).suspects().stream()
                .noneMatch(s -> s.drives().contains("Cout")));
    }

    @Test
    void recognisesAMissingInversionOnAnInput() {
        final Circuit circuit = CircuitTestFactory.builder("a and not b")
                .input("A").input("B")
                .gate("y", GateType.AND, "A", "B")
                .output("Y", "y")
                .build();
        final CheckResult check = TutorTestCircuits.check(circuit, """
                inputs: A B
                outputs: Y
                0 0 | 0
                0 1 | 0
                1 0 | 1
                1 1 | 0
                """);

        final FaultReport.Suspect suspect = locator.analyse(Optional.of(circuit), Optional.of(check))
                .topSuspect().orElseThrow();

        assertEquals(FaultReport.FixKind.INPUT_INVERSION, suspect.fixKind());
        assertTrue(suspect.fixesAllRows());
    }

    @Test
    void searchesThroughSeveralLevelsOfGates() {
        final Circuit circuit = CircuitTestFactory.builder("full adder with a wrong carry gate")
                .input("A").input("B").input("Cin")
                .gate("x1", GateType.XOR, "A", "B")
                .gate("sum", GateType.XOR, "x1", "Cin")
                .gate("a1", GateType.AND, "A", "B")
                .gate("a2", GateType.OR, "x1", "Cin")
                .gate("cout", GateType.OR, "a1", "a2")
                .output("Sum", "sum").output("Cout", "cout")
                .build();
        final CheckResult check = TutorTestCircuits.check(circuit, """
                inputs: A B Cin
                outputs: Sum Cout
                0 0 0 | 0 0
                0 0 1 | 1 0
                0 1 0 | 1 0
                0 1 1 | 0 1
                1 0 0 | 1 0
                1 0 1 | 0 1
                1 1 0 | 0 1
                1 1 1 | 1 1
                """);

        final FaultReport report = locator.analyse(Optional.of(circuit), Optional.of(check));

        final FaultReport.Suspect suspect = report.topSuspect().orElseThrow();
        assertEquals(GateType.OR, suspect.type());
        assertTrue(suspect.fixesAllRows());
        assertEquals(List.of("Cout"), report.failingOutputs());
    }

    @Test
    void noticesInputsSharedByEveryFailingRow() {
        final Circuit circuit = CircuitTestFactory.builder("and instead of a")
                .input("A").input("B").input("C")
                .gate("y", GateType.AND, "A", "B")
                .output("Y", "y")
                .build();
        final CheckResult check = TutorTestCircuits.check(circuit, """
                inputs: A B C
                outputs: Y
                0 0 0 | 0
                0 0 1 | 0
                0 1 0 | 0
                0 1 1 | 0
                1 0 0 | 1
                1 0 1 | 1
                1 1 0 | 1
                1 1 1 | 1
                """);

        final FaultReport report = locator.analyse(Optional.of(circuit), Optional.of(check));

        assertEquals(List.of(new FaultReport.InputPattern("A", Logic.ONE),
                new FaultReport.InputPattern("B", Logic.ZERO)), report.inputPatterns());
    }

    @Test
    void tracesTheFirstFailingRowThroughTheSuspect() {
        final Circuit circuit = TutorTestCircuits.halfAdderWithOrForSum();
        final CheckResult check = TutorTestCircuits.check(circuit, TutorTestCircuits.HALF_ADDER_TABLE);

        final FaultReport.TracedRow row = locator.analyse(Optional.of(circuit), Optional.of(check))
                .firstFailingRow().orElseThrow();

        assertEquals(4, row.rowNumber());
        assertEquals(List.of(new FaultReport.InputPattern("A", Logic.ONE),
                new FaultReport.InputPattern("B", Logic.ONE)), row.inputs());
        assertEquals(List.of(Logic.ONE), row.gateOutputs());
    }

    @Test
    void reportsNothingForAPassingCircuit() {
        final Circuit circuit = CircuitTestFactory.halfAdder();
        final CheckResult check = TutorTestCircuits.check(circuit, TutorTestCircuits.HALF_ADDER_TABLE);

        assertSame(FaultReport.NONE, locator.analyse(Optional.of(circuit), Optional.of(check)));
        assertFalse(FaultReport.NONE.hasFindings());
    }

    @Test
    void reportsNothingWithoutACheck() {
        assertSame(FaultReport.NONE, locator.analyse(Optional.of(CircuitTestFactory.halfAdder()), Optional.empty()));
    }

    @Test
    void withoutTheCircuitItStillNamesTheFailingOutputs() {
        final CheckResult check = TutorTestCircuits.check(TutorTestCircuits.halfAdderWithOrForSum(),
                TutorTestCircuits.HALF_ADDER_TABLE);

        final FaultReport report = locator.analyse(Optional.empty(), Optional.of(check));

        assertEquals(List.of("Sum"), report.failingOutputs());
        assertTrue(report.suspects().isEmpty());
    }

    @Test
    void neverChangesTheStudentsCircuit() {
        final Circuit circuit = TutorTestCircuits.halfAdderWithOrForSum();
        final CheckResult check = TutorTestCircuits.check(circuit, TutorTestCircuits.HALF_ADDER_TABLE);

        locator.analyse(Optional.of(circuit), Optional.of(check));

        assertEquals(TutorTestCircuits.halfAdderWithOrForSum(), circuit);
    }

    @Test
    void offersEveryOtherTypeAndEachInputInversion() {
        final Gate gate = TutorTestCircuits.halfAdderWithOrForSum().gates().get(0);

        final List<FaultLocator.Mutation> mutations = FaultLocator.mutationsOf(gate);

        assertEquals(5 + 2, mutations.size());
        assertTrue(mutations.stream().noneMatch(m -> m.gate().type() == gate.type()
                && m.kind() == FaultReport.FixKind.GATE_TYPE));
    }
}

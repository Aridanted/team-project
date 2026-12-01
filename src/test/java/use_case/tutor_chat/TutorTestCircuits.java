package use_case.tutor_chat;

import entity.circuit.Circuit;
import entity.circuit.CircuitTestFactory;
import entity.circuit.GateType;
import entity.simulation.CircuitSimulator;
import entity.truthtable.CheckResult;
import entity.truthtable.TruthTable;
import entity.truthtable.TruthTableChecker;
import entity.truthtable.TruthTableTextFormat;

/** Small wrong circuits and their checks, shared by the tutor tests. */
final class TutorTestCircuits {

    static final String HALF_ADDER_TABLE = """
            inputs: A B
            outputs: Sum Cout
            0 0 | 0 0
            0 1 | 1 0
            1 0 | 1 0
            1 1 | 0 1
            """;

    private TutorTestCircuits() {
    }

    /** A half adder whose Sum uses an OR gate instead of an XOR: only row 4 fails. */
    static Circuit halfAdderWithOrForSum() {
        return CircuitTestFactory.builder("wrong half adder")
                .input("A").input("B")
                .gate("s", GateType.OR, "A", "B")
                .gate("c", GateType.AND, "A", "B")
                .output("Sum", "s").output("Cout", "c")
                .build();
    }

    static TruthTable table(String text) {
        try {
            return new TruthTableTextFormat().parse(text);
        } catch (Exception e) {
            throw new IllegalArgumentException(e);
        }
    }

    static CheckResult check(Circuit circuit, String table) {
        try {
            return new TruthTableChecker(new CircuitSimulator()).check(circuit, table(table));
        } catch (Exception e) {
            throw new IllegalArgumentException(e);
        }
    }
}

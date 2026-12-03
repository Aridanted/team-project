package use_case.tutor_chat;

import java.util.List;
import java.util.Optional;

import entity.circuit.GateType;
import entity.simulation.Logic;

/**
 * What {@link FaultLocator} found out about a failing circuit. It is only used to write hints, so
 * it says <em>where</em> the problem probably is, never what the corrected circuit looks like.
 *
 * @param failingOutputs   the outputs that are wrong in at least one row
 * @param inputPatterns    inputs that have the same value in every failing row, for example
 *                         "A = 1"; empty when the failing rows have nothing in common
 * @param suspects         gates whose change would fix or improve the circuit, most likely first
 * @param firstFailingRow  the first failing row, with the value each suspect produces there
 */
public record FaultReport(List<String> failingOutputs, List<InputPattern> inputPatterns,
                          List<Suspect> suspects, Optional<TracedRow> firstFailingRow) {

    /** No information: the circuit passes, or it could not be analysed. */
    public static final FaultReport NONE = new FaultReport(List.of(), List.of(), List.of(), Optional.empty());

    /**
     * Copies the lists so the report cannot change.
     */
    public FaultReport {
        failingOutputs = List.copyOf(failingOutputs);
        inputPatterns = List.copyOf(inputPatterns);
        suspects = List.copyOf(suspects);
    }

    /** @return true when there is something to tell the student */
    public boolean hasFindings() {
        return !failingOutputs.isEmpty();
    }

    /** @return the most likely faulty gate, if any */
    public Optional<Suspect> topSuspect() {
        return suspects.isEmpty() ? Optional.empty() : Optional.of(suspects.get(0));
    }

    /**
     * An input with the same value in every failing row.
     *
     * @param input the input label
     * @param value its value in every failing row
     */
    public record InputPattern(String input, Logic value) {
    }

    /** How a suspect gate could be changed; used only to word the hint, never shown as a fix. */
    public enum FixKind {
        /** Another gate type with the same inputs fixes the circuit. */
        GATE_TYPE,
        /** Adding or removing an inversion on one of the gate's inputs fixes the circuit. */
        INPUT_INVERSION
    }

    /**
     * A gate that is probably wrong.
     *
     * @param gateName      the gate's name as the AI sees it ({@code g1}, {@code g2}, ...)
     * @param type          the gate's current type
     * @param drives        the failing outputs this gate feeds
     * @param fixKind       what kind of change helps
     * @param fixesAllRows  true when a single change makes every row pass
     * @param rowsFixed     how many failing rows the best single change repairs
     */
    public record Suspect(String gateName, GateType type, List<String> drives, FixKind fixKind,
                          boolean fixesAllRows, int rowsFixed) {
        /**
         * Copies the list of outputs.
         */
        public Suspect {
            drives = List.copyOf(drives);
        }
    }

    /**
     * The first failing row, traced through the suspects.
     *
     * @param rowNumber   the row number as the student sees it (starting at 1)
     * @param inputs      "A = 1"-style assignments for the row
     * @param gateOutputs the value each suspect gate produces on this row, in suspect order
     */
    public record TracedRow(int rowNumber, List<InputPattern> inputs, List<Logic> gateOutputs) {
        /**
         * Copies the lists.
         */
        public TracedRow {
            inputs = List.copyOf(inputs);
            gateOutputs = List.copyOf(gateOutputs);
        }
    }
}

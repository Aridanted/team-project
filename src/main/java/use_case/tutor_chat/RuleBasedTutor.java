package use_case.tutor_chat;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import entity.circuit.GateType;
import entity.simulation.Logic;
import entity.truthtable.CheckResult;

/**
 * Provides rule-based hints from the latest circuit check result without giving full expressions.
 * Hint 1 is a gentle nudge, Hint 2 points at the failing part, and Hint 3 explains the concept.
 *
 * <p>When a {@link FaultReport} is available the hints get specific: Hint 1 mentions inputs shared
 * by every failing row, Hint 2 names the most likely faulty gate and what it outputs on the first
 * failing row, and Hint 3 explains how that gate type behaves and what kind of change to consider.
 */
public class RuleBasedTutor {

    private static final String PREFIX = "Offline Tutor (Rule-based): ";
    private static final int HINT_NUDGE = 1;
    private static final int HINT_FAULTY_PART = 2;
    private static final int HINT_CONCEPT = 3;

    /**
     * Generates an offline hint message for normal chat (no hint level).
     *
     * @param studentMsg the student's question or prompt
     * @param lastCheck the result of the most recent circuit check, if any
     * @return a rule-based hint string
     */
    public String generateOfflineResponse(String studentMsg, Optional<CheckResult> lastCheck) {
        return generateOfflineResponse(studentMsg, lastCheck, 0);
    }

    /**
     * Generates an offline hint message based on the student's message, last check result and hint level.
     *
     * @param studentMsg the student's question or prompt
     * @param lastCheck the result of the most recent circuit check, if any
     * @param hintLevel 0 for normal chat, 1 for a nudge, 2 for the faulty part, 3 for the concept
     * @return a rule-based hint string; each hint level gives a different message
     */
    public String generateOfflineResponse(String studentMsg, Optional<CheckResult> lastCheck, int hintLevel) {
        return generateOfflineResponse(studentMsg, lastCheck, hintLevel, FaultReport.NONE);
    }

    /**
     * Generates an offline hint that also uses what {@link FaultLocator} found.
     *
     * @param studentMsg the student's question or prompt
     * @param lastCheck the result of the most recent circuit check, if any
     * @param hintLevel 0 for normal chat, 1 for a nudge, 2 for the faulty part, 3 for the concept
     * @param diagnosis the suspects and input patterns; {@link FaultReport#NONE} when unknown
     * @return a rule-based hint string that never states the corrected circuit
     */
    public String generateOfflineResponse(String studentMsg, Optional<CheckResult> lastCheck, int hintLevel,
                                          FaultReport diagnosis) {
        final String topicNote = buildTopicNote(studentMsg);
        final Optional<CheckResult> check = lastCheck == null ? Optional.empty() : lastCheck;
        final FaultReport report = diagnosis == null ? FaultReport.NONE : diagnosis;
        return switch (hintLevel) {
            case HINT_NUDGE -> PREFIX + "Hint 1: " + nudge(check, report) + topicNote;
            case HINT_FAULTY_PART -> PREFIX + "Hint 2: " + faultyPart(check, report) + topicNote;
            case HINT_CONCEPT -> PREFIX + "Hint 3: " + concept(studentMsg, check, report);
            default -> normalChat(check, report, topicNote);
        };
    }

    private String normalChat(Optional<CheckResult> lastCheck, FaultReport report, String topicNote) {
        if (lastCheck.isEmpty()) {
            return "Offline Tutor: Run a check against the truth table first, "
                    + "then tell me which output row fails." + topicNote;
        }
        final CheckResult check = lastCheck.get();
        if (!check.allPassed()) {
            final int failing = check.totalRows() - check.passedRows();
            return PREFIX + failing + " of " + check.totalRows()
                    + " rows failed, on output(s) " + String.join(", ", check.failingOutputs()) + ". "
                    + "Inspect the inputs of the gates driving those outputs."
                    + patternNote(report) + topicNote;
        }
        return PREFIX + "Recent checks passed. "
                + "Ask about a specific gate or subcircuit if you want to explore further."
                + topicNote;
    }

    /** Hint 1: only says where to look first. */
    private String nudge(Optional<CheckResult> lastCheck, FaultReport report) {
        if (lastCheck.isEmpty()) {
            return "Start by running a check against your truth table. "
                    + "Then look for the output column that does not match.";
        }
        if (lastCheck.get().allPassed()) {
            return "Every row passes. Pick one output and explain to yourself why each input row gives that value.";
        }
        if (!report.inputPatterns().isEmpty()) {
            return "Some rows fail." + patternNote(report) + " What is different about your circuit in those rows?";
        }
        return "Some rows fail. Which output column is wrong, and in which rows? Start there.";
    }

    /** Hint 2: names the most likely faulty gate, or one failing row to trace. */
    private String faultyPart(Optional<CheckResult> lastCheck, FaultReport report) {
        if (lastCheck.isEmpty()) {
            return "I can't point at a row yet. Run the check, then trace the first failing row "
                    + "through your gates one at a time.";
        }
        final CheckResult check = lastCheck.get();
        if (check.allPassed()) {
            return "Nothing fails, so look at your gate choices: could any gate be removed "
                    + "or replaced without changing the table?";
        }
        if (report.topSuspect().isPresent() && report.firstFailingRow().isPresent()) {
            return suspectHint(report);
        }
        final CheckResult.RowResult row = check.failingRows().get(0);
        return (check.totalRows() - check.passedRows()) + " of " + check.totalRows()
                + " rows fail, on output(s) " + String.join(", ", check.failingOutputs()) + ". "
                + "Trace row " + (row.index() + 1) + " (" + describeInputs(check, row.inputs()) + ") "
                + "through the gates that drive " + String.join(", ", row.failingOutputs()) + ", "
                + "and compare each gate's output with what you expect.";
    }

    private String suspectHint(FaultReport report) {
        final FaultReport.Suspect suspect = report.topSuspect().orElseThrow();
        final FaultReport.TracedRow row = report.firstFailingRow().orElseThrow();
        final StringBuilder text = new StringBuilder("Look closely at ").append(suspect.gateName())
                .append(" (the ").append(gateName(suspect.type())).append(" gate feeding ")
                .append(String.join(", ", suspect.drives())).append("). ");
        if (!row.gateOutputs().isEmpty() && row.gateOutputs().get(0).isKnown()) {
            text.append("On row ").append(row.rowNumber()).append(" (").append(describePatterns(row.inputs()))
                    .append(") it outputs ").append(row.gateOutputs().get(0).symbol()).append(". ");
        }
        text.append("Is that the value ").append(String.join(", ", suspect.drives()))
                .append(" needs in that row?");
        if (report.suspects().size() > 1) {
            text.append(" If that gate looks right, check ").append(report.suspects().get(1).gateName())
                    .append(" next.");
        }
        return text.toString();
    }

    /** Hint 3: explains the idea behind the suspect gate, never the answer. */
    private String concept(String studentMsg, Optional<CheckResult> lastCheck, FaultReport report) {
        final Optional<FaultReport.Suspect> suspect = report.topSuspect();
        if (suspect.isPresent()) {
            final FaultReport.Suspect gate = suspect.get();
            final String change = gate.fixKind() == FaultReport.FixKind.GATE_TYPE
                    ? " Write down what " + gate.gateName() + " should output in each failing row, "
                            + "then ask which gate type behaves exactly like that."
                    : " The gate type may be fine: check whether each input of " + gate.gateName()
                            + " should be inverted (a NOT or a bubble) or not.";
            return article(gate.type()) + " " + gateName(gate.type()) + " gate " + behaviour(gate.type()) + "."
                    + change
                    + " Then re-run the check and see which rows still fail.";
        }
        final String topic = buildTopicNote(studentMsg).strip();
        final String idea = topic.isEmpty()
                ? "Every output is a function of the inputs: for each row of the table, decide which inputs "
                        + "make the output 1, then ask which gates can detect exactly that situation."
                : topic;
        final String next = lastCheck.isPresent() && !lastCheck.get().allPassed()
                ? " Then re-run the check and see which rows still fail."
                : " Then run the check to confirm it.";
        return idea + next;
    }

    /** @return " Every failing row has A = 1." or an empty string */
    private static String patternNote(FaultReport report) {
        if (report.inputPatterns().isEmpty()) {
            return "";
        }
        return " Every failing row has " + describePatterns(report.inputPatterns()) + ".";
    }

    private static String describePatterns(List<FaultReport.InputPattern> patterns) {
        final StringBuilder text = new StringBuilder();
        for (int i = 0; i < patterns.size(); i++) {
            if (i > 0) {
                // Not " and ": the safety filter treats "A = 1 and B" as a Boolean expression.
                text.append(", ");
            }
            text.append(patterns.get(i).input()).append(" = ").append(patterns.get(i).value().symbol());
        }
        return text.toString();
    }

    /** @return how the gate type is usually written, for example "XOR" */
    static String gateName(GateType type) {
        return switch (type) {
            case XOR_ONE -> "XOR (one-hot)";
            case XNOR_ONE -> "XNOR (one-hot)";
            default -> type.name();
        };
    }

    /** @return "An" for AND, OR, XOR and XNOR (read with a vowel sound), "A" otherwise */
    static String article(GateType type) {
        return switch (type) {
            case AND, OR, XOR, XNOR, XOR_ONE, XNOR_ONE -> "An";
            default -> "A";
        };
    }

    /** @return what the gate type does, in words */
    static String behaviour(GateType type) {
        return switch (type) {
            case AND -> "outputs 1 only when all of its inputs are 1";
            case OR -> "outputs 1 when at least one of its inputs is 1";
            case NAND -> "outputs 0 only when all of its inputs are 1";
            case NOR -> "outputs 1 only when all of its inputs are 0";
            case XOR -> "outputs 1 when an odd number of its inputs are 1";
            case XNOR -> "outputs 1 when an even number of its inputs are 1";
            case XOR_ONE -> "outputs 1 when exactly one of its inputs is 1";
            case XNOR_ONE -> "outputs 0 when exactly one of its inputs is 1";
            case NOT -> "outputs the opposite of its input";
            case BUFFER -> "passes its input through unchanged";
            default -> "combines its inputs";
        };
    }

    private String describeInputs(CheckResult check, List<Logic> inputs) {
        final List<String> labels = check.expected().inputLabels();
        final StringBuilder text = new StringBuilder();
        for (int i = 0; i < inputs.size(); i++) {
            if (i > 0) {
                text.append(", ");
            }
            final String label = i < labels.size() ? labels.get(i) : "input " + (i + 1);
            text.append(label).append(" is ").append(inputs.get(i).symbol());
        }
        return text.toString();
    }

    private String buildTopicNote(String studentMsg) {
        if (studentMsg == null || studentMsg.isBlank()) {
            return "";
        }
        final String lower = studentMsg.toLowerCase(Locale.ROOT);
        if (lower.contains("xor") || lower.contains("xnor")) {
            return " Trace when inputs differ versus match before checking downstream wires.";
        }
        if (lower.contains("mux") || lower.contains("select")) {
            return " Verify which data line is selected for each combination of selector bits.";
        }
        if (lower.contains("adder") || lower.contains("carry") || lower.contains("sum")) {
            return " Check a single bit position first and trace how carry propagates.";
        }
        return "";
    }
}

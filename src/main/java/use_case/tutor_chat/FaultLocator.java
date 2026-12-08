package use_case.tutor_chat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import entity.circuit.Circuit;
import entity.circuit.CircuitComponent;
import entity.circuit.Gate;
import entity.circuit.GateInput;
import entity.circuit.GateType;
import entity.circuit.InputPin;
import entity.circuit.OutputPin;
import entity.design.CircuitDescriber;
import entity.simulation.CircuitEvaluator;
import entity.simulation.Logic;
import entity.simulation.NotSimulatableException;
import entity.truthtable.CheckResult;
import entity.truthtable.LabelMismatchException;
import entity.truthtable.TruthTableChecker;

/**
 * Finds the gates that are probably wrong in a failing circuit, so the tutor can point at them.
 *
 * <p>The idea is <em>mutation-based fault localisation</em>: for each gate that feeds a failing
 * output, try every small change a student commonly gets wrong (another gate type with the same
 * inputs, or an inversion bubble added or removed on one input), simulate the changed circuit on
 * the whole expected truth table, and count how many failing rows the change repairs. Gates where
 * one change fixes every row are the strongest suspects. The fix itself is never reported, only
 * which gate to look at and what kind of change helps.
 *
 * <p>It also notices inputs that have the same value in every failing row ("it only fails when
 * A = 1") and traces the first failing row through the suspects.
 */
public final class FaultLocator {

    /** At most this many suspects are reported. */
    public static final int MAX_SUSPECTS = 3;
    /** Bigger circuits are not searched (each gate costs a few full truth-table checks). */
    public static final int MAX_GATES = 60;

    private static final String PROBE_PREFIX = "__probe";
    private static final List<GateType> BINARY_TYPES = List.of(
            GateType.AND, GateType.OR, GateType.NAND, GateType.NOR, GateType.XOR, GateType.XNOR);

    private final CircuitEvaluator evaluator;
    private final TruthTableChecker checker;

    /**
     * Creates a locator that simulates circuits with the given evaluator.
     *
     * @param evaluator the circuit simulator
     */
    public FaultLocator(CircuitEvaluator evaluator) {
        this.evaluator = Objects.requireNonNull(evaluator, "evaluator");
        this.checker = new TruthTableChecker(evaluator);
    }

    /**
     * Analyses the open circuit against its last check.
     *
     * @param circuit   the open circuit, if any
     * @param lastCheck the result of the last check, if any
     * @return what was found; {@link FaultReport#NONE} when nothing fails or nothing is open
     */
    public FaultReport analyse(Optional<Circuit> circuit, Optional<CheckResult> lastCheck) {
        if (lastCheck == null || lastCheck.isEmpty() || lastCheck.get().allPassed()) {
            return FaultReport.NONE;
        }
        final CheckResult check = lastCheck.get();
        final List<FaultReport.InputPattern> patterns = commonInputs(check);
        if (circuit == null || circuit.isEmpty() || !circuit.get().isSimulatable()
                || circuit.get().gates().size() > MAX_GATES) {
            return new FaultReport(check.failingOutputs(), patterns, List.of(), Optional.empty());
        }
        try {
            final List<Candidate> candidates = findSuspects(circuit.get(), check);
            final List<FaultReport.Suspect> suspects = candidates.stream().map(Candidate::suspect).toList();
            return new FaultReport(check.failingOutputs(), patterns, suspects,
                    Optional.of(trace(circuit.get(), check, candidates)));
        } catch (NotSimulatableException | LabelMismatchException | IllegalArgumentException e) {
            return new FaultReport(check.failingOutputs(), patterns, List.of(), Optional.empty());
        }
    }

    /** Inputs that have one value in every failing row but another value in some passing row. */
    static List<FaultReport.InputPattern> commonInputs(CheckResult check) {
        final List<CheckResult.RowResult> failing = check.failingRows();
        final List<FaultReport.InputPattern> patterns = new ArrayList<>();
        if (failing.size() < 2) {
            return patterns;
        }
        final List<String> labels = check.expected().inputLabels();
        for (int i = 0; i < labels.size(); i++) {
            final int index = i;
            final Logic value = failing.get(0).inputs().get(index);
            final boolean shared = value.isKnown()
                    && failing.stream().allMatch(row -> row.inputs().get(index) == value);
            final boolean informative = check.rows().stream()
                    .anyMatch(row -> row.passed() && row.inputs().get(index) != value);
            if (shared && informative) {
                patterns.add(new FaultReport.InputPattern(labels.get(index), value));
            }
        }
        return patterns;
    }

    private List<Candidate> findSuspects(Circuit circuit, CheckResult check)
            throws NotSimulatableException, LabelMismatchException {
        final Map<String, String> names = CircuitDescriber.gateNames(circuit);
        final Map<Gate, Set<String>> cone = gatesFeedingFailingOutputs(circuit, check);
        final int failingBefore = check.failingRows().size();
        final List<Candidate> candidates = new ArrayList<>();
        for (Map.Entry<Gate, Set<String>> entry : cone.entrySet()) {
            final Gate gate = entry.getKey();
            Candidate best = null;
            for (Mutation mutation : mutationsOf(gate)) {
                final CheckResult after = checker.check(replace(circuit, gate, mutation.gate()), check.expected());
                final int fixed = failingBefore - after.failingRows().size();
                if (fixed > 0 && (best == null || fixed > best.suspect().rowsFixed())) {
                    best = new Candidate(gate, new FaultReport.Suspect(names.get(gate.id()), gate.type(),
                            List.copyOf(entry.getValue()), mutation.kind(), after.allPassed(), fixed));
                }
            }
            if (best != null) {
                candidates.add(best);
            }
        }
        candidates.sort(Comparator.comparing((Candidate c) -> !c.suspect().fixesAllRows())
                .thenComparing(c -> -c.suspect().rowsFixed())
                .thenComparing(c -> c.suspect().gateName()));
        return candidates.size() > MAX_SUSPECTS ? candidates.subList(0, MAX_SUSPECTS) : candidates;
    }

    /** Every gate that any failing output depends on, with the failing outputs it feeds. */
    static Map<Gate, Set<String>> gatesFeedingFailingOutputs(Circuit circuit, CheckResult check) {
        final Map<Integer, Gate> driver = new HashMap<>();
        circuit.gates().forEach(gate -> driver.put(gate.outputNet(), gate));
        final Map<String, OutputPin> outputs = new HashMap<>();
        circuit.outputPins().forEach(pin -> outputs.put(pin.label().toLowerCase(Locale.ROOT), pin));
        final Map<Gate, Set<String>> cone = new LinkedHashMap<>();
        for (String label : check.failingOutputs()) {
            final OutputPin pin = outputs.get(label.toLowerCase(Locale.ROOT));
            if (pin != null) {
                collect(pin.net(), label, driver, cone);
            }
        }
        return cone;
    }

    private static void collect(int net, String output, Map<Integer, Gate> driver, Map<Gate, Set<String>> cone) {
        final Gate gate = driver.get(net);
        if (gate == null || !cone.computeIfAbsent(gate, g -> new LinkedHashSet<>()).add(output)) {
            return;
        }
        for (GateInput input : gate.inputs()) {
            collect(input.net(), output, driver, cone);
        }
    }

    /** The small changes a student commonly gets wrong on one gate. */
    static List<Mutation> mutationsOf(Gate gate) {
        final List<Mutation> mutations = new ArrayList<>();
        final List<GateType> types = gate.type().isUnary()
                ? List.of(GateType.NOT, GateType.BUFFER)
                : BINARY_TYPES;
        for (GateType type : types) {
            if (type != gate.type()) {
                mutations.add(new Mutation(new Gate(gate.id(), type, gate.inputs(), gate.outputNet(),
                        gate.location(), gate.facing()), FaultReport.FixKind.GATE_TYPE));
            }
        }
        if (!gate.type().isUnary()) {
            for (int i = 0; i < gate.inputs().size(); i++) {
                final List<GateInput> inputs = new ArrayList<>(gate.inputs());
                final GateInput original = inputs.get(i);
                inputs.set(i, new GateInput(original.net(), !original.negated()));
                mutations.add(new Mutation(new Gate(gate.id(), gate.type(), inputs, gate.outputNet(),
                        gate.location(), gate.facing()), FaultReport.FixKind.INPUT_INVERSION));
            }
        }
        return mutations;
    }

    private static Circuit replace(Circuit circuit, Gate original, CircuitComponent replacement) {
        final List<CircuitComponent> components = circuit.components().stream()
                .map(component -> component.id().equals(original.id()) ? replacement : component)
                .toList();
        return new Circuit(circuit.name(), components, circuit.wires(), circuit.netCount(), circuit.warnings());
    }

    /** Simulates the first failing row with a probe pin on each suspect's output. */
    private FaultReport.TracedRow trace(Circuit circuit, CheckResult check, List<Candidate> candidates)
            throws NotSimulatableException {
        final CheckResult.RowResult row = check.failingRows().get(0);
        final List<String> labels = check.expected().inputLabels();
        final List<FaultReport.InputPattern> assignments = new ArrayList<>();
        for (int i = 0; i < labels.size(); i++) {
            assignments.add(new FaultReport.InputPattern(labels.get(i), row.inputs().get(i)));
        }
        if (candidates.isEmpty()) {
            return new FaultReport.TracedRow(row.index() + 1, assignments, List.of());
        }
        final List<CircuitComponent> components = new ArrayList<>(circuit.components());
        for (int i = 0; i < candidates.size(); i++) {
            final Gate gate = candidates.get(i).gate();
            components.add(new OutputPin(PROBE_PREFIX + i, PROBE_PREFIX + i, gate.outputNet(),
                    gate.location(), gate.facing()));
        }
        final Circuit probed = new Circuit(circuit.name(), components, circuit.wires(),
                circuit.netCount(), circuit.warnings());
        final Map<String, Logic> values = evaluator.evaluate(probed, inputsByCircuitLabel(circuit, labels, row));
        final List<Logic> gateOutputs = new ArrayList<>();
        for (int i = 0; i < candidates.size(); i++) {
            gateOutputs.add(values.getOrDefault(PROBE_PREFIX + i, Logic.UNKNOWN));
        }
        return new FaultReport.TracedRow(row.index() + 1, assignments, gateOutputs);
    }

    private static Map<String, Logic> inputsByCircuitLabel(Circuit circuit, List<String> labels,
                                                           CheckResult.RowResult row) {
        final Map<String, String> byLower = new HashMap<>();
        for (InputPin pin : circuit.inputPins()) {
            byLower.put(pin.label().toLowerCase(Locale.ROOT), pin.label());
        }
        final Map<String, Logic> inputs = new HashMap<>();
        for (int i = 0; i < labels.size(); i++) {
            inputs.put(byLower.getOrDefault(labels.get(i).toLowerCase(Locale.ROOT), labels.get(i)),
                    row.inputs().get(i));
        }
        return inputs;
    }

    /** One changed gate and what kind of change it is. */
    record Mutation(Gate gate, FaultReport.FixKind kind) {
    }

    /** A suspect together with the gate it names. */
    private record Candidate(Gate gate, FaultReport.Suspect suspect) {
    }
}

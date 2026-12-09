# LogiCoach

A desktop study companion for students learning digital logic. Open the circuit you built in
Logisim, write down how it should behave, and see exactly which cases it gets wrong. Then get
hints from an AI tutor that guides you without giving the answer, or have the app build a
working example circuit from a plain-English description.

![Workspace showing a half-adder with all four truth-table rows passing](docs/images/circuit-tab.png)

## Team Information

### Team Members

- Aryan Pournajafian: open and check a circuit; save and load expected truth tables
- Thi Vinh Duy (Alice) Nguyen: AI settings (API key and connection test); the shared circuit JSON format used by the tutor and builder; the main window and Workspace layout
- Hai Yen (Ivy) Mai: AI tutor chat
- Arian Mahlooji: AI circuit builder

---

## Project Description

### Domain

**Education** (introductory digital logic).

Students in a first digital logic course build circuits in Logisim, a free circuit simulator, and
must make each circuit match a truth table. When a circuit is wrong it is hard to see *where* it
is wrong, and help is only available in office hours. LogiCoach reads the student's circuit file,
compares it row by row with the truth table the student expects, and highlights each failing case
and output. An AI tutor that can see the circuit and its failing rows then asks guiding questions
and gives graded hints, but never the full solution. Students can also describe a circuit in words
("an alarm that sounds when exactly one door is open") and get a working circuit they can open in
Logisim and study. LogiCoach is a learning tool: it does not solve graded labs.

---

## User Stories

### User Story 1: Check my circuit (Aryan)
As a student, I want to open my Logisim circuit and check it against the truth table I expect, so
that I can see exactly which rows of my circuit are wrong. I also want to save that truth table
and load it later, so I don't have to type it again.

### User Story 2: Connect the AI (Alice)
As a student, I want to enter my AI API keys once, choose which AI to try first, and test the
connection, so that the tutor and the circuit builder work every time I open the app, and keep
working even when one AI service is down.

### User Story 3: Get unstuck (Ivy)
As a student with a failing circuit, I want to chat with a tutor that knows my circuit and nudges
me without giving the answer, so that I learn to fix it myself.

### User Story 4: See an example (Arian)
As a student, I want to describe a circuit in plain English and get a working circuit I can open
in Logisim, so that I can study how it is built.

---

## Use Cases

### Use Case 1: Open a circuit (Aryan)
**Main flow**
1. The student chooses a Logisim circuit file.
2. The app shows the circuit's drawing, its name, and how many inputs, outputs and gates it has.
3. The app lists any problems it noticed that do not stop it from working (for example an
   unconnected gate input, or a pin with no label, which it names automatically).

**Alternative flows**
- The file is not a Logisim circuit, has two pins with the same label, or has two parts driving
  the same wire: the app explains the problem and keeps the previously open circuit.
- The circuit contains parts the app cannot simulate (flip-flops, clocks, subcircuits, ...): the
  circuit is shown with those parts marked, and the app explains what to use instead.

### Use Case 2: Check a circuit against a truth table (Aryan)
**Main flow**
1. With a circuit open, the student types the truth table they expect: the input names, the
   output names, and one row per input combination. An output may be "don't care".
2. The student asks the app to check.
3. The app shows every row with the expected and actual outputs, marks it pass or fail, names the
   failing outputs, and summarises, for example "3/4 rows pass. Failing outputs: Sum."

**Alternative flows**
- No circuit is open: the app asks the student to open one first.
- The table is malformed: the app names the line and the problem.
- The table's input or output names do not match the circuit's pins: the app lists both.
- The circuit cannot be simulated (unsupported parts or a feedback loop): the app says why.

### Use Case 3: Save and load an expected truth table (Aryan)
**Main flow**
1. The student saves the truth table they typed to a file of their choice.
2. Later, the student loads that file, and the table appears ready to check.

**Alternative flows**
- The table has a mistake: the app refuses to save it and says which line to fix.
- The file cannot be read or written: the app says so and nothing changes.

### Use Case 4: Set up the AI connection (Alice)
**Main flow**
1. The student enters an API key for Claude (recommended), Gemini or ChatGPT, picks which provider
   to try first, and saves. The settings take effect immediately and are remembered next time.
2. The student tests the connection and sees "Connected" or a plain explanation of what failed.
3. The tutor sends the current circuit as compact JSON. The builder sends a plain-English
   description and receives a circuit design as JSON. Both try providers in the chosen order.

**Alternative flows**
- No key: the tutor switches to offline hints with an "Offline" badge.
- Connection fails: the app names the cause (wrong key, no internet, too many requests, ...)
  without ever showing the key.
- A provider fails during use: the app automatically tries the next one.

### Use Case 5: Chat with the tutor (Ivy)
**Main flow**
1. After checking a circuit, the student asks the tutor a question or presses Hint 1, 2 or 3.
2. LogiCoach works out which gates are probably wrong (see below) and gives that to the tutor.
3. The tutor answers with a guiding question or hint that refers to the student's circuit and
   failing rows, never with the full corrected circuit or expression.
4. The student can save the chat to a file and open it again later.

**Alternative flows**
- The AI is unavailable: an offline tutor gives rule-based hints, and an "Offline" badge shows.
- No circuit is open: the tutor answers general digital logic questions.
- The student presses a hint they have not unlocked: hints unlock in order (Hint 2 after Hint 1,
  Hint 3 after Hint 2) for each circuit, and the app says which hint to try first.
- The AI's reply gives the answer away: that sentence is replaced with a guiding question.

**How the tutor finds the faulty gate (`FaultLocator`).** For every gate that feeds a failing
output, LogiCoach tries each small change students commonly get wrong (another gate type with the
same inputs, or adding/removing an inversion on one input), simulates the changed circuit on the
whole expected truth table, and counts how many failing rows the change repairs. Gates where one
change fixes every row are the strongest suspects. It also notices inputs shared by every failing
row ("every failing row has A = 1") and traces the first failing row through the suspect. Hint 1
uses only the patterns, Hint 2 names the gate and what it outputs on that row, and Hint 3 explains
how that gate type behaves. The fix itself is never shown.

**How the tutor avoids giving the answer (`AnswerLeakDetector`).** Instead of blocking anything
that looks like a formula, the safety filter reads the usual Boolean notations (`A & B`, `A AND B`,
`AB`, `A'B + AB'`, `¬A`, `A ⊕ B`, ...), parses each candidate with the project's expression
parser and evaluates it on the student's expected truth table. A sentence is removed only when its
expression produces an output column exactly, so explanations such as "an OR gate gives A OR B"
still reach the student.

### Use Case 6: Build a circuit from a description (Arian)
**Main flow**
1. The student describes a circuit in plain English.
2. The app shows the generated circuit, its truth table, and a short explanation.
3. The student saves it as a Logisim file, or makes it the current circuit to check and discuss.

**Alternative flows**
- The description is blank or exceeds 500 characters: the app displays
  a validation message without requesting a design.
- Generation fails, the design is invalid, simulation fails, or a supplied
  expression disagrees with the simulated outputs: the app makes up to
  three build attempts, then reports an error.

The build use case validates the generated design, assembles it into a circuit,
and computes its truth table. It checks any supplied output expressions against
the simulated results and allows up to two retries after the first attempt.

The AI design generator requests a circuit in the shared JSON format with a
short explanation and optional output expressions. It reads the circuit using
`CircuitJsonCodec` and passes the explanation through to the Builder state.
Tests use `FakeLlmClient`.

The Logisim circuit writer positions components by depth, routes wires to their
ports, and exports a `.circ` file. Round-trip tests reload the exported circuit
and compare its truth table with the original. Exported files include the
toolbar tools needed to interact with the circuit in Logisim-evolution.

The Swing Builder tab accepts a description and builds the circuit in the
background. It displays a circuit preview, an explanation, and the simulated
truth table.

"Save as .circ" exports the built circuit, reloads the file, and compares its
complete truth table with the original before reporting success.

"Use as current circuit" loads the built circuit into Workspace for checking
and tutor discussion.

---

## Minimal Viable Product (MVP)

| Team Member | MVP Use Case | Status |
|-------------|--------------|--------|
| Aryan | Use Cases 1, 2 and 3: open, check, save and load | Done |
| Alice | Use Case 4: AI connection | Done: AI settings and shared client infrastructure in PR #5; Claude and ChatGPT provider support in PR #28. |
| Ivy | Use Case 5: tutor chat | Done: basic AI chat in PR #5; graded hints, answer filtering, and offline tutor in PR #25; faulty-gate finder, improved filtering, hint unlocking, and saved chats in PR #31. |
| Arian | Use Case 6: build from a description | Done: Boolean expression parser in PR #20; build use case in PR #22; AI design generator in PR #23; Logisim export in PR #26; Swing Builder, preview, verified saving, and Workspace transfer in PR #27. |
---

## Entities

Class diagram: [`docs/diagrams/entities.puml`](docs/diagrams/entities.puml)
([PNG](docs/diagrams/entities.png)).

### Entity 1: Circuit
- **Instance variables:** `name`, `components`, `wires`, `netCount`, `warnings`.
- **Methods:** `inputPins()`, `outputPins()`, `gates()`, `isSimulatable()`.
- Immutable and independent of any file format.

### Entity 2: CircuitComponent (sealed)
- **Kinds:** `InputPin`, `OutputPin`, `Constant`, `Gate`, `UnsupportedComponent`.
- **Methods (all kinds):** `id()`, `location()`, `facing()`, `inputNets()`, `drivenNet()`.
- A `Gate` has a `GateType` (AND, OR, NAND, NOR, XOR, XNOR, NOT, BUFFER, ...) and its inputs.

### Entity 3: Logic
- **Values:** `ZERO`, `ONE`, `UNKNOWN` (floating, or "don't care").
- **Methods:** `not()`, `isKnown()`.

### Entity 4: TruthTable and CheckResult
- **TruthTable:** `inputLabels`, `outputLabels`, `rows` (input values, output values).
- **CheckResult:** the expected table and one `RowResult` per row; `passedRows()`, `allPassed()`,
  `failingOutputs()`.

### Entity 5: CircuitDesign (Alice)
- **Instance variables:** `name`, `inputs`, `outputs`, `gates` (`GateSpec`: id, type, inputs),
  `connections`. The JSON shape the AI reads and writes; see
  [`docs/circuit-json.md`](docs/circuit-json.md).

### Entity 6: AiSettings (Alice)
- **Instance variables:** `providerOrder` (which AI to try first), `apiKeys` (one per provider).
- **Methods:** `apiKey(provider)`, `defaults()`.

### Domain services
- `CircuitSimulator`, `TruthTableChecker` and `TruthTableGenerator` compute a circuit's outputs,
  compare a circuit with a table, and list a circuit's full table.
- `entity.expression` parses and evaluates Boolean expressions such as `A & !B | C` and reports syntax errors with zero-based character positions.

---

## API Usage

**API Name:** Anthropic Claude API (recommended, tried first by default), Google Gemini API and
OpenAI ChatGPT API (fallbacks, in the order the student picks in Settings)

**Documentation:** [Claude API](https://docs.anthropic.com/en/api/messages) ·
[Gemini API](https://ai.google.dev/gemini-api/docs) ·
[OpenAI API](https://platform.openai.com/docs/api-reference/chat)

**How it is used in the program:**
- The tutor sends the student's circuit (as JSON), the failing rows and the chat so far, and gets
  back a short guiding reply.
- The circuit builder sends a plain-English description and gets back a circuit design as JSON,
  which the app then verifies itself before showing it.
- Settings stores the key and tests the connection with a tiny request.

**Status:** Claude, Gemini and ChatGPT clients are implemented by Alice and tested with fake HTTP
responses. Tests never call the network. Real calls with a key (no keys are stored in the repo):

| Provider | Default model | Settings "Test connection" | Builder request |
|----------|---------------|----------------------------|-----------------|
| Claude | `claude-haiku-5-5` | Passed | Passed: half-adder |
| Gemini | `gemini-3.5-flash-lite` | Passed | Passed: half-adder |
| ChatGPT | `gpt-4o-mini` | Passed | Passed: half-adder |

On November 25, 2026, Arian successfully tested Settings connections and
half-adder generation with Claude, Gemini and OpenAI. All three generated
the correct Sum and Cout outputs for all four input combinations.


Claude Haiku 5.5 and Gemini 3.5 Flash-Lite do not take `temperature`, and both think before
replying, so their clients never send `temperature` and always allow enough output tokens.
`gemini-2.5-flash-lite` is no longer offered to new Gemini keys (issue #15).

**Data persistence:**
- **Expected truth tables (Use Case 3):** saved to and loaded from `.txt`
  files, preserving the student's original text and comments. Tables are
  validated before saving.
- **AI settings (Use Case 4):** API keys and provider order are stored
  locally in `data/settings.json` and restored across application restarts.
- **Tutor conversations (Use Case 5):** saved to and loaded from JSON
  files so students can reopen previous conversations.
- **Generated circuits (Use Case 6):** exported as Logisim `.circ` files.
  The app reloads each exported file and compares its complete truth table
  with the original circuit before reporting verified success.
- **Workspace downloads (supporting Use Cases 1, 2, and 5):** students can
  export the circuit drawing as `.png`, check results as `.csv`, and the
  displayed chat as `.txt`. These exports provide copies of the displayed
  information rather than restoring the complete Workspace session.

The current Workspace circuit, latest check result, and latest successfully
built circuit are held in memory. They are not automatically restored after
restarting the application. The project uses file-based persistence rather
than a database.

---

## Design Diagrams

### UML Class Diagram
Check a circuit, layer by layer ([source](docs/diagrams/check-circuit-classes.puml)):

![Check circuit classes](docs/diagrams/check-circuit-classes.png)

### Sequence Diagrams
Student presses Check ([source](docs/diagrams/check-circuit-sequence.puml)):

![Check circuit sequence](docs/diagrams/check-circuit-sequence.png)

---

## How to Run

Requirements: JDK 21 or newer (`java -version`) and Maven 3.9+ (`mvn -v`), or IntelliJ.

```bash
mvn compile exec:java   # launch the app
mvn verify              # Checkstyle + every test (CI runs this on each pull request)
```

Try it: open `src/test/resources/circuits/half_adder.circ`, Try it: open `src/test/resources/circuits/half_adder.circ`, paste the
following expected table into Workspace, and press **Check**:

```text
inputs: A, B
outputs: Cout, Sum
0 0 | 0 0
0 1 | 0 1
1 0 | 0 1
1 1 | 1 0
```

All four rows should pass.

For AI features, open **Settings**, enter a supported provider's API key,
save the settings, and test the connection. Circuit checking works
without an API key; the tutor also supports offline hints.

Optional environment variables (for the AI features): `ANTHROPIC_API_KEY`, `GEMINI_API_KEY`,
`OPENAI_API_KEY` (and `ANTHROPIC_MODEL`, `GEMINI_MODEL`, `OPENAI_MODEL` to change the model),
`LOGICOACH_DATA_DIR`. Never commit keys.

---

## Final Presentation

[Download the final presentation](docs/LogiCoach_Presentation.pptx)

## Notes

- **New to the code? Read [`docs/code-guide.md`](docs/code-guide.md) first.** It lists the ten
  files that matter and a checklist for adding a use case.
- **Architecture:** Clean Architecture with one package per layer:
  `view -> interface_adapter -> use_case -> entity`
  and `data_access -> use_case -> entity`.
  `app.AppBuilder` wires the concrete implementations.
  `DependencyRuleTest` fails the build if a layer imports something it must not.
- **Code quality:** Checkstyle (`checkstyle.xml`) runs in `mvn verify` and in CI.
- **Design choices** and their reasons: [`docs/design-decisions.md`](docs/design-decisions.md).
  **Who builds what:** [`docs/team-plan.md`](docs/team-plan.md).
- **Workflow:** nobody pushes to `main`. One branch and one pull request per issue
  (`Closes #N`), two approving reviews (see [`TeamContract.md`](TeamContract.md)), CI green. See
  [`.github/pull_request_template.md`](.github/pull_request_template.md).

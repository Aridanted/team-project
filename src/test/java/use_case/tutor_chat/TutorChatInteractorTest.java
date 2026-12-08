package use_case.tutor_chat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import entity.circuit.Circuit;
import entity.circuit.CircuitTestFactory;
import entity.truthtable.CheckResult;
import entity.truthtable.TruthTable;
import entity.tutor.ChatMessage;
import entity.tutor.Conversation;

class TutorChatInteractorTest {

    private static final class FakeSession implements TutorChatDataAccessInterface {
        private Circuit circuit;
        private CheckResult lastCheck;
        private Conversation conversation = Conversation.empty();
        private int hintLevelReached;

        @Override
        public Optional<Circuit> getCurrentCircuit() {
            return Optional.ofNullable(circuit);
        }

        @Override
        public Optional<CheckResult> getLastCheck() {
            return Optional.ofNullable(lastCheck);
        }

        @Override
        public Conversation getConversation() {
            return conversation;
        }

        @Override
        public void saveConversation(Conversation updatedConversation) {
            this.conversation = updatedConversation;
        }

        @Override
        public int getHintLevelReached() {
            return hintLevelReached;
        }

        @Override
        public void setHintLevelReached(int level) {
            this.hintLevelReached = level;
        }
    }

    /** Replies with scripted text, or fails when {@code failure} is set. */
    private static final class FakeTutor implements TutorGateway {
        private final List<TutorRequest> requests = new ArrayList<>();
        private String reply = "What does an XOR gate output when both inputs are 1?";
        private String failure;

        @Override
        public String reply(TutorRequest request) throws TutorUnavailableException {
            requests.add(request);
            if (failure != null) {
                throw new TutorUnavailableException(failure);
            }
            return reply;
        }
    }

    private static final class CapturingPresenter implements TutorChatOutputBoundary {
        private TutorChatOutputData success;
        private String error;

        @Override
        public void prepareSuccessView(TutorChatOutputData outputData) {
            success = outputData;
        }

        @Override
        public void prepareFailView(String errorMessage) {
            error = errorMessage;
        }
    }

    private final FakeSession session = new FakeSession();
    private final FakeTutor tutor = new FakeTutor();
    private final CapturingPresenter presenter = new CapturingPresenter();
    private final TutorChatInteractor interactor = new TutorChatInteractor(session, tutor, presenter);

    @Test
    void sendsQuestionAndSavesBothMessages() {
        interactor.send(new TutorChatInputData("  Why is Sum wrong?  "));

        assertNull(presenter.error);
        assertEquals(
                List.of(
                        new TutorChatOutputData.ChatLine(true, "Why is Sum wrong?"),
                        new TutorChatOutputData.ChatLine(false, tutor.reply)
                ),
                presenter.success.messages()
        );
        assertEquals(
                List.of(ChatMessage.fromStudent("Why is Sum wrong?"), ChatMessage.fromTutor(tutor.reply)),
                session.conversation.messages()
        );
    }

    @Test
    void givesTheTutorTheCircuitTheCheckAndTheWholeChat() {
        session.circuit = CircuitTestFactory.halfAdder();
        session.lastCheck = new CheckResult(
                new TruthTable(List.of("A"), List.of("Y"), List.of()),
                List.of()
        );
        session.conversation = Conversation.empty()
                .append(ChatMessage.fromStudent("Hi"))
                .append(ChatMessage.fromTutor("Hello!"));

        interactor.send(new TutorChatInputData("Help"));

        final TutorRequest request = tutor.requests.get(0);
        assertSame(session.circuit, request.circuit().orElseThrow());
        assertSame(session.lastCheck, request.lastCheck().orElseThrow());
        assertEquals(
                List.of(
                        ChatMessage.fromStudent("Hi"),
                        ChatMessage.fromTutor("Hello!"),
                        ChatMessage.fromStudent("Help")
                ),
                request.conversation().messages()
        );
        assertEquals(4, session.conversation.messages().size());
    }

    @Test
    void worksWithoutACircuit() {
        interactor.send(new TutorChatInputData("What is a NAND gate?"));

        assertTrue(tutor.requests.get(0).circuit().isEmpty());
        assertTrue(tutor.requests.get(0).lastCheck().isEmpty());
        assertNull(presenter.error);
    }

    @Test
    void rejectsEmptyMessage() {
        interactor.send(new TutorChatInputData("   "));

        assertEquals("Message cannot be empty!", presenter.error);
        assertTrue(tutor.requests.isEmpty());
    }

    @Test
    void rejectsNullMessage() {
        interactor.send(new TutorChatInputData(null));

        assertEquals("Message cannot be empty!", presenter.error);
    }

    @Test
    void rejectsTooLongMessage() {
        interactor.send(new TutorChatInputData("a".repeat(TutorChatInteractor.MAX_MESSAGE_LENGTH + 1)));

        assertTrue(presenter.error.startsWith("Message is too long"));
        assertTrue(tutor.requests.isEmpty());
    }

    @Test
    void acceptsMessageOfMaximumLength() {
        interactor.send(new TutorChatInputData("a".repeat(TutorChatInteractor.MAX_MESSAGE_LENGTH)));

        assertNull(presenter.error);
    }

    @Test
    void keepsConversationWhenTutorIsUnavailable() {
        tutor.failure = "No AI key is set. Add one in the Settings tab.";

        interactor.send(new TutorChatInputData("Hello?"));

        assertEquals("The tutor could not answer: No AI key is set. Add one in the Settings tab.", presenter.error);
        assertTrue(session.conversation.isEmpty());
        assertNull(presenter.success);
    }

    @Test
    void treatsBlankReplyAsFailure() {
        tutor.reply = "  ";

        interactor.send(new TutorChatInputData("Hello?"));

        assertEquals("The tutor could not answer: the reply was empty.", presenter.error);
        assertTrue(session.conversation.isEmpty());
    }

    @Test
    void clearForgetsConversation() {
        interactor.send(new TutorChatInputData("Hello?"));

        interactor.clear();

        assertTrue(session.conversation.isEmpty());
        assertEquals(List.of(), presenter.success.messages());
    }

    @Test
    void fallbackGatewayAnswersWhenOnlineTutorIsDown() {
        tutor.failure = "Primary offline";
        final FallbackTutorGateway fallback = new FallbackTutorGateway(tutor, new RuleBasedTutor());
        final TutorChatInteractor fallbackInteractor = new TutorChatInteractor(session, fallback, presenter);
        session.hintLevelReached = 1;

        fallbackInteractor.send(new TutorChatInputData("How does an XOR gate work?", 2));

        assertNull(presenter.error);
        assertEquals(2, presenter.success.messages().size());
        assertTrue(presenter.success.messages().get(1).text().startsWith("Offline Tutor"));
    }

    @Test
    void offlineReplyIsMarkedOfflineInTheConversationAndTheOutput() {
        tutor.failure = "Primary offline";
        final TutorChatInteractor fallbackInteractor = new TutorChatInteractor(
                session, new FallbackTutorGateway(tutor, new RuleBasedTutor()), presenter);

        fallbackInteractor.send(new TutorChatInputData("Help", 1));

        assertTrue(presenter.success.messages().get(1).offline());
        assertEquals(false, presenter.success.messages().get(0).offline());
        assertTrue(session.conversation.messages().get(1).offline());
    }

    @Test
    void onlineReplyIsNotMarkedOffline() {
        interactor.send(new TutorChatInputData("Help"));

        assertEquals(false, presenter.success.messages().get(1).offline());
    }

    @Test
    void hintLevelReachesTheGatewayRequest() {
        session.hintLevelReached = 2;
        interactor.send(new TutorChatInputData("Help", 3));

        assertEquals(3, tutor.requests.get(0).hintLevel());
    }

    @Test
    void hintLevelChangesWhatTheTutorIsAsked() {
        interactor.send(new TutorChatInputData("Why is Sum wrong?", 1));

        final List<ChatMessage> sent = tutor.requests.get(0).conversation().messages();
        assertTrue(sent.get(sent.size() - 1).text().contains("Hint 1"));
        assertEquals(ChatMessage.fromStudent("Why is Sum wrong?"), session.conversation.messages().get(0));
    }

    @Test
    void hintTwoIsLockedUntilHintOneWasUsed() {
        interactor.send(new TutorChatInputData("Help", 2));

        assertTrue(presenter.error.contains("Try Hint 1 first"));
        assertTrue(tutor.requests.isEmpty());
        assertTrue(session.conversation.isEmpty());
    }

    @Test
    void hintsUnlockOneAfterAnother() {
        interactor.send(new TutorChatInputData("Help", 1));
        assertEquals(2, presenter.success.hintsUnlocked());

        interactor.send(new TutorChatInputData("More", 2));
        assertEquals(3, presenter.success.hintsUnlocked());
        assertEquals(2, session.hintLevelReached);
    }

    @Test
    void normalChatAndRepeatedHintsDoNotUnlockMore() {
        interactor.send(new TutorChatInputData("Help"));
        assertEquals(1, presenter.success.hintsUnlocked());

        interactor.send(new TutorChatInputData("Help", 1));
        interactor.send(new TutorChatInputData("Again", 1));
        assertEquals(2, presenter.success.hintsUnlocked());
    }

    @Test
    void aFailedReplyDoesNotUnlockTheNextHint() {
        tutor.failure = "down";

        interactor.send(new TutorChatInputData("Help", 1));

        assertEquals(0, session.hintLevelReached);
    }

    @Test
    void theTutorIsToldWhichGateIsProbablyWrong() {
        session.circuit = TutorTestCircuits.halfAdderWithOrForSum();
        session.lastCheck = TutorTestCircuits.check(session.circuit, TutorTestCircuits.HALF_ADDER_TABLE);

        interactor.send(new TutorChatInputData("Why is Sum wrong?"));

        assertEquals(entity.circuit.GateType.OR,
                tutor.requests.get(0).diagnosis().topSuspect().orElseThrow().type());
    }

    @Test
    void anAnswerForTheCheckedTableIsRemovedButSafeTextIsKept() {
        session.circuit = TutorTestCircuits.halfAdderWithOrForSum();
        session.lastCheck = TutorTestCircuits.check(session.circuit, TutorTestCircuits.HALF_ADDER_TABLE);
        tutor.reply = "Your OR gate gives A OR B. The fix is Sum = A ^ B.";

        interactor.send(new TutorChatInputData("Just tell me"));

        final String shown = presenter.success.messages().get(1).text();
        assertTrue(shown.startsWith("Your OR gate gives A OR B."), shown);
        assertFalse(shown.contains("A ^ B"), shown);
    }

    @Test
    void refreshShowsTheHintsUnlockedForTheCircuitOpenNow() {
        session.conversation = Conversation.empty().append(ChatMessage.fromStudent("Help"));
        session.hintLevelReached = 0;

        interactor.refresh();

        assertEquals(1, presenter.success.hintsUnlocked());
        assertEquals(1, presenter.success.messages().size());
    }

    @Test
    void openingAnotherCircuitLocksHintTwoAndThreeOnTheScreenAgain() {
        final data_access.session.InMemorySessionStore store = new data_access.session.InMemorySessionStore();
        final interface_adapter.tutor_chat.TutorChatViewModel viewModel =
                new interface_adapter.tutor_chat.TutorChatViewModel();
        final TutorChatInteractor real = new TutorChatInteractor(store, tutor,
                new interface_adapter.tutor_chat.TutorChatPresenter(viewModel));
        store.setCurrentCircuit(CircuitTestFactory.halfAdder());
        real.send(new TutorChatInputData("Help", 1));
        real.send(new TutorChatInputData("More", 2));
        assertEquals(3, viewModel.getState().getHintsUnlocked());

        store.setCurrentCircuit(CircuitTestFactory.fullAdder());
        real.refresh();

        assertEquals(1, viewModel.getState().getHintsUnlocked());
    }
}

package use_case.tutor_chat;

import java.util.Objects;

import entity.simulation.CircuitSimulator;
import entity.truthtable.CheckResult;
import entity.tutor.ChatMessage;
import entity.tutor.Conversation;

/**
 * Validates the student's message, asks the tutor for a reply with the open circuit and its last
 * check as context, filters the reply so it never gives the answer away, and saves the conversation.
 * Falling back to the offline tutor is the gateway's job (see {@code FallbackTutorGateway}).
 *
 * <p>Before asking, it runs {@link FaultLocator} so both the AI and the offline tutor know which
 * gates are probably wrong. Hints unlock in order: Hint 2 only after Hint 1 on the same circuit,
 * Hint 3 only after Hint 2, so the student tries the smaller nudge first.
 */
public final class TutorChatInteractor implements TutorChatInputBoundary {

    public static final int MAX_MESSAGE_LENGTH = 500;

    private final TutorChatDataAccessInterface session;
    private final TutorGateway tutor;
    private final TutorChatOutputBoundary presenter;
    private final TutorSafetyFilter safetyFilter;
    private final FaultLocator faultLocator;

    /**
     * Constructs a TutorChatInteractor with the default safety filter.
     *
     * @param session the tutor session data access
     * @param tutor the tutor gateway
     * @param presenter the output boundary presenter
     */
    public TutorChatInteractor(
            TutorChatDataAccessInterface session,
            TutorGateway tutor,
            TutorChatOutputBoundary presenter
    ) {
        this(session, tutor, presenter, new TutorSafetyFilter());
    }

    /**
     * Constructs a TutorChatInteractor with a custom safety filter and the standard fault locator.
     *
     * @param session the tutor session data access
     * @param tutor the tutor gateway
     * @param presenter the output boundary presenter
     * @param safetyFilter the safety filter for tutor replies
     */
    public TutorChatInteractor(
            TutorChatDataAccessInterface session,
            TutorGateway tutor,
            TutorChatOutputBoundary presenter,
            TutorSafetyFilter safetyFilter
    ) {
        this(session, tutor, presenter, safetyFilter, new FaultLocator(new CircuitSimulator()));
    }

    /**
     * Constructs a TutorChatInteractor with a custom safety filter.
     *
     * @param session the tutor session data access
     * @param tutor the tutor gateway
     * @param presenter the output boundary presenter
     * @param safetyFilter the safety filter for tutor replies
     * @param faultLocator finds the gates that are probably wrong
     */
    public TutorChatInteractor(
            TutorChatDataAccessInterface session,
            TutorGateway tutor,
            TutorChatOutputBoundary presenter,
            TutorSafetyFilter safetyFilter,
            FaultLocator faultLocator
    ) {
        this.faultLocator = Objects.requireNonNull(faultLocator, "faultLocator");
        this.session = Objects.requireNonNull(session, "session");
        this.tutor = Objects.requireNonNull(tutor, "tutor");
        this.presenter = Objects.requireNonNull(presenter, "presenter");
        this.safetyFilter = Objects.requireNonNull(safetyFilter, "safetyFilter");
    }

    @Override
    public void send(TutorChatInputData inputData) {
        final String message = validateAndExtractMessage(inputData);
        if (message == null) {
            return;
        }
        final int hintLevel = inputData.hintLevel();
        final int reached = session.getHintLevelReached();
        if (hintLevel > reached + 1) {
            presenter.prepareHintLockedView("Try Hint " + (reached + 1) + " first: each hint builds on the one "
                    + "before it.", reached + 1);
            return;
        }

        final Conversation baseConversation = session.getConversation();
        final Conversation withQuestion = baseConversation.append(ChatMessage.fromStudent(message));
        final Conversation conversationForRequest = buildConversationForRequest(
                baseConversation, withQuestion, message, inputData.hintLevel()
        );

        final TutorReply answer;
        try {
            answer = tutor.answer(new TutorRequest(conversationForRequest, session.getCurrentCircuit(),
                    session.getLastCheck(), hintLevel,
                    faultLocator.analyse(session.getCurrentCircuit(), session.getLastCheck())));
        } catch (TutorUnavailableException ex) {
            presenter.prepareFailView("The tutor could not answer: " + ex.getMessage());
            return;
        }
        final String reply = answer == null ? null : answer.text();
        if (reply == null || reply.isBlank()) {
            presenter.prepareFailView("The tutor could not answer: the reply was empty.");
            return;
        }

        final String safeReply = safetyFilter.filter(reply.strip(), session.getLastCheck().map(CheckResult::expected));
        final ChatMessage tutorMessage = answer.offline()
                ? ChatMessage.fromOfflineTutor(safeReply)
                : ChatMessage.fromTutor(safeReply);
        final Conversation withReply = withQuestion.append(tutorMessage);
        session.saveConversation(withReply);
        final int newReached = Math.max(reached, hintLevel);
        session.setHintLevelReached(newReached);
        presenter.prepareSuccessView(TutorChatOutputData.of(withReply, newReached + 1));
    }

    @Override
    public void refresh() {
        presenter.prepareSuccessView(TutorChatOutputData.of(session.getConversation(),
                session.getHintLevelReached() + 1));
    }

    @Override
    public void clear() {
        session.saveConversation(Conversation.empty());
        presenter.prepareSuccessView(TutorChatOutputData.of(Conversation.empty(),
                session.getHintLevelReached() + 1));
    }

    private String validateAndExtractMessage(TutorChatInputData inputData) {
        final String message = inputData == null || inputData.message() == null
                ? ""
                : inputData.message().strip();
        if (message.isEmpty()) {
            presenter.prepareFailView("Message cannot be empty!");
            return null;
        }
        if (message.length() > MAX_MESSAGE_LENGTH) {
            presenter.prepareFailView("Message is too long (" + message.length()
                    + " characters, at most " + MAX_MESSAGE_LENGTH + ").");
            return null;
        }
        return message;
    }

    private Conversation buildConversationForRequest(
            Conversation baseConversation,
            Conversation withQuestion,
            String message,
            int hintLevel
    ) {
        if (hintLevel <= 0) {
            return withQuestion;
        }
        final String promptForTutor = HintPromptBuilder.buildPrompt(message, hintLevel);
        return baseConversation.append(ChatMessage.fromStudent(promptForTutor));
    }
}

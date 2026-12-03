package use_case.tutor_chat;

/** What the tutor chat screen can ask for. */
public interface TutorChatInputBoundary {

    /** Sends the student's message to the tutor and presents the tutor's reply. */
    void send(TutorChatInputData inputData);

    /** Forgets the conversation. */
    void clear();

    /**
     * Shows the conversation and the hints unlocked for the circuit that is open now, for example
     * after another circuit was opened (which locks Hint 2 and Hint 3 again).
     */
    void refresh();
}

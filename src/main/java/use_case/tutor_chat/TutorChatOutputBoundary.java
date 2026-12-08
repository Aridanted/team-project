package use_case.tutor_chat;

/** How the tutor chat use case reports back. */
public interface TutorChatOutputBoundary {

    /** The conversation changed (a new reply, or it was cleared). */
    void prepareSuccessView(TutorChatOutputData outputData);

    /** The message was not sent, or the tutor could not answer; the conversation is unchanged. */
    void prepareFailView(String errorMessage);

    /**
     * The student pressed a hint they have not unlocked yet.
     *
     * @param message       which hint to use first
     * @param hintsUnlocked the highest hint level the student may press now (1 to 3)
     */
    default void prepareHintLockedView(String message, int hintsUnlocked) {
        prepareFailView(message);
    }
}

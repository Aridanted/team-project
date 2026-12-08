package use_case.tutor_history;

import use_case.tutor_chat.TutorChatOutputData;

/** Shows the result of saving or opening a chat. */
public interface TutorHistoryOutputBoundary {

    /**
     * The chat was saved.
     *
     * @param message what to tell the student, for example where it was saved
     */
    void prepareSaveSuccessView(String message);

    /**
     * A saved chat was opened.
     *
     * @param conversation the conversation now shown
     */
    void prepareLoadSuccessView(TutorChatOutputData conversation);

    /**
     * Saving or opening failed.
     *
     * @param errorMessage what went wrong, in plain words
     */
    void prepareFailView(String errorMessage);
}

package use_case.tutor_history;

import java.util.Objects;

import entity.tutor.Conversation;
import use_case.tutor_chat.TutorChatDataAccessInterface;
import use_case.tutor_chat.TutorChatOutputData;

/**
 * Saves the tutor conversation so the student can come back to it after closing the app, and
 * opens a saved one again. Opening a chat does not change the hints unlocked for the open circuit.
 */
public final class TutorHistoryInteractor implements TutorHistoryInputBoundary {

    private final TutorChatDataAccessInterface session;
    private final TutorHistoryFileAccess files;
    private final TutorHistoryOutputBoundary presenter;

    /**
     * Creates the interactor.
     *
     * @param session   where the current conversation lives
     * @param files     reads and writes chat files
     * @param presenter shows the result
     */
    public TutorHistoryInteractor(TutorChatDataAccessInterface session, TutorHistoryFileAccess files,
                                  TutorHistoryOutputBoundary presenter) {
        this.session = Objects.requireNonNull(session, "session");
        this.files = Objects.requireNonNull(files, "files");
        this.presenter = Objects.requireNonNull(presenter, "presenter");
    }

    @Override
    public void save(TutorHistoryInputData inputData) {
        final String path = pathOf(inputData);
        if (path == null) {
            return;
        }
        final Conversation conversation = session.getConversation();
        if (conversation.isEmpty()) {
            presenter.prepareFailView("There is nothing to save yet: ask the tutor something first.");
            return;
        }
        try {
            files.write(path, conversation);
        } catch (HistoryStorageException e) {
            presenter.prepareFailView(e.getMessage());
            return;
        }
        presenter.prepareSaveSuccessView("Chat saved (" + conversation.messages().size() + " messages).");
    }

    @Override
    public void load(TutorHistoryInputData inputData) {
        final String path = pathOf(inputData);
        if (path == null) {
            return;
        }
        final Conversation conversation;
        try {
            conversation = files.read(path);
        } catch (HistoryStorageException e) {
            presenter.prepareFailView(e.getMessage());
            return;
        }
        session.saveConversation(conversation);
        presenter.prepareLoadSuccessView(TutorChatOutputData.of(conversation, session.getHintLevelReached() + 1));
    }

    private String pathOf(TutorHistoryInputData inputData) {
        if (inputData == null || inputData.path() == null || inputData.path().isBlank()) {
            presenter.prepareFailView("Choose a file first.");
            return null;
        }
        return inputData.path().strip();
    }
}

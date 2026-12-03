package interface_adapter.tutor_history;

import java.util.Objects;

import use_case.tutor_history.TutorHistoryInputBoundary;
import use_case.tutor_history.TutorHistoryInputData;

/** Passes the "Save chat" and "Open chat" buttons to the tutor history use case. */
public final class TutorHistoryController {

    private final TutorHistoryInputBoundary interactor;

    /**
     * Creates the controller.
     *
     * @param interactor the tutor history use case
     */
    public TutorHistoryController(TutorHistoryInputBoundary interactor) {
        this.interactor = Objects.requireNonNull(interactor, "interactor");
    }

    /**
     * Saves the chat.
     *
     * @param path the file the student chose
     */
    public void save(String path) {
        interactor.save(new TutorHistoryInputData(path));
    }

    /**
     * Opens a saved chat.
     *
     * @param path the file the student chose
     */
    public void load(String path) {
        interactor.load(new TutorHistoryInputData(path));
    }
}

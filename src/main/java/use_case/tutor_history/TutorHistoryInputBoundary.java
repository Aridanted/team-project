package use_case.tutor_history;

/** Saves the tutor conversation to a file and opens it again later. */
public interface TutorHistoryInputBoundary {

    /**
     * Saves the current conversation.
     *
     * @param inputData the file to write
     */
    void save(TutorHistoryInputData inputData);

    /**
     * Replaces the current conversation with a saved one.
     *
     * @param inputData the file to read
     */
    void load(TutorHistoryInputData inputData);
}

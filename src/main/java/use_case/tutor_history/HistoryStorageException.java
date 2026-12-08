package use_case.tutor_history;

/** A chat file could not be written or read; the message is shown to the student. */
public class HistoryStorageException extends Exception {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception.
     *
     * @param message what went wrong, in plain words
     * @param cause   the underlying problem
     */
    public HistoryStorageException(String message, Throwable cause) {
        super(message, cause);
    }

    /**
     * Creates the exception without a cause.
     *
     * @param message what went wrong, in plain words
     */
    public HistoryStorageException(String message) {
        super(message);
    }
}

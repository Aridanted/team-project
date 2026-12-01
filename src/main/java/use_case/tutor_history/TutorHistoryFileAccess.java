package use_case.tutor_history;

import entity.tutor.Conversation;

/** Writes and reads conversations in a file format of the data layer's choosing. */
public interface TutorHistoryFileAccess {

    /**
     * Writes the conversation, replacing the file if it exists.
     *
     * @param path         the file
     * @param conversation the conversation
     * @throws HistoryStorageException if the file cannot be written
     */
    void write(String path, Conversation conversation) throws HistoryStorageException;

    /**
     * Reads a conversation written by {@link #write}.
     *
     * @param path the file
     * @return the conversation
     * @throws HistoryStorageException if the file cannot be read or is not a saved chat
     */
    Conversation read(String path) throws HistoryStorageException;
}

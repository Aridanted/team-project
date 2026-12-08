package use_case.tutor_history;

/**
 * Which file to save the chat to, or open it from.
 *
 * @param path the file the student chose
 */
public record TutorHistoryInputData(String path) {
}

package use_case.tutor_chat;

import java.util.List;

import entity.tutor.ChatRole;
import entity.tutor.Conversation;

/**
 * What the tutor chat screen shows.
 *
 * @param messages      the whole conversation, oldest first
 * @param hintsUnlocked the highest hint button the student may press (1 to 3)
 */
public record TutorChatOutputData(List<ChatLine> messages, int hintsUnlocked) {

    /** The number of hint levels. */
    public static final int MAX_HINT_LEVEL = 3;

    /**
     * One message, without exposing the entity to outer layers.
     *
     * @param fromStudent whether the student wrote it
     * @param text        what it says
     * @param offline     whether the offline rule-based tutor wrote it
     */
    public record ChatLine(boolean fromStudent, String text, boolean offline) {

        /**
         * Creates a line that was not written by the offline tutor.
         *
         * @param fromStudent whether the student wrote it
         * @param text        what it says
         */
        public ChatLine(boolean fromStudent, String text) {
            this(fromStudent, text, false);
        }
    }

    /**
     * Creates output data with every hint unlocked.
     *
     * @param messages the whole conversation, oldest first
     */
    public TutorChatOutputData(List<ChatLine> messages) {
        this(messages, MAX_HINT_LEVEL);
    }

    /**
     * Copies the messages and keeps the unlocked level between 1 and 3.
     */
    public TutorChatOutputData {
        messages = List.copyOf(messages);
        hintsUnlocked = Math.max(1, Math.min(MAX_HINT_LEVEL, hintsUnlocked));
    }

    /**
     * Converts a conversation for the screen.
     *
     * @param conversation  the conversation
     * @param hintsUnlocked the highest hint button the student may press
     * @return the output data
     */
    public static TutorChatOutputData of(Conversation conversation, int hintsUnlocked) {
        return new TutorChatOutputData(conversation.messages().stream()
                .map(message -> new ChatLine(message.role() == ChatRole.STUDENT, message.text(), message.offline()))
                .toList(), hintsUnlocked);
    }
}

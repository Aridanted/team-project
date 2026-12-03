package interface_adapter.tutor_chat;

import java.util.List;

/** What the Tutor tab shows. */
public final class TutorChatState {

    private List<ChatBubble> messages = List.of();
    private String error = "";
    private String notice = "";
    private int hintsUnlocked = 1;

    public TutorChatState() {
    }

    public TutorChatState(TutorChatState copy) {
        messages = copy.messages;
        error = copy.error;
        notice = copy.notice;
        hintsUnlocked = copy.hintsUnlocked;
    }

    /** @return the highest hint button the student may press (1 to 3) */
    public int getHintsUnlocked() {
        return hintsUnlocked;
    }

    public void setHintsUnlocked(int hintsUnlocked) {
        this.hintsUnlocked = hintsUnlocked;
    }

    /** @return a short success note, such as "Chat saved to ...", or "" */
    public String getNotice() {
        return notice;
    }

    public void setNotice(String notice) {
        this.notice = notice;
    }

    /** @return the conversation, oldest first */
    public List<ChatBubble> getMessages() {
        return messages;
    }

    public void setMessages(List<ChatBubble> messages) {
        this.messages = List.copyOf(messages);
    }

    /** @return the error to show, or "" if there is none */
    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }
}

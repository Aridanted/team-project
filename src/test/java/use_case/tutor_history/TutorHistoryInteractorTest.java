package use_case.tutor_history;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import entity.circuit.Circuit;
import entity.truthtable.CheckResult;
import entity.tutor.ChatMessage;
import entity.tutor.Conversation;
import use_case.tutor_chat.TutorChatDataAccessInterface;
import use_case.tutor_chat.TutorChatOutputData;

class TutorHistoryInteractorTest {

    private static final class FakeSession implements TutorChatDataAccessInterface {
        private Conversation conversation = Conversation.empty();
        private int hintLevelReached;

        @Override
        public Optional<Circuit> getCurrentCircuit() {
            return Optional.empty();
        }

        @Override
        public Optional<CheckResult> getLastCheck() {
            return Optional.empty();
        }

        @Override
        public Conversation getConversation() {
            return conversation;
        }

        @Override
        public void saveConversation(Conversation updated) {
            conversation = updated;
        }

        @Override
        public int getHintLevelReached() {
            return hintLevelReached;
        }

        @Override
        public void setHintLevelReached(int level) {
            hintLevelReached = level;
        }
    }

    /** Keeps "files" in memory; paths starting with "bad" fail. */
    private static final class FakeFiles implements TutorHistoryFileAccess {
        private final Map<String, Conversation> files = new HashMap<>();

        @Override
        public void write(String path, Conversation conversation) throws HistoryStorageException {
            if (path.startsWith("bad")) {
                throw new HistoryStorageException("Could not save the chat to " + path + ".");
            }
            files.put(path, conversation);
        }

        @Override
        public Conversation read(String path) throws HistoryStorageException {
            final Conversation conversation = files.get(path);
            if (conversation == null) {
                throw new HistoryStorageException("Could not read " + path + ".");
            }
            return conversation;
        }
    }

    private static final class CapturingPresenter implements TutorHistoryOutputBoundary {
        private String saved;
        private TutorChatOutputData loaded;
        private String error;

        @Override
        public void prepareSaveSuccessView(String message) {
            saved = message;
        }

        @Override
        public void prepareLoadSuccessView(TutorChatOutputData conversation) {
            loaded = conversation;
        }

        @Override
        public void prepareFailView(String errorMessage) {
            error = errorMessage;
        }
    }

    private final FakeSession session = new FakeSession();
    private final FakeFiles files = new FakeFiles();
    private final CapturingPresenter presenter = new CapturingPresenter();
    private final TutorHistoryInteractor interactor = new TutorHistoryInteractor(session, files, presenter);

    private static Conversation chat() {
        return Conversation.empty().append(ChatMessage.fromStudent("Why?"))
                .append(ChatMessage.fromOfflineTutor("Look at g1."));
    }

    @Test
    void savesTheConversation() {
        session.conversation = chat();

        interactor.save(new TutorHistoryInputData("chat.json"));

        assertEquals(chat(), files.files.get("chat.json"));
        assertEquals("Chat saved (2 messages).", presenter.saved);
        assertNull(presenter.error);
    }

    @Test
    void refusesToSaveAnEmptyChat() {
        interactor.save(new TutorHistoryInputData("chat.json"));

        assertTrue(presenter.error.contains("nothing to save"));
        assertTrue(files.files.isEmpty());
    }

    @Test
    void reportsAFileThatCannotBeWritten() {
        session.conversation = chat();

        interactor.save(new TutorHistoryInputData("bad/chat.json"));

        assertEquals("Could not save the chat to bad/chat.json.", presenter.error);
    }

    @Test
    void openingReplacesTheConversationButKeepsTheHintLadder() {
        files.files.put("old.json", chat());
        session.conversation = Conversation.empty().append(ChatMessage.fromStudent("New question"));
        session.hintLevelReached = 1;

        interactor.load(new TutorHistoryInputData("old.json"));

        assertEquals(chat(), session.conversation);
        assertEquals(2, presenter.loaded.messages().size());
        assertTrue(presenter.loaded.messages().get(1).offline());
        assertEquals(2, presenter.loaded.hintsUnlocked());
    }

    @Test
    void aMissingFileLeavesTheConversationAlone() {
        session.conversation = chat();

        interactor.load(new TutorHistoryInputData("missing.json"));

        assertEquals("Could not read missing.json.", presenter.error);
        assertEquals(chat(), session.conversation);
    }

    @Test
    void asksForAFileWhenNoneWasChosen() {
        interactor.load(new TutorHistoryInputData(" "));
        assertEquals("Choose a file first.", presenter.error);

        interactor.save(null);
        assertEquals("Choose a file first.", presenter.error);
    }
}

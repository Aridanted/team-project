package data_access.json;

import entity.tutor.ChatMessage;
import entity.tutor.Conversation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import use_case.tutor_history.HistoryStorageException;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonConversationStoreTest {

    private final JsonConversationStore store = new JsonConversationStore();

    @TempDir
    Path folder;

    private static Conversation chat() {
        return Conversation.empty()
                .append(ChatMessage.fromStudent("Why is Sum wrong?"))
                .append(ChatMessage.fromTutor("Which rows fail?"))
                .append(ChatMessage.fromOfflineTutor("Look at g1 \"quoted\"\nnew line"));
    }

    @Test
    void writesAndReadsTheSameConversation() throws Exception {
        Path file = folder.resolve("sub").resolve("chat.json");

        store.write(file.toString(), chat());

        assertEquals(chat(), store.read(file.toString()));
    }

    @Test
    void writesReadableJson() throws Exception {
        Path file = folder.resolve("chat.json");

        store.write(file.toString(), chat());

        String json = Files.readString(file);
        assertTrue(json.contains("\"role\": \"student\""), json);
        assertTrue(json.contains("\"offline\": true"), json);
    }

    @Test
    void rejectsAFileThatIsNotASavedChat() throws Exception {
        Path file = folder.resolve("other.json");
        Files.writeString(file, "{\"hello\": 1}");

        HistoryStorageException e = assertThrows(HistoryStorageException.class, () -> store.read(file.toString()));
        assertEquals("other.json is not a chat saved by LogiCoach.", e.getMessage());
    }

    @Test
    void rejectsUnknownRolesAndVersions() throws Exception {
        Path roles = folder.resolve("roles.json");
        Files.writeString(roles, "{\"version\": 1, \"messages\": [{\"role\": \"teacher\", \"text\": \"hi\"}]}");
        Path version = folder.resolve("version.json");
        Files.writeString(version, "{\"version\": 9, \"messages\": []}");

        assertThrows(HistoryStorageException.class, () -> store.read(roles.toString()));
        assertThrows(HistoryStorageException.class, () -> store.read(version.toString()));
    }

    @Test
    void reportsAMissingFile() {
        assertThrows(HistoryStorageException.class, () -> store.read(folder.resolve("none.json").toString()));
    }
}

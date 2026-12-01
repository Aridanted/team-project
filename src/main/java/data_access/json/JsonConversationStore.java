package data_access.json;

import entity.tutor.ChatMessage;
import entity.tutor.ChatRole;
import entity.tutor.Conversation;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import use_case.tutor_history.HistoryStorageException;
import use_case.tutor_history.TutorHistoryFileAccess;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Saves tutor conversations as JSON:
 * <pre>{"version": 1, "messages": [{"role": "student", "text": "...", "offline": false}, ...]}</pre>
 */
public final class JsonConversationStore implements TutorHistoryFileAccess {

    static final int VERSION = 1;
    private static final String VERSION_KEY = "version";
    private static final String MESSAGES_KEY = "messages";
    private static final String ROLE_KEY = "role";
    private static final String TEXT_KEY = "text";
    private static final String OFFLINE_KEY = "offline";

    @Override
    public void write(String path, Conversation conversation) throws HistoryStorageException {
        final Path file = toPath(path);
        try {
            final Path folder = file.toAbsolutePath().getParent();
            if (folder != null) {
                Files.createDirectories(folder);
            }
            Files.writeString(file, toJson(conversation).toString(2), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new HistoryStorageException("Could not save the chat to " + file + ".", e);
        }
    }

    @Override
    public Conversation read(String path) throws HistoryStorageException {
        final Path file = toPath(path);
        final String text;
        try {
            text = Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new HistoryStorageException("Could not read " + file + ".", e);
        }
        try {
            return fromJson(new JSONObject(text));
        } catch (JSONException | IllegalArgumentException e) {
            throw new HistoryStorageException(file.getFileName() + " is not a chat saved by LogiCoach.", e);
        }
    }

    static JSONObject toJson(Conversation conversation) {
        final JSONArray messages = new JSONArray();
        for (ChatMessage message : conversation.messages()) {
            messages.put(new JSONObject()
                    .put(ROLE_KEY, message.role().name().toLowerCase(Locale.ROOT))
                    .put(TEXT_KEY, message.text())
                    .put(OFFLINE_KEY, message.offline()));
        }
        return new JSONObject().put(VERSION_KEY, VERSION).put(MESSAGES_KEY, messages);
    }

    static Conversation fromJson(JSONObject json) {
        final int version = json.getInt(VERSION_KEY);
        if (version != VERSION) {
            throw new IllegalArgumentException("unsupported chat version " + version);
        }
        final JSONArray messages = json.getJSONArray(MESSAGES_KEY);
        Conversation conversation = Conversation.empty();
        for (int i = 0; i < messages.length(); i++) {
            final JSONObject message = messages.getJSONObject(i);
            final ChatRole role = ChatRole.valueOf(message.getString(ROLE_KEY).toUpperCase(Locale.ROOT));
            conversation = conversation.append(new ChatMessage(role, message.getString(TEXT_KEY),
                    message.optBoolean(OFFLINE_KEY, false)));
        }
        return conversation;
    }

    private static Path toPath(String path) throws HistoryStorageException {
        try {
            return Path.of(path);
        } catch (InvalidPathException e) {
            throw new HistoryStorageException("\"" + path + "\" is not a valid file name.", e);
        }
    }
}

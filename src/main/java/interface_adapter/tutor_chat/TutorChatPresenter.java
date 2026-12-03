package interface_adapter.tutor_chat;

import java.util.List;
import java.util.Objects;

import use_case.tutor_chat.TutorChatOutputBoundary;
import use_case.tutor_chat.TutorChatOutputData;

/** Turns the conversation into chat bubbles for {@link TutorChatState}. */
public final class TutorChatPresenter implements TutorChatOutputBoundary {

    static final String STUDENT = "You";
    static final String TUTOR = "Tutor";

    private final TutorChatViewModel viewModel;

    public TutorChatPresenter(TutorChatViewModel viewModel) {
        this.viewModel = Objects.requireNonNull(viewModel, "viewModel");
    }

    @Override
    public void prepareSuccessView(TutorChatOutputData outputData) {
        final TutorChatState state = new TutorChatState(viewModel.getState());
        state.setMessages(toBubbles(outputData));
        state.setHintsUnlocked(outputData.hintsUnlocked());
        state.setError("");
        state.setNotice("");
        viewModel.setState(state);
        viewModel.firePropertyChanged();
    }

    @Override
    public void prepareFailView(String errorMessage) {
        final TutorChatState state = new TutorChatState(viewModel.getState());
        state.setError(errorMessage);
        state.setNotice("");
        viewModel.setState(state);
        viewModel.firePropertyChanged();
    }

    @Override
    public void prepareHintLockedView(String message, int hintsUnlocked) {
        final TutorChatState state = new TutorChatState(viewModel.getState());
        state.setError(message);
        state.setNotice("");
        state.setHintsUnlocked(hintsUnlocked);
        viewModel.setState(state);
        viewModel.firePropertyChanged();
    }

    /**
     * Turns the conversation into chat bubbles.
     *
     * @param outputData the conversation
     * @return one bubble per message, oldest first
     */
    public static List<ChatBubble> toBubbles(TutorChatOutputData outputData) {
        return outputData.messages().stream()
                .map(line -> new ChatBubble(line.fromStudent(), line.fromStudent() ? STUDENT : TUTOR,
                        line.text(), line.offline()))
                .toList();
    }
}

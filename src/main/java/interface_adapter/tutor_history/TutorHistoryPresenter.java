package interface_adapter.tutor_history;

import java.util.Objects;

import interface_adapter.tutor_chat.TutorChatPresenter;
import interface_adapter.tutor_chat.TutorChatState;
import interface_adapter.tutor_chat.TutorChatViewModel;
import use_case.tutor_chat.TutorChatOutputData;
import use_case.tutor_history.TutorHistoryOutputBoundary;

/** Shows saved and opened chats in the same view model as the tutor chat. */
public final class TutorHistoryPresenter implements TutorHistoryOutputBoundary {

    private final TutorChatViewModel viewModel;

    /**
     * Creates the presenter.
     *
     * @param viewModel the tutor chat view model
     */
    public TutorHistoryPresenter(TutorChatViewModel viewModel) {
        this.viewModel = Objects.requireNonNull(viewModel, "viewModel");
    }

    @Override
    public void prepareSaveSuccessView(String message) {
        final TutorChatState state = new TutorChatState(viewModel.getState());
        state.setError("");
        state.setNotice(message);
        publish(state);
    }

    @Override
    public void prepareLoadSuccessView(TutorChatOutputData conversation) {
        final TutorChatState state = new TutorChatState(viewModel.getState());
        state.setMessages(TutorChatPresenter.toBubbles(conversation));
        state.setHintsUnlocked(conversation.hintsUnlocked());
        state.setError("");
        state.setNotice("Opened a saved chat (" + conversation.messages().size() + " messages).");
        publish(state);
    }

    @Override
    public void prepareFailView(String errorMessage) {
        final TutorChatState state = new TutorChatState(viewModel.getState());
        state.setError(errorMessage);
        state.setNotice("");
        publish(state);
    }

    private void publish(TutorChatState state) {
        viewModel.setState(state);
        viewModel.firePropertyChanged();
    }
}

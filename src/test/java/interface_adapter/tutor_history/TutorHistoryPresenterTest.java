package interface_adapter.tutor_history;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import interface_adapter.tutor_chat.ChatBubble;
import interface_adapter.tutor_chat.TutorChatViewModel;
import use_case.tutor_chat.TutorChatOutputData;

class TutorHistoryPresenterTest {

    private final TutorChatViewModel viewModel = new TutorChatViewModel();
    private final TutorHistoryPresenter presenter = new TutorHistoryPresenter(viewModel);

    @Test
    void anOpenedChatReplacesTheBubbles() {
        presenter.prepareFailView("old error");

        presenter.prepareLoadSuccessView(new TutorChatOutputData(List.of(
                new TutorChatOutputData.ChatLine(true, "Why?"),
                new TutorChatOutputData.ChatLine(false, "Look at g1.", true)), 2));

        assertEquals(List.of(new ChatBubble(true, "You", "Why?"), new ChatBubble(false, "Tutor", "Look at g1.", true)),
                viewModel.getState().getMessages());
        assertEquals("", viewModel.getState().getError());
        assertEquals("Opened a saved chat (2 messages).", viewModel.getState().getNotice());
        assertEquals(2, viewModel.getState().getHintsUnlocked());
    }

    @Test
    void savingShowsANoticeAndKeepsTheBubbles() {
        presenter.prepareLoadSuccessView(new TutorChatOutputData(List.of(
                new TutorChatOutputData.ChatLine(true, "Why?")), 1));

        presenter.prepareSaveSuccessView("Chat saved (1 messages).");

        assertEquals(1, viewModel.getState().getMessages().size());
        assertEquals("Chat saved (1 messages).", viewModel.getState().getNotice());
    }

    @Test
    void failuresShowAnError() {
        presenter.prepareFailView("Could not read x.");

        assertEquals("Could not read x.", viewModel.getState().getError());
        assertEquals("", viewModel.getState().getNotice());
    }
}

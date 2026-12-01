package interface_adapter.tutor_chat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import use_case.tutor_chat.TutorChatOutputData;

class TutorChatPresenterTest {

    private final TutorChatViewModel viewModel = new TutorChatViewModel();
    private final TutorChatPresenter presenter = new TutorChatPresenter(viewModel);

    @Test
    void showsConversationAsBubblesAndClearsError() {
        presenter.prepareFailView("old error");

        presenter.prepareSuccessView(new TutorChatOutputData(List.of(
                new TutorChatOutputData.ChatLine(true, "Why?"),
                new TutorChatOutputData.ChatLine(false, "Look at row 3."))));

        assertEquals(
                List.of(
                        new ChatBubble(true, "You", "Why?"),
                        new ChatBubble(false, "Tutor", "Look at row 3.")
                ),
                viewModel.getState().getMessages()
        );
        assertEquals("", viewModel.getState().getError());
    }

    @Test
    void marksOfflineTutorRepliesOnTheBubble() {
        presenter.prepareSuccessView(new TutorChatOutputData(List.of(
                new TutorChatOutputData.ChatLine(true, "Why?"),
                new TutorChatOutputData.ChatLine(false, "Check row 2.", true))));

        assertEquals(
                List.of(
                        new ChatBubble(true, "You", "Why?", false),
                        new ChatBubble(false, "Tutor", "Check row 2.", true)
                ),
                viewModel.getState().getMessages()
        );
    }

    @Test
    void failureKeepsMessages() {
        presenter.prepareSuccessView(
                new TutorChatOutputData(List.of(new TutorChatOutputData.ChatLine(true, "Hi")))
        );

        presenter.prepareFailView("The tutor could not answer: offline");

        assertEquals(1, viewModel.getState().getMessages().size());
        assertEquals("The tutor could not answer: offline", viewModel.getState().getError());
    }

    @Test
    void showsHowManyHintsAreUnlocked() {
        presenter.prepareSuccessView(new TutorChatOutputData(List.of(), 2));

        assertEquals(2, viewModel.getState().getHintsUnlocked());
    }

    @Test
    void aLockedHintShowsWhyAndLocksTheButtonsAgain() {
        presenter.prepareSuccessView(new TutorChatOutputData(List.of(), 3));

        presenter.prepareHintLockedView("Try Hint 1 first.", 1);

        assertEquals("Try Hint 1 first.", viewModel.getState().getError());
        assertEquals(1, viewModel.getState().getHintsUnlocked());
    }
}

package view;

import interface_adapter.tutor_chat.TutorChatController;
import interface_adapter.tutor_chat.TutorChatState;
import interface_adapter.tutor_chat.TutorChatViewModel;
import org.junit.jupiter.api.Test;
import use_case.tutor_chat.TutorChatInputBoundary;
import use_case.tutor_chat.TutorChatInputData;

import javax.swing.JButton;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TutorChatViewTest {

    private static final TutorChatInputBoundary IGNORE = new TutorChatInputBoundary() {
        @Override
        public void send(TutorChatInputData inputData) {
        }

        @Override
        public void clear() {
        }

        @Override
        public void refresh() {
        }
    };

    private final TutorChatViewModel viewModel = new TutorChatViewModel();

    @Test
    void onlyHintOneStaysEnabledAfterAnotherCircuitIsOpened() throws Exception {
        TutorChatView[] view = new TutorChatView[1];
        SwingUtilities.invokeAndWait(() -> view[0] = new TutorChatView(new TutorChatController(IGNORE), viewModel));
        show(3);
        assertEquals(List.of(true, true, true), hintButtonsEnabled(view[0]));

        show(1);

        assertEquals(List.of(true, false, false), hintButtonsEnabled(view[0]));
    }

    private void show(int hintsUnlocked) throws Exception {
        TutorChatState state = new TutorChatState(viewModel.getState());
        state.setHintsUnlocked(hintsUnlocked);
        viewModel.setState(state);
        viewModel.firePropertyChanged();
        SwingUtilities.invokeAndWait(() -> { });
    }

    private static List<Boolean> hintButtonsEnabled(Container root) {
        List<Boolean> enabled = new ArrayList<>();
        for (String text : List.of("Hint 1", "Hint 2", "Hint 3")) {
            enabled.add(find(root, text).isEnabled());
        }
        return enabled;
    }

    private static JButton find(Container root, String text) {
        for (Component child : root.getComponents()) {
            if (child instanceof JButton button && text.equals(button.getText())) {
                return button;
            }
            if (child instanceof Container container) {
                JButton found = find(container, text);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}

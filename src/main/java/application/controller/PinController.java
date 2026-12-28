package application.controller;

import application.util.ThemeManager;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Circle;
import javafx.stage.Stage;

import java.io.IOException;

/**
 * Controller for the PIN entry screen (the first screen when the app starts).
 *
 * The user picks a staff card (visual selection only) and enters a 4-digit PIN:
 *   1234 -> opens the cashier Orders Terminal (main.fxml)
 *   4321 -> opens the chef Active Orders screen (chef_orders.fxml)
 * Any other PIN shows an error message.
 */
public class PinController {

    private static final String CASHIER_PIN = "1234";
    private static final String CHEF_PIN = "4321";

    @FXML private StackPane root;
    @FXML private Label signingInLabel;
    @FXML private Label roleBadgeLabel;
    @FXML private Label errorLabel;

    @FXML private HBox cardElena;
    @FXML private HBox cardMarcus;
    @FXML private HBox cardKenji;
    @FXML private HBox cardSofia;

    @FXML private Circle pinDot1;
    @FXML private Circle pinDot2;
    @FXML private Circle pinDot3;
    @FXML private Circle pinDot4;

    private final StringBuilder pin = new StringBuilder();
    private HBox selectedCard;
    private Circle[] dots;

    // =========================
    // INITIALIZE
    // =========================

    @FXML
    public void initialize() {
        dots = new Circle[]{pinDot1, pinDot2, pinDot3, pinDot4};
        selectedCard = cardElena;
        selectStaff(cardElena, "Elena R.", "Cashier • Route POS");
    }

    // =========================
    // STAFF CARDS
    // =========================

    @FXML
    private void selectElena() {
        selectStaff(cardElena, "Elena R.", "Cashier • Route POS");
    }

    @FXML
    private void selectMarcus() {
        selectStaff(cardMarcus, "Marcus V.", "Manager • Admin");
    }

    @FXML
    private void selectKenji() {
        selectStaff(cardKenji, "Kenji S.", "Chef • KDS");
    }

    @FXML
    private void selectSofia() {
        selectStaff(cardSofia, "Sofia A.", "Orders");
    }

    private void selectStaff(HBox card, String name, String role) {
        if (selectedCard != null) {
            selectedCard.getStyleClass().remove("selected");
        }
        selectedCard = card;
        if (!card.getStyleClass().contains("selected")) {
            card.getStyleClass().add("selected");
        }

        signingInLabel.setText("Signing in as " + name);
        roleBadgeLabel.setText(role);
    }

    // =========================
    // KEYPAD
    // =========================

    @FXML
    private void handleDigit(javafx.event.ActionEvent event) {
        if (pin.length() >= 4) {
            return;
        }
        Button button = (Button) event.getSource();
        pin.append(button.getText());
        hideError();
        updateDots();
    }

    @FXML
    private void handleClear() {
        pin.setLength(0);
        hideError();
        updateDots();
    }

    @FXML
    private void handleBackspace() {
        if (pin.length() > 0) {
            pin.deleteCharAt(pin.length() - 1);
        }
        hideError();
        updateDots();
    }

    private void updateDots() {
        for (int i = 0; i < dots.length; i++) {
            boolean filled = i < pin.length();
            dots[i].getStyleClass().remove("filled");
            if (filled) {
                dots[i].getStyleClass().add("filled");
            }
        }
    }

    // =========================
    // UNLOCK / ROUTING
    // =========================

    @FXML
    private void handleUnlock() {
        if (pin.length() < 4) {
            showError("Please enter all 4 digits.");
            return;
        }

        String code = pin.toString();
        if (CASHIER_PIN.equals(code)) {
            openScreen("/application/view/main.fxml", "Restaurant POS — Orders Terminal");
        } else if (CHEF_PIN.equals(code)) {
            openScreen("/application/view/chef_orders.fxml", "Restaurant POS — Active Orders");
        } else {
            showError("Incorrect PIN. Demo PINs: 1234 (Cashier) or 4321 (Chef).");
            pin.setLength(0);
            updateDots();
        }
    }

    /** Loads another screen and replaces the current root inside the same window. */
    private void openScreen(String fxmlPath, String title) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource(fxmlPath));
            Parent newRoot = loader.load();

            Scene scene = root.getScene();
            ThemeManager.apply(newRoot);
            scene.setRoot(newRoot);

            if (scene.getWindow() instanceof Stage stage) {
                stage.setTitle(title);
            }
        } catch (IOException e) {
            e.printStackTrace();
            showError("Could not open the requested screen. Check the console for details.");
        }
    }

    // =========================
    // ERROR MESSAGE
    // =========================

    private void showError(String message) {
        errorLabel.setText(message);
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
    }

    private void hideError() {
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
    }
}

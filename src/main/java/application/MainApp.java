package application;

import application.util.ThemeManager;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.text.Font;
import javafx.stage.Stage;

import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;

public class MainApp extends Application {

    private static final double WINDOW_WIDTH = 1280;
    private static final double WINDOW_HEIGHT = 800;

    @Override
    public void start(Stage stage) throws IOException {
        loadFonts();

        // Start on the PIN screen; PinController routes to the cashier or chef screen.
        FXMLLoader loader = new FXMLLoader(MainApp.class.getResource("/application/view/pin.fxml"));
        Parent root = loader.load();

        Scene scene = new Scene(root, WINDOW_WIDTH, WINDOW_HEIGHT);
        scene.getStylesheets().add(
                Objects.requireNonNull(getClass().getResource("/application/style/application.css")).toExternalForm()
        );

        // Remembered light/dark choice is applied before the window appears.
        ThemeManager.apply(root);

        stage.setTitle("Restaurant POS — Select Terminal");
        stage.setMinWidth(1100);
        stage.setMinHeight(700);
        stage.setScene(scene);
        stage.show();
    }

    /**
     * Loads the Poppins font files bundled in resources so the UI looks the same
     * on every computer (no need to install the font manually).
     */
    private static void loadFonts() {
        String[] fontFiles = {
                "Poppins-Regular.ttf",
                "Poppins-Medium.ttf",
                "Poppins-SemiBold.ttf",
                "Poppins-Bold.ttf"
        };

        for (String file : fontFiles) {
            try (InputStream stream = MainApp.class.getResourceAsStream("/application/fonts/" + file)) {
                if (stream != null) {
                    Font.loadFont(stream, 12);
                }
            } catch (IOException ignored) {
                // If a font file is missing, JavaFX falls back to the default font.
            }
        }
    }
}

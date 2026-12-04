package com.djrs;

import com.djrs.view.gui.Navigator;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;

/**
 * JavaFX application class. Builds the window and shows the login screen.
 * Start it through Launcher (or mvn javafx:run).
 */
public class MainApplication extends Application {
    private static final String START_FXML = Navigator.LOGIN;
    private static final String THEME_CSS = "/DRJS-prototype/style/theme.css";

    /**
     * Called by JavaFX after launch(). Loads the login screen, applies the CSS theme,
     * gives the scene to Navigator so other screens can swap into it, then shows the window.
     */
    @Override
    public void start(Stage stage) throws IOException {
        // Load the main view from FXML
        URL fxml = MainApplication.class.getResource(START_FXML);
        if (fxml == null) {
            throw new IOException("Missing resource: " + START_FXML);
        }
        Parent root = new FXMLLoader(fxml).load();

        Scene scene = new Scene(root, 1000, 680);

        URL css = MainApplication.class.getResource(THEME_CSS);
        if (css == null) {
            throw new IOException("Missing resource: " + THEME_CSS);
        }
        scene.getStylesheets().add(css.toExternalForm());

        Navigator.init(scene);
        stage.setTitle("DJRS Rewind");
        stage.setScene(scene);
        stage.show();
    }

    /** Hands control to JavaFX, which creates this class and calls start(). */
    public static void main(String[] args) {
        launch(args);
    }

}

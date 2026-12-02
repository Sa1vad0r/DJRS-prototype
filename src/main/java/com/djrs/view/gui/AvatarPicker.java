package com.djrs.view.gui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.net.URL;
import java.util.Optional;

/**
 * A small pop-up window showing every picture in Avatars.CHOICES.
 * Click one to choose it, or press Cancel.
 */
public final class AvatarPicker {

    private static final String THEME_CSS = "/DRJS-prototype/style/theme.css";
    private static final int COLUMNS = 5;   // 10 pictures -> 2 rows of 5

    private AvatarPicker() { }

    /**
     * Opens the picker and waits until it closes.
     *
     * @param owner           the window it opens on top of (e.g. the settings window)
     * @param currentFileName the picture to highlight as "currently selected" (can be null/blank)
     * @return the chosen file name, or empty if they pressed Cancel / closed the window
     */
    public static Optional<String> show(Window owner, String currentFileName) {
        String[] chosen = new String[1];   // a 1-slot box the click handlers can write into

        Stage stage = new Stage();
        stage.initOwner(owner);
        stage.initModality(Modality.WINDOW_MODAL);   // blocks the settings window until this closes
        stage.setTitle("Choose a profile picture");
        stage.setResizable(false);

        Label title = new Label("Choose your picture");
        title.getStyleClass().add("heading");
        Label hint = new Label("Click a picture to use it.");
        hint.getStyleClass().add("subtitle");

        // The grid of 10 circles
        GridPane grid = new GridPane();
        grid.setHgap(14);
        grid.setVgap(14);
        grid.setAlignment(Pos.CENTER);

        for (int i = 0; i < Avatars.CHOICES.size(); i++) {
            String fileName = Avatars.CHOICES.get(i);

            Circle option = new Circle(36);
            option.setFill(Color.web("#3a3a42"));          // gray shows if an image is missing
            option.getStyleClass().add("avatar-option");
            if (fileName.equals(Avatars.resolve(currentFileName))) {
                option.getStyleClass().add("avatar-option-selected");
            }
            Avatars.paint(option, fileName);

            option.setOnMouseClicked(e -> {
                chosen[0] = fileName;
                stage.close();
            });

            grid.add(option, i % COLUMNS, i / COLUMNS);    // column = i % 5, row = i / 5
        }

        Button cancel = new Button("Cancel");
        cancel.getStyleClass().addAll("button-small", "button-secondary");
        cancel.setOnAction(e -> stage.close());
        HBox buttons = new HBox(cancel);
        buttons.setAlignment(Pos.CENTER_RIGHT);

        VBox root = new VBox(16, title, hint, grid, buttons);
        root.setPadding(new Insets(24));

        Scene scene = new Scene(root);
        URL css = AvatarPicker.class.getResource(THEME_CSS);
        if (css != null) {
            scene.getStylesheets().add(css.toExternalForm());   // same dark theme as the rest of the app
        }

        stage.setScene(scene);
        stage.showAndWait();   // pauses here until the window closes

        return Optional.ofNullable(chosen[0]);
    }
}

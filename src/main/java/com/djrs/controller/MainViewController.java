package com.djrs.controller;

import com.djrs.io.RewindDao;
import com.djrs.model.DateRange;
import com.djrs.model.Rewind;
import com.djrs.model.User;
import com.djrs.model.UserSession;
import com.djrs.view.gui.Avatars;
import com.djrs.view.gui.Navigator;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.Cursor;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;

import java.net.URL;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class MainViewController {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("MMM d, yyyy");

    /** Button icons (view.png, edit.png, ...) live here. */
    private static final String ICON_PATH = "/DRJS-prototype/images/icons/";

    /** Rewind card art (king-crimson.png, teto.png, ...) lives here. */
    private static final String REWIND_IMAGE_PATH = "/DRJS-prototype/images/rewindImages/";

    // title, date range, song count, card image file name
    private static final List<String[]> demoRewinds = new ArrayList<>(List.of(
            new String[]{"Spring 2026", "Mar 1, 2026 – May 31, 2026", "727", "king-crimson.png"},
            new String[]{"Vocaloid Summer 2026", "Jun 1, 2026 – Aug 31, 2026", "512", "teto.png"}));

    private RewindDao rewindDao;

    private final ObservableList<Rewind> allRewinds = FXCollections.observableArrayList();

    @FXML private Circle profileCircle;
    @FXML private FlowPane rewindCards;
    @FXML private TextField searchField;

    @FXML
    private void initialize() {
        rewindDao = new RewindDao();
        Avatars.apply(profileCircle, UserSession.getInstance().getCurrentUser());
        profileCircle.setCursor(Cursor.HAND);
        setupSearchBar();
        allRewinds.setAll(UserSession.getInstance().getUserRewinds());
        refreshCards(allRewinds);
    }

    private void setupSearchBar() {
        FilteredList<Rewind> filtered = new FilteredList<>(allRewinds, rewind -> true);

        // Set up search bar's listener
        searchField.textProperty().addListener((observable, oldText, newText) -> {
           String query = (newText == null) ? "" : newText.trim().toLowerCase();
           filtered.setPredicate(rewind -> query.isEmpty() || matches(rewind, query));
           refreshCards(filtered);
        });
    }

    // Helper function for matching rewind in search field
    private boolean matches(Rewind rewind, String query) {
        // Matches title of the rewind to the query
        if (rewind.getTitle() != null && rewind.getTitle().toLowerCase().contains(query)) {
            System.out.println("Search matches!");
            return true;
        }

        return false;
    }

    /** Rebuilds the card list: one card per rewind, each with a delete action that also removes it from the database. */
    private void refreshCards(List<Rewind> rewinds) {
        System.out.println("Refreshing rewinds..");
        System.out.println(rewinds);
        rewindCards.getChildren().clear();

        // ----- Demo Rewind Cards -----
        //for (String[] demo : new ArrayList<>(demoRewinds)) {
        //    rewindCards.getChildren().add(buildCard(demo[0], demo[1], demo[2], demo[3],
        //            () -> demoRewinds.remove(demo)));
        //}
        int userId = Integer.parseInt(UserSession.getInstance().getCurrentUser().getUserID());

        for (Rewind r : rewinds) {
            int rewindId = Integer.parseInt(r.getRewindId());
            rewindCards.getChildren().add(buildCard(r,
                    () -> {
                allRewinds.remove(r);
                UserSession.getInstance().getUserRewinds().remove(r);
                rewindDao.delete(userId, rewindId);
            }));
        }
    }

    /** Loads a button icon, or returns null (and prints which one) if the file isn't there. */
    private ImageView loadButtonIcon(String fileName) {
        URL url = getClass().getResource(ICON_PATH + fileName);
        if (url == null) {
            System.out.println("[Icons] Missing icon: " + ICON_PATH + fileName);
            return null;
        }
        ImageView view = new ImageView(new Image(url.toExternalForm()));
        view.setFitWidth(16);
        view.setFitHeight(16);
        view.setPreserveRatio(true);
        return view;
    }

    /**
     * The 56x56 art on the right of a card. Uses the image if there is one and it loads;
     * otherwise a gray rounded square, so a missing file never crashes the dashboard.
     */
    private Node buildCardArt(String imageFile) {
        URL url = (imageFile == null) ? null : getClass().getResource(REWIND_IMAGE_PATH + imageFile);

        if (url == null) {
            if (imageFile != null) {
                System.out.println("[Images] Missing rewind image: " + REWIND_IMAGE_PATH + imageFile);
            }
            Rectangle placeholder = new Rectangle(56, 56);
            placeholder.setArcWidth(6);
            placeholder.setArcHeight(6);
            placeholder.setFill(Color.web("#c0c5c9"));
            placeholder.getStyleClass().add("album-art");
            return placeholder;
        }

        ImageView art = new ImageView(new Image(url.toExternalForm()));
        art.setFitHeight(56);
        art.setFitWidth(56);

        Rectangle clip = new Rectangle(56, 56);   // rounds the corners of the picture
        clip.setArcWidth(6);
        clip.setArcHeight(6);
        art.setClip(clip);
        return art;
    }

    /** One card. imageFile can be null for a gray placeholder. */
    private VBox buildCard(String title, String range, String songCount, String imageFile, Runnable onRemove) {
        Label titleLabel = new Label(title);
        titleLabel.getStyleClass().add("card-title");
        Label rangeLabel = new Label(range);
        rangeLabel.getStyleClass().add("card-meta");
        Label songsLabel = new Label(songCount + " songs analyzed");
        songsLabel.getStyleClass().add("card-songs");

        VBox text = new VBox(4, titleLabel, rangeLabel, songsLabel);
        HBox.setHgrow(text, Priority.ALWAYS);

        HBox top = new HBox(12, text, buildCardArt(imageFile));

        Button viewButton = new Button("View Rewind");
        viewButton.setGraphic(loadButtonIcon("view.png"));
        viewButton.getStyleClass().add("button-small");
        viewButton.setOnAction(e -> onView());

        Button editButton = new Button("Edit");
        editButton.setGraphic(loadButtonIcon("edit.png"));
        editButton.getStyleClass().addAll("button-small", "button-secondary");
        editButton.setOnAction(e -> onEditRewind(null));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button trashButton = new Button("🗑");
        trashButton.getStyleClass().addAll("button-small", "button-trash");
        trashButton.setOnAction(e -> confirmDelete(title, onRemove));

        HBox actions = new HBox(8, viewButton, editButton, spacer, trashButton);
        actions.setAlignment(Pos.CENTER_LEFT);

        VBox card = new VBox(12, top, new Separator(), actions);
        card.getStyleClass().add("card");
        card.setPrefWidth(300);
        return card;
    }

    /** Builds a card from a real Rewind (title, date range, song count, cover art). */
    private VBox buildCard(Rewind rewind, Runnable onRemove) {
        String title = rewind.getTitle();
        Label titleLabel = new Label(title);
        titleLabel.getStyleClass().add("card-title");
        DateRange dateRange = rewind.getDateRange();
        String range = dateRange.getStart().format(DATE_FORMAT)
                + " – " + dateRange.getEnd().format(DATE_FORMAT);
        Label rangeLabel = new Label(range);
        rangeLabel.getStyleClass().add("card-meta");
        Label songsLabel = new Label(rewind.getSongsMap().size() + " songs analyzed");
        songsLabel.getStyleClass().add("card-songs");

        VBox text = new VBox(4, titleLabel, rangeLabel, songsLabel);
        HBox.setHgrow(text, Priority.ALWAYS);

        HBox top = new HBox(12, text, buildCardArt(rewind.getImagePath()));

        Button viewButton = new Button("View Rewind");
        viewButton.setGraphic(loadButtonIcon("view.png"));
        viewButton.getStyleClass().add("button-small");
        viewButton.setOnAction(e -> onViewRewind(rewind));

        Button editButton = new Button("Edit");
        editButton.setGraphic(loadButtonIcon("edit.png"));
        editButton.getStyleClass().addAll("button-small", "button-secondary");
        editButton.setOnAction(e -> onEditRewind(rewind));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button trashButton = new Button("🗑");
        trashButton.getStyleClass().addAll("button-small", "button-trash");
        trashButton.setOnAction(e -> confirmDelete(title, onRemove));

        HBox actions = new HBox(8, viewButton, editButton, spacer, trashButton);
        actions.setAlignment(Pos.CENTER_LEFT);

        VBox card = new VBox(12, top, new Separator(), actions);
        card.getStyleClass().add("card");
        card.setPrefWidth(300);
        return card;
    }

    private void confirmDelete(String title, Runnable onRemove) {
        Alert confirm = new Alert(Alert.AlertType.ERROR);
        confirm.setTitle("Delete Rewind");
        confirm.setGraphic(new ImageView(new Image(ICON_PATH + "delete-warning.png")));

        // Setting up labels and buttons
        Label deleteLabel = new Label("Delete \"" + title + "\"?");
        deleteLabel.getStyleClass().add("title");
        Label subtitle = new Label("This action is permanent and cannot be undone.");
        subtitle.getStyleClass().add("subtitle");

        VBox headerText = new VBox(deleteLabel, subtitle);
        HBox header = new HBox(10, confirm.getGraphic(), headerText);
        headerText.setAlignment(Pos.CENTER_LEFT);
        header.setAlignment(Pos.CENTER_LEFT);
        confirm.setGraphic(null);
        confirm.getDialogPane().setHeader(header);

        ButtonType delete = new ButtonType("Delete", ButtonBar.ButtonData.OK_DONE);
        confirm.getButtonTypes().setAll(delete, ButtonType.CANCEL);

        Button cancel = (Button) confirm.getDialogPane().lookupButton(ButtonType.CANCEL);
        cancel.getStyleClass().add("button-secondary");
        Button deleteButton = (Button) confirm.getDialogPane().lookupButton(delete);
        deleteButton.getStyleClass().add("button-danger");

        Label first = new Label("Are you sure you want to delete ");
        Label titleLabel = new Label(title);
        Label last = new Label("?");

        first.getStyleClass().add("subtitle");
        titleLabel.getStyleClass().add("subtitle-bold");
        last.getStyleClass().add("subtitle");

        HBox message = new HBox(0, first, titleLabel, last);
        message.setAlignment(Pos.CENTER);

        VBox content = new VBox(10, new Separator(), message);
        content.setAlignment(Pos.CENTER);
        content.setFillWidth(true);
        content.setMaxWidth(Double.MAX_VALUE);

        confirm.getDialogPane().setContent(content);

        URL css = getClass().getResource("/DRJS-prototype/style/theme.css");
        if (css != null) {
            confirm.getDialogPane().getStylesheets().add(css.toExternalForm());
        }

        confirm.showAndWait().ifPresent(choice -> {
            if (choice == delete) {
                onRemove.run();
                refreshCards(allRewinds);
            }
        });
    }

    private void onEditRewind(Rewind rewind) {
        Navigator.showCreateEdit(CreateEditController.PageState.EDIT, rewind);
    }

    @FXML
    private void onAddRewind() {
        Navigator.showCreateEdit(CreateEditController.PageState.CREATE, null);
    }

    @FXML
    private void onView() {
    }

    private void onViewRewind(Rewind rewind) {
        Navigator.showRewindPresentation(rewind);
    }

    @FXML
    private void onOpenSettings() {
        Navigator.show(Navigator.SETTINGS);
    }

    @FXML
    private void onProfile() {
        Navigator.showModal(Navigator.PROFILE_MODAL, "Profile");
    }

    @FXML
    private void onSignOut() {
        UserSession.getInstance().setCurrentUser(new User());
        Navigator.show(Navigator.LOGIN);
    }
}

package com.djrs.controller;

import com.djrs.io.RewindDao;
import com.djrs.io.SongDao;
import com.djrs.model.*;
import com.djrs.view.gui.Navigator;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.util.Callback;

import java.net.URL;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;

public class CreateEditController {

    public enum PageState {
        CREATE, EDIT
    }

    private UserSession currentSession;
    private Rewind currentRewind;
    private PageState pageState;
    private RewindDao rewindDao;
    private DateRange currentDateRange;

    @FXML private Label pageTitleLabel;
    @FXML private TextField titleField;
    @FXML private DatePicker startPicker;
    @FXML private DatePicker endPicker;
    @FXML private Label errorLabel;
    @FXML private Label tracksLabel;
    @FXML private TextField searchField;
    @FXML private TextField availableSongsSearch;
    @FXML private TableView<Song> tracksTable;
    @FXML private TableView<Song> availableSongsTable;
    @FXML private TableColumn<Song, Song> artColumn;
    @FXML private TableColumn<Song, String> titleColumn;
    @FXML private TableColumn<Song, String> artistColumn;
    @FXML private TableColumn<Song, String> albumColumn;
    @FXML private TableColumn<Song, String> genreColumn;
    @FXML private TableColumn<Song, String> dateColumn;
    @FXML private TableColumn<Song, String> playsColumn;
    @FXML private TableColumn<Song, Song> availableArtColumn;
    @FXML private TableColumn<Song, String> availableTitleColumn;
    @FXML private TableColumn<Song, Void> availableAddColumn;

    private final ObservableList<Song> allTracks = FXCollections.observableArrayList();
    private final ObservableList<Song> availableSongs = FXCollections.observableArrayList();

    public CreateEditController() {
        this(PageState.CREATE);
    }

    public CreateEditController(PageState pageState) {
        this.currentSession = UserSession.getInstance();
        this.pageState = pageState;
    }

    public CreateEditController(PageState pageState, Rewind rewind) {
        this.currentSession = UserSession.getInstance();
        this.pageState = pageState;
        this.currentRewind = rewind;   // null when creating
    }

    public void initialize() {
        rewindDao = new RewindDao();

        if (pageState == PageState.CREATE){
            currentRewind = new Rewind();
        }

        if (tracksTable != null) {
            setupGui();
        }
    }

    private ArrayList<Song> getSongsInRange(DateRange range){
        SongDao songs = new SongDao();
        int userId = Integer.parseInt(currentSession.getCurrentUser().getUserID());
        return songs.songsInRange(userId, range);
    }

    private void addMockSong(Rewind rewind, String id, String title, String artist,
                             String album, String genre, int plays, LocalDate dateListened) {
        rewind.addSong(new Song(id, title,
                new ArrayList<>(List.of(artist)),
                new Album(album),
                new ArrayList<>(List.of(genre)),
                plays, dateListened));
    }

    private Rewind buildMockSpringRewind() {
        DateRange range = new DateRange(
                LocalDate.of(2026, 1, 15).atStartOfDay(),
                LocalDate.of(2026, 5, 12).atStartOfDay());

        Rewind rewind = new Rewind("1", "Spring 2026", range);

        addMockSong(rewind, "1", "In the Court of the Crimson King", "King Crimson",
                "In the Court of the Crimson King", "Progressive Rock", 87, LocalDate.of(2026, 3, 2));

        addMockSong(rewind, "2", "Do I Wanna Know?", "Arctic Monkeys",
                "AM", "Indie Rock", 64, LocalDate.of(2026, 1, 28));
        addMockSong(rewind, "3", "Bohemian Rhapsody", "Queen",
                "A Night at the Opera", "Rock", 58, LocalDate.of(2026, 2, 14));
        addMockSong(rewind, "4", "Paranoid Android", "Radiohead",
                "OK Computer", "Alternative Rock", 51, LocalDate.of(2026, 3, 19));
        addMockSong(rewind, "5", "Nights", "Frank Ocean",
                "Blonde", "R&B", 47, LocalDate.of(2026, 4, 5));
        addMockSong(rewind, "6", "Get Lucky", "Daft Punk",
                "Random Access Memories", "Electronic", 39, LocalDate.of(2026, 2, 22));
        addMockSong(rewind, "7", "Redbone", "Childish Gambino",
                "Awaken, My Love!", "Funk", 33, LocalDate.of(2026, 4, 21));
        addMockSong(rewind, "8", "Everything In Its Right Place", "Radiohead",
                "Kid A", "Experimental", 28, LocalDate.of(2026, 5, 3));
        addMockSong(rewind, "9", "Gimme Shelter", "The Rolling Stones",
                "Let It Bleed", "Rock", 21, LocalDate.of(2026, 1, 20));
        addMockSong(rewind, "10", "Alright", "Kendrick Lamar",
                "To Pimp a Butterfly", "Hip-Hop", 17, LocalDate.of(2026, 3, 30));

        return rewind;
    }

    /** Makes table cells that get the given CSS style classes when they hold text and lose them when empty. */
    private <T> Callback<TableColumn<T, String>, TableCell<T, String>> styledCell(String... styles) {
        return column -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);

                if (empty || item == null) {
                    setText(null);
                    getStyleClass().removeAll(styles);
                } else {
                    setText(item);

                    for (String style : styles) {
                        if (!getStyleClass().contains(style)) {
                            getStyleClass().add(style);
                        }
                    }
                }
            }
        };
    }

    private void setupGui() {
        pageTitleLabel.setText(pageState == PageState.EDIT ? "Edit Rewind" : "Create Rewind");

        if (pageState == PageState.EDIT) {
            titleField.setText(currentRewind.getTitle());
            startPicker.setValue(currentRewind.getDateRange().getStart().toLocalDate());
            endPicker.setValue(currentRewind.getDateRange().getEnd().toLocalDate());

            if (pageTitleLabel.getParent() instanceof VBox cardVBox) {
                cardVBox.setPadding(new Insets(16, 16, 16, 16));
            }
        }


        artColumn.setCellValueFactory(d -> new javafx.beans.property.ReadOnlyObjectWrapper<>(d.getValue()));
        artColumn.setCellFactory(col -> new com.djrs.view.gui.SongArtCell());
        titleColumn.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getTitle()));
        artistColumn.setCellValueFactory(d -> new SimpleStringProperty(String.join(", ", d.getValue().getArtists())));
        albumColumn.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getAlbum() != null ? d.getValue().getAlbum().getName() : "-"));
        genreColumn.setCellValueFactory(d -> new SimpleStringProperty(String.join(", ", d.getValue().getGenres())));
        dateColumn.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getDateListened() != null ? d.getValue().getDateListened().toString() : "-"));
        playsColumn.setCellValueFactory(d -> new SimpleStringProperty(String.valueOf(d.getValue().getPlays())));

        titleColumn.setCellFactory(styledCell("app-logo"));
        dateColumn.setCellFactory(styledCell("text-muted"));
        playsColumn.setCellFactory(styledCell("text-primary"));

        FilteredList<Song> filtered = new FilteredList<>(allTracks, s -> true);
        if (searchField != null) {
            searchField.textProperty().addListener((obs, old, text) -> {
                String q = text == null ? "" : text.trim().toLowerCase();
                filtered.setPredicate(song -> q.isEmpty() || matches(song, q));
            });
        }
        SortedList<Song> sorted = new SortedList<>(filtered);
        sorted.comparatorProperty().bind(tracksTable.comparatorProperty());
        tracksTable.setItems(sorted);
        tracksTable.setPlaceholder(new Label("No songs yet."));

        setupAvailableSongsTable();
        loadAvailableSongs();
        refreshTracks();
    }

    private void setupAvailableSongsTable() {
        availableArtColumn.setCellValueFactory(d -> new javafx.beans.property.ReadOnlyObjectWrapper<>(d.getValue()));
        availableArtColumn.setCellFactory(col -> new com.djrs.view.gui.SongArtCell());
        availableTitleColumn.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getTitle()));

        availableAddColumn.setCellFactory(param -> new TableCell<>() {
            private final Button btn = new Button("+");
            {
                btn.setStyle("-fx-padding: 2px 8px; -fx-font-size: 12;");
                btn.setOnAction(e -> {
                    Song song = getTableView().getItems().get(getIndex());
                    currentRewind.addSong(song);
                    refreshTracks();
                    availableSongs.remove(song);
                });
            }
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : btn);
            }
        });

        FilteredList<Song> filtered = new FilteredList<>(availableSongs, s -> true);
        availableSongsSearch.textProperty().addListener((obs, old, text) -> {
            String q = text == null ? "" : text.trim().toLowerCase();
            filtered.setPredicate(song -> q.isEmpty() || matches(song, q));
        });
        availableSongsTable.setItems(filtered);
        availableSongsTable.setPlaceholder(new Label("No songs."));
    }

    private void loadAvailableSongs() {
        int userId = Integer.parseInt(currentSession.getCurrentUser().getUserID());
        SongDao songDao = new SongDao();
        availableSongs.setAll(songDao.findByUser(userId));
    }

    private void refreshTracks() {
        allTracks.setAll(currentRewind.getSongsMap().values());
        tracksLabel.setText("Tracks (" + currentRewind.getSongsMap().size() + ")");
    }

    private boolean matches(Song song, String q) {
        if (song.getTitle() != null && song.getTitle().toLowerCase().contains(q)) {
            return true;
        }
        if (song.getAlbum() != null && song.getAlbum().getName() != null
                && song.getAlbum().getName().toLowerCase().contains(q)) {
            return true;
        }
        for (String artist : song.getArtists()) {
            if (artist.toLowerCase().contains(q)) {
                return true;
            }
        }
        return false;
    }

    private ArrayList<String> splitList(String text) {
        ArrayList<String> items = new ArrayList<>();
        if (text == null) return items;
        for (String part : text.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) items.add(trimmed);
        }
        return items;
    }

    @FXML
    private void onAddSongInRange() {
        if (startPicker.getValue() == null || endPicker.getValue() == null) {
            errorLabel.setText("Pick the start and end dates.");
            return;
        }
        errorLabel.setText("");

        try {
            currentDateRange = new DateRange(startPicker.getValue().atStartOfDay(), endPicker.getValue().atStartOfDay());
            currentRewind.setDateRange(currentDateRange);
            for (Song song : new ArrayList<>(availableSongs)) {
                currentRewind.addSong(song);
            }
            availableSongs.clear();
            refreshTracks();
        } catch (IllegalArgumentException e) {
            errorLabel.setText("End date must not be before the start date.");
        }
    }

    /** Validates the song form and adds the new song to the rewind being built. */
    @FXML
    private void onAddSong() {
        if (startPicker.getValue() == null || endPicker.getValue() == null) {
            errorLabel.setText("Pick the start and end dates before adding songs.");
            return;
        }

        DateRange range;
        try {
            range = new DateRange(startPicker.getValue().atStartOfDay(), endPicker.getValue().atStartOfDay());
        } catch (IllegalArgumentException e) {
            errorLabel.setText("End date must not be before the start date.");
            return;
        }
        errorLabel.setText("");
        currentRewind.setDateRange(range);

        Dialog<Song> dialog = new Dialog<>();
        dialog.setTitle("Manually Add Song");
        ButtonType addType = new ButtonType("Add Song", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(addType, ButtonType.CANCEL);

        URL css = getClass().getResource("/DRJS-prototype/style/theme.css");
        if (css != null) {
            dialog.getDialogPane().getStylesheets().add(css.toExternalForm());
        }

        TextField songTitle = new TextField();
        TextField artists = new TextField();
        artists.setPromptText("Separate with commas");
        TextField album = new TextField();
        TextField genres = new TextField();
        genres.setPromptText("Separate with commas");
        DatePicker listened = new DatePicker(startPicker.getValue());
        TextField plays = new TextField("1");
        Label dialogError = new Label();
        dialogError.getStyleClass().add("text-danger");

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));
        grid.addRow(0, new Label("Title"), songTitle);
        grid.addRow(1, new Label("Artist(s)"), artists);
        grid.addRow(2, new Label("Album"), album);
        grid.addRow(3, new Label("Genre(s)"), genres);
        grid.addRow(4, new Label("Date listened"), listened);
        grid.addRow(5, new Label("Play count"), plays);
        grid.add(dialogError, 0, 6, 2, 1);
        dialog.getDialogPane().setContent(grid);

        Button addButton = (Button) dialog.getDialogPane().lookupButton(addType);
        addButton.addEventFilter(ActionEvent.ACTION, event -> {
            String error = null;
            int playCount = -1;
            try {
                playCount = Integer.parseInt(plays.getText().trim());
            } catch (NumberFormatException ignored) {
            }

            if (songTitle.getText().trim().isEmpty()) {
                error = "Title is required.";
            } else if (splitList(artists.getText()).isEmpty()) {
                error = "At least one artist is required.";
            } else if (listened.getValue() == null) {
                error = "Pick the date listened.";
            } else if (!range.isInRange(listened.getValue().atStartOfDay())) {
                error = "Date must be within the rewind's date range.";
            } else if (playCount < 0) {
                error = "Play count must be a whole number.";
            }

            if (error != null) {
                dialogError.setText(error);
                event.consume();
            }
        });

        dialog.setResultConverter(button -> {
            if (button != addType) return null;
            return new Song("-1", songTitle.getText().trim(), splitList(artists.getText()),
                    new Album(album.getText().trim()), splitList(genres.getText()),
                    Integer.parseInt(plays.getText().trim()), listened.getValue());
        });

        dialog.showAndWait().ifPresent(song -> {
            currentRewind.addSong(song);
            refreshTracks();
        });
    }

    @FXML
    private void onCancel() {
        Navigator.show(Navigator.DASHBOARD);
    }

    /**
     * Checks the title and dates, then saves: creates a new rewind in CREATE mode or updates
     * the existing one in EDIT mode. Returns to the dashboard when done.
     */
    @FXML
    private void onSave() {
        String title = titleField.getText() == null ? "" : titleField.getText().trim();
        if (title.isEmpty()) {
            errorLabel.setText("Please enter a rewind title.");
            return;
        }
        if (startPicker.getValue() == null || endPicker.getValue() == null) {
            errorLabel.setText("Please pick a start and end date.");
            return;
        }

        DateRange range;
        try {
            range = new DateRange(startPicker.getValue().atStartOfDay(), endPicker.getValue().atStartOfDay());
        } catch (IllegalArgumentException e) {
            errorLabel.setText("End date must not be before the start date.");
            return;
        }

        currentRewind.setTitle(title);
        currentRewind.setDateRange(range);

        String strUserId = currentSession.getCurrentUser().getUserID();
        int intUserId = Integer.parseInt(strUserId);
        if (pageState == PageState.CREATE) {
            currentRewind.setRewindId(UUID.randomUUID().toString());
            currentSession.addRewind(currentRewind);

            if (strUserId == null || strUserId.isBlank()) {
                errorLabel.setText("Invalid user id. Go back to the dashboard and try again.");
                return;
            }
            rewindDao.create(intUserId, currentRewind);
        } else {
            if (strUserId == null || strUserId.isBlank()) {
                errorLabel.setText("Invalid user id. Go back to the dashboard and try again.");
                return;
            }
            rewindDao.update(intUserId, currentRewind);
            System.out.println("You are in the edit page.");
        }

        AnalysisReport report = new AnalysisReport();
        report.generateReport(currentRewind);
        currentRewind.setImagePath(report.getTopSongs().get(0).getImageUrl());

        Navigator.show(Navigator.DASHBOARD);
    }

    public PageState getPageState() {
        return pageState;
    }

    public void setPageState(PageState state) {
        pageState = state;
    }
}

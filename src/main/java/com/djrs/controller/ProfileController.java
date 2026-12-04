package com.djrs.controller;

import com.djrs.io.SongDao;
import com.djrs.io.SpotifyImporter;
import com.djrs.io.SpotifyImporter.ImportResult;
import com.djrs.model.Album;
import com.djrs.model.Song;
import com.djrs.model.User;
import com.djrs.model.UserSession;
import com.djrs.view.gui.Avatars;
import com.djrs.view.gui.SongArtCell;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Circle;
import javafx.stage.DirectoryChooser;
import javafx.stage.Stage;

import java.io.File;
import java.net.URL;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Controller for the profile modal (profile-modal.fxml): user info, the Spotify history import,
 * and the user's library (summary, charts, and an editable table of songs).
 */
public class ProfileController {
    private static final String THEME_CSS = "/DRJS-prototype/style/theme.css";

    @FXML private StackPane profilePictureSlot; // the profile picture selection will be moved in here
    @FXML private Circle profilePicture;
    @FXML private Label nameLabel;
    @FXML private Label usernameLabel;

    // ----- import -----
    @FXML private TextField folderField;
    @FXML private Button chooseButton;
    @FXML private Button importButton;
    @FXML private Button closeButton;
    @FXML private ProgressBar progressBar;
    @FXML private Label statusLabel;
    @FXML private HBox statsBox;
    @FXML private Label playsLabel;
    @FXML private Label podcastsLabel;
    @FXML private Label shortLabel;

    // ----- library -----
    @FXML private Label libraryStatus;
    @FXML private Label totalPlaysLabel;
    @FXML private Label songsCountLabel;
    @FXML private Label artistsCountLabel;
    @FXML private LineChart<String, Number> playsChart;
    @FXML private BarChart<Number, String> artistsChart;
    @FXML private TextField searchField;
    @FXML private Button editButton;
    @FXML private Button deleteButton;
    @FXML private TableView<Song> songsTable;
    @FXML private TableColumn<Song, Song> artColumn;
    @FXML private TableColumn<Song, String> titleColumn;
    @FXML private TableColumn<Song, String> artistColumn;
    @FXML private TableColumn<Song, String> albumColumn;
    @FXML private TableColumn<Song, String> genreColumn;
    @FXML private TableColumn<Song, String> dateColumn;
    @FXML private TableColumn<Song, Number> playsColumn;

    private final SongDao songDao = new SongDao();
    private final ObservableList<Song> allSongs = FXCollections.observableArrayList();
    private Path chosenFolder;

    @FXML
    private void initialize() {
        User user = UserSession.getInstance().getCurrentUser();

        String first = user.getFirstName() == null ? "" : user.getFirstName();
        String last = user.getLastName() == null ? "" : user.getLastName();
        String fullName = (first + " " + last).trim();
        nameLabel.setText(fullName.isEmpty() ? user.getUserName() : fullName);
        usernameLabel.setText("@" + user.getUserName());

        // Same picture as the nav bar avatar for now (MainViewController.getProfilePicture).
        Avatars.apply(profilePicture, user);

        setupTable();
        loadLibrary();
    }

    @FXML
    private void onChooseFolder() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Choose your Spotify export folder");

        File downloads = new File(System.getProperty("user.home"), "Downloads");
        if (downloads.isDirectory()) {
            chooser.setInitialDirectory(downloads);
        }

        File folder = chooser.showDialog(folderField.getScene().getWindow());
        if (folder != null) {
            chosenFolder = folder.toPath();
            folderField.setText(folder.getAbsolutePath());
            hideStatus();
        }
    }

    /** Imports the chosen Spotify history folder on a background thread, then reloads the library. */
    @FXML
    private void onImport() {
        if (chosenFolder == null) {
            showStatus("Choose a folder first.", false);
            return;
        }
        int userId = currentUserId();
        if (userId <= 0) {
            showStatus("Sign in to import your history.", false);
            return;
        }

        // Importing thousands of plays takes a moment, so it runs off the UI thread.
        Path folder = chosenFolder;
        Task<ImportResult> task = new Task<>() {
            @Override
            protected ImportResult call() throws Exception {
                return new SpotifyImporter().importFolder(folder, userId);
            }
        };
        task.setOnSucceeded(e -> {
            setBusy(false);
            showResult(task.getValue());
            loadLibrary();
        });
        task.setOnFailed(e -> {
            setBusy(false);
            Throwable error = task.getException();
            showStatus("Import failed: " + (error == null ? "unknown error" : error.getMessage()), false);
        });

        setBusy(true);
        Thread worker = new Thread(task, "spotify-import");
        worker.setDaemon(true);
        worker.start();
    }

    @FXML
    private void onClose() {
        ((Stage) closeButton.getScene().getWindow()).close();
    }

    private void showResult(ImportResult result) {
        if (result.rowsRead() == 0) {
            showStatus("No Streaming_History_Audio files found in that folder.", false);
            return;
        }
        showStatus("Import finished", true);
        playsLabel.setText(String.format("%,d", result.playsCounted()));
        podcastsLabel.setText(String.format("%,d", result.skippedNotATrack()));
        shortLabel.setText(String.format("%,d", result.skippedTooShort()));
        statsBox.setManaged(true);
        statsBox.setVisible(true);
    }

    private void setBusy(boolean busy) {
        progressBar.setProgress(busy ? ProgressBar.INDETERMINATE_PROGRESS : 0);
        progressBar.setManaged(busy);
        progressBar.setVisible(busy);
        chooseButton.setDisable(busy);
        importButton.setDisable(busy);
        if (busy) {
            hideStatus();
        }
    }

    private void showStatus(String message, boolean success) {
        statusLabel.getStyleClass().removeAll("alert-success", "alert-error");
        statusLabel.getStyleClass().add(success ? "alert-success" : "alert-error");
        statusLabel.setText(message);
        statusLabel.setManaged(true);
        statusLabel.setVisible(true);
        if (!success) {
            statsBox.setManaged(false);
            statsBox.setVisible(false);
        }
    }

    private void hideStatus() {
        statusLabel.setManaged(false);
        statusLabel.setVisible(false);
        statsBox.setManaged(false);
        statsBox.setVisible(false);
    }

    private void setupTable() {
        artColumn.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(d.getValue()));
        artColumn.setCellFactory(col -> new SongArtCell());
        titleColumn.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getTitle()));
        artistColumn.setCellValueFactory(d -> new SimpleStringProperty(String.join(", ", d.getValue().getArtists())));
        albumColumn.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getAlbum() != null ? d.getValue().getAlbum().getName() : ""));
        genreColumn.setCellValueFactory(d -> new SimpleStringProperty(String.join(", ", d.getValue().getGenres())));
        dateColumn.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getDateListened() != null ? d.getValue().getDateListened().toString() : ""));
        playsColumn.setCellValueFactory(d -> new SimpleIntegerProperty(d.getValue().getPlays()));

        // Search box filters the table; clicking a column header sorts it.
        FilteredList<Song> filtered = new FilteredList<>(allSongs, s -> true);
        searchField.textProperty().addListener((obs, old, text) -> {
            String q = text == null ? "" : text.trim().toLowerCase();
            filtered.setPredicate(song -> q.isEmpty() || matches(song, q));
        });
        SortedList<Song> sorted = new SortedList<>(filtered);
        sorted.comparatorProperty().bind(songsTable.comparatorProperty());
        songsTable.setItems(sorted);
        songsTable.setPlaceholder(new Label("No songs yet."));
        songsTable.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                onEditSong();
            }
        });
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

    /** Reads the user's songs from the database (off the UI thread), then redraws everything. */
    private void loadLibrary() {
        int userId = currentUserId();
        if (userId <= 0) {
            setLibraryMessage("Sign in to see your library.");
            return;
        }
        setLibraryMessage("Loading your library…");

        Task<List<Song>> task = new Task<>() {
            @Override
            protected List<Song> call() {
                return songDao.findByUser(userId);
            }
        };
        task.setOnSucceeded(e -> {
            allSongs.setAll(task.getValue());
            refreshLibrary();
        });
        task.setOnFailed(e -> setLibraryMessage("Couldn't load your library."));

        Thread worker = new Thread(task, "library-load");
        worker.setDaemon(true);
        worker.start();
    }

    /** Recalculates the summary tiles and both charts from the songs currently loaded. */
    private void refreshLibrary() {
        setLibraryMessage(allSongs.isEmpty() ? "No songs yet. Import your Spotify history above." : null);

        int totalPlays = 0;
        Set<String> songKeys = new HashSet<>();
        Map<String, Integer> artistPlays = new HashMap<>();
        TreeMap<YearMonth, Integer> playsPerMonth = new TreeMap<>();

        for (Song song : allSongs) {
            totalPlays += song.getPlays();
            String firstArtist = song.getArtists().isEmpty() ? "" : song.getArtists().get(0);
            songKeys.add(song.getTitle().toLowerCase() + "|" + firstArtist.toLowerCase());
            for (String artist : song.getArtists()) {
                artistPlays.merge(artist, song.getPlays(), Integer::sum);
            }
            if (song.getDateListened() != null) {
                playsPerMonth.merge(YearMonth.from(song.getDateListened()), song.getPlays(), Integer::sum);
            }
        }

        totalPlaysLabel.setText(String.format("%,d", totalPlays));
        songsCountLabel.setText(String.format("%,d", songKeys.size()));
        artistsCountLabel.setText(String.format("%,d", artistPlays.size()));

        // Plays per month, including months with no plays so the line doesn't skip gaps.
        XYChart.Series<String, Number> monthSeries = new XYChart.Series<>();
        if (!playsPerMonth.isEmpty()) {
            for (YearMonth m = playsPerMonth.firstKey(); !m.isAfter(playsPerMonth.lastKey()); m = m.plusMonths(1)) {
                monthSeries.getData().add(new XYChart.Data<>(m.toString(), playsPerMonth.getOrDefault(m, 0)));
            }
        }
        playsChart.getData().setAll(List.of(monthSeries));

        // Top 10 artists. Bars are listed bottom to top, so the list is added smallest first.
        List<Map.Entry<String, Integer>> top = new ArrayList<>(artistPlays.entrySet());
        top.sort((a, b) -> {
            int byPlays = Integer.compare(b.getValue(), a.getValue());
            return byPlays != 0 ? byPlays : a.getKey().compareTo(b.getKey());
        });
        if (top.size() > 10) {
            top = new ArrayList<>(top.subList(0, 10));
        }
        XYChart.Series<Number, String> artistSeries = new XYChart.Series<>();
        for (int i = top.size() - 1; i >= 0; i--) {
            artistSeries.getData().add(new XYChart.Data<>(top.get(i).getValue(), top.get(i).getKey()));
        }
        artistsChart.getData().setAll(List.of(artistSeries));
    }

    private void setLibraryMessage(String message) {
        boolean show = message != null && !message.isEmpty();
        libraryStatus.setText(show ? message : "");
        libraryStatus.setManaged(show);
        libraryStatus.setVisible(show);
    }

    // ======================= Edit / delete =======================

    @FXML
    private void onEditSong() {
        Song selected = songsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            setLibraryMessage("Select a song first.");
            return;
        }
        Song edited = showEditDialog(selected);
        if (edited == null) {
            return; // cancelled
        }
        if (songDao.update(currentUserId(), edited)) {
            allSongs.set(allSongs.indexOf(selected), edited);
            refreshLibrary();
        } else {
            setLibraryMessage("Couldn't save that change. Another row may already use that song and date.");
        }
    }

    @FXML
    private void onDeleteSong() {
        Song selected = songsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            setLibraryMessage("Select a song first.");
            return;
        }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete Song");
        confirm.setHeaderText("Delete \"" + selected.getTitle() + "\" on " + selected.getDateListened() + "?");
        confirm.setContentText("This can't be undone.");
        confirm.initOwner(closeButton.getScene().getWindow());
        ButtonType delete = new ButtonType("Delete", ButtonBar.ButtonData.OK_DONE);
        confirm.getButtonTypes().setAll(delete, ButtonType.CANCEL);
        addTheme(confirm.getDialogPane());

        confirm.showAndWait().ifPresent(choice -> {
            if (choice == delete) {
                int id = Integer.parseInt(selected.getSongID());
                if (songDao.delete(currentUserId(), id)) {
                    allSongs.remove(selected);
                    refreshLibrary();
                } else {
                    setLibraryMessage("Couldn't delete that song.");
                }
            }
        });
    }

    /** Shows the edit form. Returns the edited song, or null if the user cancelled. */
    private Song showEditDialog(Song song) {
        Dialog<Song> dialog = new Dialog<>();
        dialog.setTitle("Edit Song");
        dialog.initOwner(closeButton.getScene().getWindow());
        ButtonType saveType = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveType, ButtonType.CANCEL);
        addTheme(dialog.getDialogPane());

        TextField title = new TextField(song.getTitle());
        TextField artists = new TextField(String.join(", ", song.getArtists()));
        artists.setPromptText("Separate with commas");
        TextField album = new TextField(song.getAlbum() != null ? song.getAlbum().getName() : "");
        TextField genres = new TextField(String.join(", ", song.getGenres()));
        genres.setPromptText("Separate with commas");
        DatePicker listened = new DatePicker(song.getDateListened());
        TextField plays = new TextField(String.valueOf(song.getPlays()));
        Label error = new Label();
        error.getStyleClass().add("alert-error");

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));
        grid.addRow(0, new Label("Title"), title);
        grid.addRow(1, new Label("Artist(s)"), artists);
        grid.addRow(2, new Label("Album"), album);
        grid.addRow(3, new Label("Genre(s)"), genres);
        grid.addRow(4, new Label("Date listened"), listened);
        grid.addRow(5, new Label("Play count"), plays);
        grid.add(error, 0, 6, 2, 1);
        dialog.getDialogPane().setContent(grid);

        Button saveButton = (Button) dialog.getDialogPane().lookupButton(saveType);
        saveButton.addEventFilter(ActionEvent.ACTION, event -> {
            int playCount = -1;
            try {
                playCount = Integer.parseInt(plays.getText().trim());
            } catch (NumberFormatException ignored) {
            }

            String problem = null;
            if (title.getText().trim().isEmpty()) {
                problem = "Title is required.";
            } else if (listened.getValue() == null) {
                problem = "Pick the date listened.";
            } else if (playCount < 0) {
                problem = "Play count must be a whole number.";
            }
            if (problem != null) {
                error.setText(problem);
                event.consume();
            }
        });

        dialog.setResultConverter(button -> {
            if (button != saveType) {
                return null;
            }
            return new Song(song.getSongID(), title.getText().trim(), splitList(artists.getText()),
                    new Album(album.getText().trim()), splitList(genres.getText()),
                    Integer.parseInt(plays.getText().trim()), listened.getValue());
        });

        return dialog.showAndWait().orElse(null);
    }

    // ======================= Helpers =======================

    private void addTheme(javafx.scene.control.DialogPane pane) {
        URL css = getClass().getResource(THEME_CSS);
        if (css != null) {
            pane.getStylesheets().add(css.toExternalForm());
        }
    }

    private ArrayList<String> splitList(String text) {
        ArrayList<String> items = new ArrayList<>();
        if (text == null) {
            return items;
        }
        for (String part : text.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                items.add(trimmed);
            }
        }
        return items;
    }

    private int currentUserId() {
        try {
            return Integer.parseInt(UserSession.getInstance().getCurrentUser().getUserID());
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}

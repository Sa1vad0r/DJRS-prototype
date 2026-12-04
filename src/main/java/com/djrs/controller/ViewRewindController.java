
package com.djrs.controller;

import com.djrs.model.AnalysisReport;
import com.djrs.model.Rewind;
import com.djrs.model.Song;
import com.djrs.view.gui.Navigator;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.PieChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.paint.Paint;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;

import java.util.Map;

/**
 * Controller for rewind-view.fxml.
 * One FXML holds all 4 slides; this class shows one at a time.
 */
public class ViewRewindController {

    private static final String LIBRARY_FXML = "/DRJS-prototype/layouts/dashboard.fxml";

    @FXML private StackPane slideStack;
    @FXML private HBox segmentBar;
    @FXML private VBox genreLegendVbox;
    @FXML BorderPane root;
    @FXML private Button prevButton;
    @FXML private Button nextButton;
    @FXML private PieChart genreChart;
    @FXML private Circle artistCircle;
    @FXML private Rectangle songRectangle;
    @FXML private Label rewindNameLabel;
    @FXML private Label songCountLabel;
    @FXML private Label songPlaysLabel;
    @FXML private Label topSongLabel;
    @FXML private Label topSongArtistLabel;
    @FXML private Label artistNameLabel;
    @FXML private Label artistPlaysLabel;
    @FXML private Label topGenreLabel;
    @FXML private Label topGenresNumLabel;

    private int index = 0;
    private AnalysisReport report;
    private Rewind currentRewind;

    public ViewRewindController(Rewind currentRewind) {
        this.currentRewind = currentRewind;
    }

    /** Runs automatically once, right after the FXML finishes loading. */
    @FXML
    public void initialize() {
        report = new AnalysisReport();
        report.generateReport(currentRewind); // Generate statistics report for rewind

        getStats();

        Platform.runLater(() -> root.requestFocus()); // Don't focus on anything when loading the rewind
        show(0);
    }

    private void getStats() {
        rewindNameLabel.setText(currentRewind.getTitle()); // Set the rewind title

        // First page: total plays
        String totalPlays = report.getTotalPlays() + " songs";
        songCountLabel.setText(totalPlays);

        // Second page: top song
        if (!report.getTopSongs().isEmpty()) {
            Song topSong = report.getTopSongs().get(0);
            String topSongPlays = String.valueOf(topSong.getPlays());
            topSongLabel.setText(topSong.getTitle());
            if (!topSong.getArtists().isEmpty()) {
                topSongArtistLabel.setText(topSong.getArtists().get(0));
            }
            songPlaysLabel.setText(topSongPlays);
        }

        // Third page: top artist
        if (!report.getTopArtists().isEmpty()) {
            Map.Entry<String, Integer> topArist = report.getTopArtists().get(0);
            String artist = topArist.getKey();
            String artistPlays = String.valueOf(topArist.getValue());
            artistNameLabel.setText(artist);
            artistPlaysLabel.setText(artistPlays);
        }

        // Fourth page: top genre chart
        if (!report.getTopGenres().isEmpty()) {
            String genre = report.getTopGenres().get(0).getKey();
            String genresNum = String.valueOf(report.getTopGenres().size());
            populateGenreChart();
            topGenreLabel.setText(genre);
            topGenresNumLabel.setText(genresNum);
        }

        getStatImages(); // Get images for the first and second pages
    }

    private void getGenreLegend(double pieTotal) {
        for (PieChart.Data slice : genreChart.getData()) {
            double percentage = (slice.getPieValue() / pieTotal) * 100;

            // Create colored circle after the chart has been populated
            Circle colorCircle = new Circle(4);

            // Wait until CSS has been applied to the chart, then copy the slice's color
            Platform.runLater(() -> colorCircle.setFill(getSliceColor(slice)));

            HBox entry = new HBox(10);
            entry.setAlignment(Pos.CENTER_LEFT);

            Label name = new Label(slice.getName());
            name.getStyleClass().add("card-meta");

            Label percentageLabel = new Label(
                    String.format("%.1f%%", percentage)
            );
            percentageLabel.getStyleClass().add("card-meta");

            entry.getChildren().addAll(
                    colorCircle,
                    name,
                    percentageLabel
            );
            genreLegendVbox.getChildren().add(entry);
        }
    }

    /** Reads the color JavaFX gave a pie slice so the legend dots can match it. */
    private Paint getSliceColor(PieChart.Data slice) {
        Node node = slice.getNode();
        node.applyCss(); // make sure the slice's styles are resolved

        if (node instanceof Region) {
            Region region = (Region) node;
            if (region.getBackground() != null && !region.getBackground().getFills().isEmpty()) {
                return region.getBackground().getFills().get(0).getFill();
            }
        }
        return Color.GRAY; // fallback so the circle is never invisible
    }

    /** Fills the pie chart from the report's genre totals, then builds the legend. */
    private void populateGenreChart() {
        // Clear any data before populating
        genreChart.getData().clear();
        genreLegendVbox.getChildren().clear();

        // Calculate the total genre plays
        double total = report.getTopGenres().stream().mapToDouble(Map.Entry::getValue).sum();

        if (total == 0)
        {
            return;
        }

        // Populate pie chart
        int colorIndex = 0;
        for (Map.Entry<String, Integer> genre : report.getTopGenres()) {
            String genreName = genre.getKey();
            int genrePlays = genre.getValue();

            // Add genre with its plays to the pie chart
            genreChart.getData().add(
                    new PieChart.Data(genreName, genrePlays)
            );
        }

        getGenreLegend(total); // Create the legend after the chart has been populated
    }

    private void getStatImages() {
        String songImageURL = report.getTopSongs().get(0).getImageUrl();
        System.out.println("URL: " + songImageURL);
        Image songImage = new Image(songImageURL);
        Image artistImage = new Image(songImageURL);
        songRectangle.setFill(new ImagePattern(songImage));
        artistCircle.setFill(new ImagePattern(artistImage));
    }

    /** Goes to the next slide, or back to the library after the last one. */
    @FXML
    private void onNext() {
        if (index < lastIndex()) {
            index++;
            show(index);
        } else {
            goToLibrary();
        }
    }

    /** Goes back one slide (does nothing on the first slide). */
    @FXML
    private void onPrevious() {
        if (index > 0) {
            index--;
            show(index);
        }
    }

    @FXML
    private void onClose() {
        System.out.println("Closing rewind...");
        goToLibrary();
    }

    private int lastIndex() {
        return slideStack.getChildren().size() - 1;
    }

    /** Shows slide number i and hides the rest. */
    private void show(int i) {
        for (int n = 0; n < slideStack.getChildren().size(); n++) {
            Node slide = slideStack.getChildren().get(n);
            boolean isThisOne = (n == i);
            slide.setVisible(isThisOne);
            slide.setManaged(isThisOne);
        }

        for (int n = 0; n < segmentBar.getChildren().size(); n++) {
            Node segment = segmentBar.getChildren().get(n);
            segment.getStyleClass().remove("segment-active");
            if (n <= i) {
                segment.getStyleClass().add("segment-active");
            }
        }

        prevButton.setDisable(i == 0);
        nextButton.setText(i == lastIndex() ? "Back To Library  →" : "Next  →");
    }

    /** Swaps the screen in the current Scene (the stylesheet stays attached). */
    private void goToLibrary() {
        Navigator.show(Navigator.DASHBOARD);
//        try {
//            var root = new FXMLLoader(getClass().getResource(LIBRARY_FXML)).load();
//            nextButton.getScene().setRoot((javafx.scene.Parent) root);
//        } catch (IOException e) {
//            e.printStackTrace();
//        }
    }
}
 
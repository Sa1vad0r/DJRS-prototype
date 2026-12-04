package com.djrs.view.gui;

import com.djrs.io.SpotifyArtService;
import com.djrs.model.Song;
import javafx.application.Platform;
import javafx.scene.control.TableCell;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

public class SongArtCell extends TableCell<Song, Song> {
    private static final double SIZE = 40;
    private final ImageView imageView = new ImageView();

    public SongArtCell() {
        imageView.setFitWidth(SIZE);
        imageView.setFitHeight(SIZE);
        imageView.setPreserveRatio(true);
        showPlaceholder();
    }

    @Override
    protected void updateItem(Song song, boolean empty) {
        super.updateItem(song, empty);

        if (empty || song == null) {
            setGraphic(null);
            return;
        }

        setGraphic(imageView);
        showPlaceholder();

        SpotifyArtService.imageUrlAsync(song, url -> Platform.runLater(() -> {
            if (url != null) {
                imageView.setImage(new Image(url, SIZE, SIZE, true, true, true));
            } else {
                showPlaceholder();
            }
        }));
    }

    private void showPlaceholder() {
        imageView.setImage(null);
        imageView.setStyle("-fx-background-color: #d0d0d0;");
    }
}

package com.djrs.view.gui;

import com.djrs.io.SpotifyArtService;
import com.djrs.model.Song;
import javafx.application.Platform;
import javafx.scene.control.TableCell;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

/**
 * A table cell that shows a song's cover art. Use it for a TableColumn<Song, Song>
 * whose value is the Song itself:
 *
 *   artColumn.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(d.getValue()));
 *   artColumn.setCellFactory(col -> new SongArtCell());
 */
public class SongArtCell extends TableCell<Song, Song> {
    public static final double SIZE = 40;
    private final ImageView view = new ImageView();

    public SongArtCell() {
        view.setFitWidth(SIZE);
        view.setFitHeight(SIZE);
        view.setPreserveRatio(true);
    }

    @Override
    protected void updateItem(Song song, boolean empty) {
        super.updateItem(song, empty);
        view.setImage(null);
        if (empty || song == null) {
            setGraphic(null);
            return;
        }
        setGraphic(view);
        // Table rows get reused while scrolling, so only paint if this cell still shows the same song.
        SpotifyArtService.imageUrlAsync(song, url -> {
            if (url == null) {
                return;
            }
            Platform.runLater(() -> {
                if (getItem() == song) {
                    view.setImage(new Image(url, SIZE, SIZE, true, true, true));
                }
            });
        });
    }
}

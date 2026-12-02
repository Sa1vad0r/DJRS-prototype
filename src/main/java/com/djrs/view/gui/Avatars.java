package com.djrs.view.gui;

import com.djrs.model.User;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Circle;

import java.net.URL;
import java.util.List;

/**
 * The built-in profile pictures. They live inside the app (src/main/resources),
 * and each user just remembers the FILE NAME of the one they picked.
 */
public final class Avatars {

    /** Folder inside src/main/resources that holds the pictures. Change if yours is named differently. */
    private static final String BASE_PATH = "/DRJS-prototype/images/pfps/";

    /**
     * The picture choices, in the order they appear in the picker.
     * These names must match the files in the folder above EXACTLY (spelling, capitals, .png/.jpg).
     */
    public static final List<String> CHOICES = List.of(
            "commando.png", "djLanceRock.png", "killerQueen.png", "kingCrimson.png", "miku.png",
            "musicLady.png", "red.png", "spongebob.png", "teto.png", "triple-t.png");

    /** Everyone who hasn't picked a picture (including every new account) gets this one. Must be in CHOICES. */
    public static final String DEFAULT_PICTURE = "commando.png";

    private Avatars() { }

    /**
     * The picture to actually show for a saved value: the saved file name if it's one of CHOICES,
     * otherwise the default (blank, null, or an old/unknown value).
     */
    public static String resolve(String savedFileName) {
        return (savedFileName != null && CHOICES.contains(savedFileName)) ? savedFileName : DEFAULT_PICTURE;
    }

    /** Paints the user's chosen picture into a circle, or the default picture if they haven't chosen one. */
    public static void apply(Circle circle, User user) {
        if (user == null) {
            return;
        }
        paint(circle, resolve(user.getProfilePicturePath()));
    }

    /**
     * Paints one picture (by file name) into a circle, center-cropped to a square so it isn't stretched.
     * Does nothing if the name isn't in CHOICES or the file can't be loaded.
     */
    public static void paint(Circle circle, String fileName) {
        if (circle == null || fileName == null || !CHOICES.contains(fileName)) {
            return;
        }

        URL url = Avatars.class.getResource(BASE_PATH + fileName);
        if (url == null) {
            System.out.println("[Avatars] Missing image: " + BASE_PATH + fileName);
            return;
        }

        Image img = new Image(url.toExternalForm());
        if (img.isError() || img.getPixelReader() == null) {
            return;
        }

        int side = (int) Math.min(img.getWidth(), img.getHeight());
        int x = (int) ((img.getWidth() - side) / 2);
        int y = (int) ((img.getHeight() - side) / 2);
        WritableImage square = new WritableImage(img.getPixelReader(), x, y, side, side);

        circle.setFill(new ImagePattern(square));
    }
}

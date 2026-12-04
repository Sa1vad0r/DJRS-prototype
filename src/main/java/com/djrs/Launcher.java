package com.djrs;

import com.djrs.io.Database;
import com.djrs.view.gui.ThemePreview;
import javafx.application.Application;

/**
 * Run THIS class to start the app (not MainApplication). It does not extend Application, because
 * a main class that extends Application makes the JVM demand JavaFX on the module path.
 *   (no args) -> the real app (MainApplication)
 *   preview   -> the theme demo (ThemePreview)
 */
public class Launcher {
    /** Sets up the database first, then starts the theme demo (arg "preview") or the real app. */
    public static void main(String[] args) {
        Database.init();
        if (args.length > 0 && args[0].equalsIgnoreCase("preview")) {
            Application.launch(ThemePreview.class, args);
        } else {
            MainApplication.main(args);
        }
    }
}

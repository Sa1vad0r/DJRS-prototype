package com.djrs.controller;

import com.djrs.io.RewindDao;
import com.djrs.io.UserDao;
import com.djrs.model.User;
import com.djrs.model.UserSession;
import com.djrs.view.gui.AvatarPicker;
import com.djrs.view.gui.Avatars;
import com.djrs.view.gui.Navigator;
import javafx.animation.PauseTransition;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.util.Duration;

import java.net.URL;
import java.util.Optional;

/**
 * Controller for settings.fxml.
 * Every @FXML field name must match a fx:id in the FXML,
 * and every @FXML method must match an onAction="#..." in the FXML.
 */
public class SettingsController {

    /** Change this to match whatever your create-account screen requires. */
    private static final int MIN_PASSWORD_LENGTH = 4;

    @FXML private Circle bigProfileCircle;
    @FXML private Circle littleProfileCircle;

    @FXML private TextField displayNameField;
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;

    @FXML private Label profileToast;
    @FXML private Label passwordToast;
    @FXML private Label dataToast;

    @FXML private Label profileError;
    @FXML private Label passwordError;
    @FXML private Label dangerError;

    private final UserSession session = UserSession.getInstance();
    private final UserDao userDao = new UserDao();
    private final RewindDao rewindDao = new RewindDao();

    /** Runs once after the FXML loads: fills the fields from the logged-in user. */
    @FXML
    private void initialize() {
        paintProfilePictures();
        User user = session.getCurrentUser();

        displayNameField.setText((nz(user.getFirstName()) + " " + nz(user.getLastName())).trim());
        usernameField.setText(nz(user.getUserName()));

        hide(profileError);
        hide(passwordError);
        hide(dangerError);
    }

    /** Paints the signed-in user's chosen picture into both circles (gray if they haven't chosen one). */
    private void paintProfilePictures() {
        User user = session.getCurrentUser();
        Avatars.apply(littleProfileCircle, user);
        Avatars.apply(bigProfileCircle, user);
    }


    // ---------- Back to Dashboard ----------
    @FXML
    private void onBack() {
        Navigator.show(Navigator.DASHBOARD);
    }

    // ---------- Profile ----------

    @FXML
    private void onChangePicture(ActionEvent event) {
        hide(profileError);

        User current = session.getCurrentUser();
        if (idOf(current) <= 0) {
            showError(profileError, "No user is signed in.");
            return;
        }

        // 1. Pop-up with the built-in pictures. The window comes from the button that was clicked.
        Optional<String> choice = AvatarPicker.show(
                ((Node) event.getSource()).getScene().getWindow(), current.getProfilePicturePath());
        if (choice.isEmpty()) {
            return;   // they pressed Cancel
        }
        String fileName = choice.get();

        // 2. Save it to the database so it survives signing out
        if (!userDao.updateProfilePicture(idOf(current), fileName)) {
            showError(profileError, "Couldn't save your picture. Try again.");
            return;
        }

        // 3. Remember it on the signed-in user and repaint (the dashboard repaints when it loads)
        current.setProfilePicturePath(fileName);
        paintProfilePictures();
        showToast(profileToast);
    }

    @FXML
    private void onSaveProfile() {
        hide(profileError);

        String displayName = displayNameField.getText().trim();
        String username = usernameField.getText().trim();

        // 1. Check the inputs
        if (displayName.isEmpty()) {
            showError(profileError, "Display name can't be empty.");
            return;
        }
        if (username.isEmpty()) {
            showError(profileError, "Username can't be empty.");
            return;
        }

        User current = session.getCurrentUser();
        if (nz(current.getUserID()).isEmpty()) {
            showError(profileError, "No user is signed in.");
            return;
        }

        // 2. Load the saved users and make sure the username isn't taken by someone else
        User taken = userDao.findByUsername(username);
        if (taken != null && !nz(taken.getUserID()).equals(current.getUserID())) {
            showError(profileError, "That username is already taken.");
            return;
        }

        int userId = idOf(current);
        if (userId <= 0 || userDao.findById(userId) == null) {
            showError(profileError, "Couldn't find your account in the saved data.");
            return;
        }

        // 3. "Tripple T" -> first name "Tripple", last name "T"
        String[] parts = displayName.split("\\s+", 2);
        String first = parts[0];
        String last = parts.length > 1 ? parts[1] : "";

        // 4. Save to the database, then update the signed-in user so the rest of the app sees it
        if (!userDao.updateProfile(userId, first, last, username)) {
            showError(profileError, "Couldn't save your changes. Try again.");
            return;
        }
        current.setFirstName(first);
        current.setLastName(last);
        current.setUserName(username);

        showToast(profileToast);
    }

    // ---------- Security ----------

    /** Checks the new password (not blank, long enough) and saves it for the signed-in user. */
    @FXML
    private void onSavePassword() {
        hide(passwordError);

        String newPassword = passwordField.getText();

        if (newPassword.isBlank()) {
            showError(passwordError, "Password can't be empty.");
            return;
        }
        if (newPassword.length() < MIN_PASSWORD_LENGTH) {
            showError(passwordError, "Password must be at least " + MIN_PASSWORD_LENGTH + " characters.");
            return;
        }

        User current = session.getCurrentUser();
        if (nz(current.getUserID()).isEmpty()) {
            showError(passwordError, "No user is signed in.");
            return;
        }

        int userId = idOf(current);
        if (userId <= 0 || userDao.findById(userId) == null) {
            showError(passwordError, "Couldn't find your account in the saved data.");
            return;
        }

        // IMPORTANT: stored as plain text on purpose. PasswordHasher.checkPassword() compares
        // plain equality, so saving PasswordHasher.hash(...) here would lock the user out.
        // When you add real hashing, change BOTH PasswordHasher methods, then use hash() here.
        if (!userDao.updatePassword(userId, newPassword)) {
            showError(passwordError, "Couldn't save your password. Try again.");
            return;
        }
        current.setPasswordHash(newPassword);

        passwordField.clear();
        showToast(passwordToast);
    }

    // ---------- Danger Zone ----------

    @FXML
    private void onDeleteData() {
        hide(dangerError);
        if (confirm("Data", "Delete all of your rewinds? This cannot be undone.")) {
            int userId = idOf(session.getCurrentUser());
            if (userId > 0 && !rewindDao.deleteAllForUser(userId)) {
                showError(dangerError, "Couldn't delete your rewinds. Try again.");
                return;
            }
            session.getUserRewinds().clear();
            showToast(dataToast);
        }
    }

    /** After confirmation, deletes the account (its rewinds and songs go with it) and returns to login. */
    @FXML
    private void onDeleteAccount() {
        hide(dangerError);
        if (!confirm("Account", "Delete your account? This cannot be undone.")) {
            return;
        }

        User current = session.getCurrentUser();
        int userId = idOf(current);

        // Deleting the user also deletes their rewinds and songs (database cascade)
        if (userId <= 0 || !userDao.deleteUser(userId)) {
            showError(dangerError, "Couldn't delete your account. Try again.");
            return;
        }

        session.getUserRewinds().clear();
        session.setCurrentUser(new User());
        Navigator.show(Navigator.LOGIN);
    }

    // ---------- Sign Out ----------

    @FXML
    private void onSignOut() {
        session.setCurrentUser(new User());
        Navigator.show(Navigator.LOGIN);
    }

    // ---------- helpers ----------

    /** The user's database id as a number, or -1 if nobody is signed in. */
    private int idOf(User user) {
        try {
            return Integer.parseInt(nz(user.getUserID()));
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    /** null -> "" so we never crash on a missing field. */
    private String nz(String s) {
        return s == null ? "" : s;
    }

    private void showError(Label label, String message) {
        label.setText(message);
        label.setVisible(true);
        label.setManaged(true);
    }

    private void hide(Label label) {
        label.setVisible(false);
        label.setManaged(false);
    }

    /** Shows a toast label for 3 seconds, then hides it again. */
    private void showToast(Label toast) {
        toast.setVisible(true);
        toast.setManaged(true);
        PauseTransition wait = new PauseTransition(Duration.seconds(3));
        wait.setOnFinished(e -> hide(toast));
        wait.play();
    }

    /** Pops up a Delete/Cancel box (themed like the delete-rewind box). True if Delete was clicked. */
    private boolean confirm(String toDelete, String subtitleText) {
        Alert confirm = new Alert(Alert.AlertType.ERROR);
        confirm.setTitle("Delete " + toDelete);
        confirm.setGraphic(null);

        // Warning icon is optional: if the file is missing the box still opens
        URL warningUrl = getClass().getResource("/DRJS-prototype/images/icons/delete-warning.png");
        ImageView warningIcon = null;
        if (warningUrl == null) {
            System.out.println("[Icons] Missing icon: /DRJS-prototype/images/icons/delete-warning.png");
        } else {
            warningIcon = new ImageView(new Image(warningUrl.toExternalForm()));
        }

        // Setting up labels and buttons
        Label deleteLabel = new Label("Delete " + toDelete + "?");
        deleteLabel.getStyleClass().add("title");
        Label subtitle = new Label(subtitleText);
        subtitle.getStyleClass().add("subtitle");

        VBox headerVBox = new VBox(deleteLabel, subtitle);
        headerVBox.setAlignment(Pos.CENTER_LEFT);
        HBox header = new HBox(10);
        if (warningIcon != null) {
            header.getChildren().add(warningIcon);
        }
        header.getChildren().add(headerVBox);
        header.setAlignment(Pos.CENTER_LEFT);
        confirm.getDialogPane().setHeader(header);

        ButtonType delete = new ButtonType("Delete", ButtonBar.ButtonData.OK_DONE);
        confirm.getButtonTypes().setAll(delete, ButtonType.CANCEL);

        Button cancel = (Button) confirm.getDialogPane().lookupButton(ButtonType.CANCEL);
        cancel.getStyleClass().add("button-secondary");
        Button deleteButton = (Button) confirm.getDialogPane().lookupButton(delete);
        deleteButton.getStyleClass().add("button-danger");

        Label first = new Label("Are you sure you want to delete ");
        Label titleLabel = new Label(toDelete);
        Label last = new Label("?");

        first.getStyleClass().add("subtitle");
        titleLabel.getStyleClass().add("subtitle-bold");
        last.getStyleClass().add("subtitle");

        HBox body = new HBox(0, first, titleLabel, last);
        body.setAlignment(Pos.CENTER);

        VBox content = new VBox(10, new Separator(), body);
        content.setAlignment(Pos.CENTER);
        content.setFillWidth(true);
        content.setMaxWidth(Double.MAX_VALUE);

        confirm.getDialogPane().setContent(content);

        URL css = getClass().getResource("/DRJS-prototype/style/theme.css");
        if (css != null) {
            confirm.getDialogPane().getStylesheets().add(css.toExternalForm());
        }

        // Compare with OUR "Delete" button type (not ButtonType.OK, which is a different button)
        return confirm.showAndWait().filter(b -> b == delete).isPresent();
    }
}

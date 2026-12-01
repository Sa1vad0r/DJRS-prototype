package com.djrs.controller;

import com.djrs.model.User;
import com.djrs.model.UserSession;
import com.djrs.model.UsersData;
import com.djrs.view.gui.AvatarPicker;
import com.djrs.view.gui.Avatars;
import com.djrs.view.gui.Navigator;
import javafx.animation.PauseTransition;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.shape.Circle;
import javafx.util.Duration;

import java.net.URL;
import java.util.Optional;

/**
 * Controller for settings-view.fxml.
 * Every @FXML field name must match an fx:id in the FXML,
 * and every @FXML method must match an onAction="#..." in the FXML.
 */
public class SettingsController {

    /** Change this to match whatever your create-account screen requires. */
    private static final int MIN_PASSWORD_LENGTH = 4;

    @FXML private TextField displayNameField;
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;

    @FXML private Label profileToast;
    @FXML private Label passwordToast;
    @FXML private Label dataToast;
    @FXML private Label pictureToast;

    @FXML private Circle profileAvatar;   // the big circle in the Profile section
    @FXML private Circle navAvatar;       // the small circle in the top bar

    @FXML private Label profileError;
    @FXML private Label passwordError;
    @FXML private Label dangerError;

    private final UserSession session = UserSession.getInstance();

    /** Runs once after the FXML loads: fills the fields from the logged-in user. */
    @FXML
    private void initialize() {
        User user = session.getCurrentUser();

        displayNameField.setText((nz(user.getFirstName()) + " " + nz(user.getLastName())).trim());
        usernameField.setText(nz(user.getUserName()));

        Avatars.apply(profileAvatar, user);
        Avatars.apply(navAvatar, user);

        hide(profileError);
        hide(passwordError);
        hide(dangerError);
    }

    // ---------- top bar ----------

    @FXML
    private void onBack() {
        Navigator.show(Navigator.DASHBOARD);
    }

    // ---------- Profile ----------

    @FXML
    private void onChangePicture(ActionEvent event) {
        hide(profileError);

        User current = session.getCurrentUser();
        if (nz(current.getUserID()).isEmpty()) {
            showError(profileError, "No user is signed in.");
            return;
        }

        // 1. Open the pop-up with the built-in pictures and wait for a choice
        // The window comes from the button that was clicked, so this works even if a circle's fx:id is missing
        Optional<String> choice = AvatarPicker.show(
                ((Node) event.getSource()).getScene().getWindow(), current.getProfilePicturePath());
        if (choice.isEmpty()) {
            return;   // they pressed Cancel or closed the pop-up
        }
        String fileName = choice.get();

        // 2. Find their saved record and remember the choice
        UsersData data = loadUsers();
        User stored = findById(data, current.getUserID());
        if (stored == null) {
            showError(profileError, "Couldn't find your account in the saved data.");
            return;
        }
        stored.setProfilePicturePath(fileName);

        // 3. Save, update the signed-in user, and repaint both circles
        if (!data.saveDataToFile()) {
            showError(profileError, "Couldn't save your picture. Try again.");
            return;
        }
        current.setProfilePicturePath(fileName);
        Avatars.apply(profileAvatar, current);
        Avatars.apply(navAvatar, current);

        showToast(pictureToast);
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
        UsersData data = loadUsers();
        User taken = data.findUser(username);
        if (taken != null && !nz(taken.getUserID()).equals(current.getUserID())) {
            showError(profileError, "That username is already taken.");
            return;
        }

        User stored = findById(data, current.getUserID());
        if (stored == null) {
            showError(profileError, "Couldn't find your account in the saved data.");
            return;
        }

        // 3. "Tripple T" -> first name "Tripple", last name "T"
        String[] parts = displayName.split("\\s+", 2);
        String first = parts[0];
        String last = parts.length > 1 ? parts[1] : "";

        stored.setFirstName(first);
        stored.setLastName(last);
        stored.setUserName(username);

        // 4. Save to the file, then update the signed-in user so the rest of the app sees it
        if (!data.saveDataToFile()) {
            showError(profileError, "Couldn't save your changes. Try again.");
            return;
        }
        current.setFirstName(first);
        current.setLastName(last);
        current.setUserName(username);

        showToast(profileToast);
    }

    // ---------- Security ----------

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

        UsersData data = loadUsers();
        User stored = findById(data, current.getUserID());
        if (stored == null) {
            showError(passwordError, "Couldn't find your account in the saved data.");
            return;
        }

        // IMPORTANT: stored as plain text on purpose. PasswordHasher.checkPassword() compares
        // plain equality, so saving PasswordHasher.hash(...) here would lock the user out.
        // When you add real hashing, change BOTH PasswordHasher methods, then use hash() here.
        stored.setPasswordHash(newPassword);

        if (!data.saveDataToFile()) {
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
        if (confirm("Delete all of your rewinds? This cannot be undone.")) {
            session.getUserRewinds().clear();
            showToast(dataToast);
        }
    }

    @FXML
    private void onDeleteAccount() {
        hide(dangerError);
        if (!confirm("Delete your account? This cannot be undone.")) {
            return;
        }

        User current = session.getCurrentUser();
        UsersData data = loadUsers();
        User stored = findById(data, current.getUserID());

        // deleteUser() saves the file itself and returns false on any problem
        if (stored == null || !data.deleteUser(stored)) {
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

    /** Reads data/usersData.json into a fresh UsersData. */
    private UsersData loadUsers() {
        UsersData data = new UsersData();
        data.loadUsersData();
        return data;
    }

    /** Finds the saved copy of a user by their id (the id never changes, unlike the username). */
    private User findById(UsersData data, String id) {
        for (User u : data.getUsers()) {
            if (nz(u.getUserID()).equals(nz(id))) {
                return u;
            }
        }
        return null;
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

    /** Pops up an OK/Cancel box (themed like the delete-rewind box). True if OK was clicked. */
    private boolean confirm(String toDelete, String subtitleText) {
        Alert confirm = new Alert(Alert.AlertType.ERROR);
        confirm.setTitle("Delete " + toDelete);
        confirm.setGraphic(new ImageView(new Image(getClass().getResource("/DRJS-prototype/images/delete-warning.png").toExternalForm())));

        // Setting up labels and buttons
        Label deleteLabel = new Label("Delete " + toDelete + "?");
        deleteLabel.getStyleClass().add("title");
        Label subtitle = new Label(subtitleText);
        subtitle.getStyleClass().add("subtitle");

        VBox headerVBox = new VBox(deleteLabel, subtitle);
        HBox header = new HBox(10, confirm.getGraphic(), headerVBox);
        headerVBox.setAlignment(Pos.CENTER_LEFT);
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
            alert.getDialogPane().getStylesheets().add(css.toExternalForm());
        }

        return alert.showAndWait().filter(b -> b == ButtonType.OK).isPresent();
    }
}

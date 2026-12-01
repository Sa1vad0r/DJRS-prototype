package com.djrs.controller;

import com.djrs.io.PasswordHasher;
import com.djrs.io.UserDao;
import com.djrs.model.User;
import com.djrs.model.UserSession;
import com.djrs.view.gui.Navigator;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

import java.util.UUID;

public class SignUpController {
    UserSession currentSession;
    UserDao userDao;

    @FXML private TextField lastnameField;
    @FXML private TextField nameField;
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;

    public SignUpController() {
        this(UserSession.getInstance());
    }

    public SignUpController(UserSession currentSession) {
        this.currentSession = currentSession;
    }

    public void initialize() {
        userDao = new UserDao();

        // Load system configuration data:
        System.out.println("[Controller]: Loading system configuration data...");
    }

    @FXML
    private void goToSignIn() {
        Navigator.show(Navigator.LOGIN);
    }

    @FXML
    private void onSignUp() {
        String first = nameField.getText() == null ? "" : nameField.getText().trim();
        String last = lastnameField.getText() == null ? "" : lastnameField.getText().trim();
        String username = usernameField.getText() == null ? "" : usernameField.getText().trim();
        String password = passwordField.getText() == null ? "" : passwordField.getText();

        if (username.isEmpty() || password.isEmpty()) {
            errorLabel.setText("Username and password are required.");
            return;
        }
        if (userDao.findByUsername(username) != null) {
            errorLabel.setText("That username is already taken.");
            return;
        }

        String id = UUID.randomUUID().toString();
        String passwordHash = PasswordHasher.hash(password);
        User newUser = new User(id, first, last, username, passwordHash);
        if (!userDao.addUser(newUser)) {
            errorLabel.setText("Could not create account. Try again.");
            return;
        }

        // Re-read so the user has the real id the database gave it.
        currentSession.setCurrentUser(userDao.findByUsername(username));
        Navigator.show(Navigator.DASHBOARD);
    }
}

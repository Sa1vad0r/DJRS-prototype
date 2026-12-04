package com.djrs.io;

import at.favre.lib.crypto.bcrypt.BCrypt;

import java.util.Arrays;

public class PasswordHasher {
    private static final int COST = 12; // Cost factor for BCrypt hash

    /**
     *  Generates a secure hash for a given password (Used ONLY during user registration).
     * @param password The password to be hashed.
     * @return
     */
    public static String hash(String password) {
        if (password == null || password.isBlank()) {
           throw new IllegalArgumentException("Password cannot be empty.");
        }

        // Turn password into a character array
        char[] passwordCharacters = password.toCharArray();

        try {
            return BCrypt.withDefaults().hashToString(COST, passwordCharacters);
        } finally {
            Arrays.fill(passwordCharacters, '\0');
        }
    }

    /**
     * Checks a typed password against a stored BCrypt hash.
     * @param inputPassword the password the user typed
     * @param storedHash the hash saved for that user
     * @return true only if they match; false for empty input or a badly formed hash
     */
    public static boolean checkPassword(String inputPassword, String storedHash) {
        if (inputPassword == null || storedHash == null || inputPassword.isEmpty() || storedHash.isBlank()) {
            return false;
        }

        // Turn inputted password into a character array
        char[] passwordCharacters = inputPassword.toCharArray();

        try {
            // Check if the password matches the stored hash
            BCrypt.Result result = BCrypt.verifyer().verify(passwordCharacters, storedHash);

            // Return boolean of whether the password matches or not
            return result.verified;
        } catch (IllegalArgumentException e) {
            return false;
        } finally {
            Arrays.fill(passwordCharacters, '0');
        }
    }
}

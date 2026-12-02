package com.djrs.io;

import com.djrs.model.User;
import java.sql.*;

public class UserDao {

    static {
        ensureProfilePictureColumn();
    }

    /**
     * Adds the profile_picture column if the table doesn't have it yet (older databases).
     * If it's already there the ALTER fails, which is fine and ignored.
     */
    private static void ensureProfilePictureColumn() {
        try (Connection c = Database.connect();
             Statement st = c.createStatement()) {
            st.executeUpdate("ALTER TABLE users ADD COLUMN profile_picture VARCHAR(100) DEFAULT ''");
            System.out.println("[UserDao] Added users.profile_picture column.");
        } catch (SQLException e) {
            // Normal when the column already exists. Anything else is worth knowing about.
            String msg = String.valueOf(e.getMessage()).toLowerCase();
            if (!msg.contains("duplicate") && !msg.contains("exists")) {
                System.out.println("[UserDao] Could not add profile_picture column: " + e.getMessage());
            }
        }
    }

    /** Builds a User from the current row of a result set (one place, so every lookup stays in sync). */
    private User fromRow(ResultSet rs) throws SQLException {
        User u = new User(
                String.valueOf(rs.getInt("id")),
                rs.getString("first_name"),
                rs.getString("last_name"),
                rs.getString("username"),
                rs.getString("password_hash"));

        // Tolerant read: if the column is somehow missing, the user just has no picture (no crash, login still works)
        try {
            String picture = rs.getString("profile_picture");
            u.setProfilePicturePath(picture == null ? "" : picture);
        } catch (SQLException ignored) {
            u.setProfilePicturePath("");
        }
        return u;
    }

    public User findByUsername(String username) {
        String sql = "SELECT * FROM users WHERE username = ?";
        try (Connection c = Database.connect();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return fromRow(rs);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public User findById(int id) {
        String sql = "SELECT * FROM users WHERE id = ?";
        try (Connection c = Database.connect();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return fromRow(rs);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public boolean addUser(User u) {
        String sql = "INSERT INTO users (first_name, last_name, username, password_hash) VALUES (?, ?, ?, ?)";
        try (Connection c = Database.connect();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, u.getFirstName());
            ps.setString(2, u.getLastName());
            ps.setString(3, u.getUserName());
            ps.setString(4, u.getPasswordHash());
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            return false; // for example, the username already exists
        }
    }

    /** Changes a user's names and username. Returns false if the username is already taken. */
    public boolean updateProfile(int id, String firstName, String lastName, String username) {
        String sql = "UPDATE users SET first_name = ?, last_name = ?, username = ? WHERE id = ?";
        try (Connection c = Database.connect();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, firstName);
            ps.setString(2, lastName);
            ps.setString(3, username);
            ps.setInt(4, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            return false; // for example, the username already exists
        }
    }

    /** Saves which built-in profile picture the user chose. */
    public boolean updateProfilePicture(int id, String fileName) {
        String sql = "UPDATE users SET profile_picture = ? WHERE id = ?";
        try (Connection c = Database.connect();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, fileName);
            ps.setInt(2, id);
            int rows = ps.executeUpdate();
            System.out.println("[UserDao] Saved picture '" + fileName + "' for user id " + id + " (rows changed: " + rows + ")");
            return rows > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean updatePassword(int id, String passwordHash) {
        String sql = "UPDATE users SET password_hash = ? WHERE id = ?";
        try (Connection c = Database.connect();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, passwordHash);
            ps.setInt(2, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    /** Deletes the user. Their rewinds and songs are deleted with them (database cascade). */
    public boolean deleteUser(int id) {
        try (Connection c = Database.connect();
             PreparedStatement ps = c.prepareStatement("DELETE FROM users WHERE id = ?")) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }
}

package com.djrs.io;

import java.sql.*;
import java.util.List;

public class Database {
    private static final String URL = "jdbc:sqlite:data/djrs.db";

    public static Connection connect() throws SQLException {
        Connection c = DriverManager.getConnection(URL);
        // SQLite ignores foreign keys unless this is turned on for every connection.
        try (Statement s = c.createStatement()) {
            s.execute("PRAGMA foreign_keys = ON");
        }
        return c;
    }

    /** Gets the id of a row in albums/artists/genres by name, adding it first if it is missing. */
    static int idByName(Connection c, String table, String name) throws SQLException {
        if (!List.of("albums", "artists", "genres").contains(table)) {
            throw new IllegalArgumentException("Unknown table: " + table);
        }
        try (PreparedStatement ins = c.prepareStatement("INSERT OR IGNORE INTO " + table + " (name) VALUES (?)")) {
            ins.setString(1, name);
            ins.executeUpdate();
        }
        try (PreparedStatement sel = c.prepareStatement("SELECT id FROM " + table + " WHERE name = ?")) {
            sel.setString(1, name);
            try (ResultSet rs = sel.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    // The driver runs one statement at a time, so each table is its own string.
    private static final List<String> TABLES = List.of(
        """
        CREATE TABLE IF NOT EXISTS users (
            id            INTEGER PRIMARY KEY AUTOINCREMENT,
            first_name    TEXT,
            last_name     TEXT,
            username      TEXT NOT NULL UNIQUE,
            password_hash TEXT NOT NULL
        )""",
        """
        CREATE TABLE IF NOT EXISTS albums (
            id     INTEGER PRIMARY KEY AUTOINCREMENT,
            name   TEXT NOT NULL UNIQUE,
            tracks INTEGER NOT NULL DEFAULT 0
        )""",
        """
        CREATE TABLE IF NOT EXISTS artists (
            id   INTEGER PRIMARY KEY AUTOINCREMENT,
            name TEXT NOT NULL UNIQUE
        )""",
        """
        CREATE TABLE IF NOT EXISTS genres (
            id   INTEGER PRIMARY KEY AUTOINCREMENT,
            name TEXT NOT NULL UNIQUE
        )""",
        """
        CREATE TABLE IF NOT EXISTS songs (
            id            INTEGER PRIMARY KEY AUTOINCREMENT,
            user_id       INTEGER NOT NULL,
            spotify_uri   TEXT,
            title         TEXT NOT NULL,
            album_id      INTEGER,
            plays         INTEGER NOT NULL DEFAULT 0,
            date_listened TEXT NOT NULL,
            UNIQUE (user_id, spotify_uri, date_listened),
            FOREIGN KEY (user_id)  REFERENCES users(id)  ON DELETE CASCADE,
            FOREIGN KEY (album_id) REFERENCES albums(id) ON DELETE SET NULL
        )""",
        """
        CREATE INDEX IF NOT EXISTS idx_songs_user_date ON songs (user_id, date_listened)""",
        """
        CREATE TABLE IF NOT EXISTS song_artists (
            song_id   INTEGER NOT NULL,
            artist_id INTEGER NOT NULL,
            PRIMARY KEY (song_id, artist_id),
            FOREIGN KEY (song_id)   REFERENCES songs(id)   ON DELETE CASCADE,
            FOREIGN KEY (artist_id) REFERENCES artists(id) ON DELETE CASCADE
        )""",
        """
        CREATE TABLE IF NOT EXISTS song_genres (
            song_id  INTEGER NOT NULL,
            genre_id INTEGER NOT NULL,
            PRIMARY KEY (song_id, genre_id),
            FOREIGN KEY (song_id)  REFERENCES songs(id)  ON DELETE CASCADE,
            FOREIGN KEY (genre_id) REFERENCES genres(id) ON DELETE CASCADE
        )""",
        """
        CREATE TABLE IF NOT EXISTS rewinds (
            id         INTEGER PRIMARY KEY AUTOINCREMENT,
            user_id    INTEGER NOT NULL,
            title      TEXT NOT NULL,
            start_date TEXT NOT NULL,
            end_date   TEXT NOT NULL,
            FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
        )""",
        """
        CREATE TABLE IF NOT EXISTS rewind_songs (
            rewind_id INTEGER NOT NULL,
            song_id   INTEGER NOT NULL,
            PRIMARY KEY (rewind_id, song_id),
            FOREIGN KEY (rewind_id) REFERENCES rewinds(id) ON DELETE CASCADE,
            FOREIGN KEY (song_id)   REFERENCES songs(id)   ON DELETE CASCADE
        )"""
    );

    /** Older databases don't have songs.image_url yet. If it already exists the ALTER fails, which is fine. */
    private static void addImageUrlColumn(Statement s) {
        try {
            s.executeUpdate("ALTER TABLE songs ADD COLUMN image_url TEXT");
        } catch (SQLException e) {
            // duplicate column name = already migrated
        }
    }

    /** Creates every table that is missing and adds newer columns to older databases. Run once at startup. */
    public static void init() {
        try (Connection c = connect(); Statement s = c.createStatement()) {
            for (String sql : TABLES) {
                s.execute(sql);
            }
            addImageUrlColumn(s);
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}

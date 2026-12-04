package com.djrs.io;

import com.google.gson.Gson;
import com.google.gson.stream.JsonReader;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Imports Spotify "Extended Streaming History" exports into the database.
 *
 * Plays are added up per song per day, matching the Song model (plays + dateListened).
 * Safe to run many times, even on overlapping exports: a song/day that already exists keeps
 * the larger of the old and new play counts, so nothing is counted twice.
 */
public class SpotifyImporter {
    // Spotify only counts a stream after 30 seconds, so shorter plays are skipped.
    private static final int MIN_MS_PLAYED = 30_000;
    private static final Gson GSON = new Gson();

    /** A summary of an import, so the UI can show it. */
    public record ImportResult(int rowsRead, int playsCounted, int skippedNotATrack,
                               int skippedTooShort, int duplicateRows, int songDaysSaved) {
    }

    // One entry of the Spotify JSON. Fields not listed here are ignored (ip_addr is never read).
    private static class Row {
        String ts;
        long ms_played;
        String master_metadata_track_name;
        String master_metadata_album_artist_name;
        String master_metadata_album_album_name;
        String spotify_track_uri;
    }

    private record Key(String uri, LocalDate date) {
    }

    private static class SongDay {
        String title;
        String artist;
        String album;
        int plays;
    }

    /** Imports every Streaming_History_Audio_*.json in a folder (the video files are ignored). */
    public ImportResult importFolder(Path folder, int userId) throws IOException, SQLException {
        return importFolder(folder, userId, ZoneId.systemDefault());
    }

    public ImportResult importFolder(Path folder, int userId, ZoneId zone) throws IOException, SQLException {
        List<Path> files = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(folder, "Streaming_History_Audio_*.json")) {
            stream.forEach(files::add);
        }
        files.sort(null);
        return importFiles(files, userId, zone);
    }

    public ImportResult importFile(Path file, int userId) throws IOException, SQLException {
        return importFiles(List.of(file), userId, ZoneId.systemDefault());
    }

    /**
     * Imports the given files together. All-or-nothing: if anything fails, nothing is saved.
     * "zone" decides which calendar day a play belongs to (Spotify timestamps are in UTC).
     */
    public ImportResult importFiles(List<Path> files, int userId, ZoneId zone) throws IOException, SQLException {
        Map<Key, SongDay> days = new LinkedHashMap<>();
        Set<String> seen = new HashSet<>();
        int read = 0, counted = 0, notTrack = 0, tooShort = 0, dupes = 0;

        // 1. Read the files and add up plays per song per day, in memory.
        for (Path file : files) {
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8);
                 JsonReader json = new JsonReader(reader)) {
                json.beginArray();
                while (json.hasNext()) {
                    Row r = GSON.fromJson(json, Row.class);
                    read++;

                    if (r.spotify_track_uri == null || r.master_metadata_track_name == null) {
                        notTrack++; // podcast episode or audiobook
                        continue;
                    }
                    if (r.ms_played < MIN_MS_PLAYED) {
                        tooShort++;
                        continue;
                    }
                    if (!seen.add(r.ts + "|" + r.spotify_track_uri)) {
                        dupes++; // the exact same play appears twice (e.g. overlapping files)
                        continue;
                    }

                    LocalDate day = Instant.parse(r.ts).atZone(zone).toLocalDate();
                    SongDay sd = days.computeIfAbsent(new Key(r.spotify_track_uri, day), k -> new SongDay());
                    sd.title = r.master_metadata_track_name;
                    sd.artist = r.master_metadata_album_artist_name;
                    sd.album = r.master_metadata_album_album_name;
                    sd.plays++;
                    counted++;
                }
                json.endArray();
            }
        }

        // 2. Save everything in one transaction.
        try (Connection c = Database.connect()) {
            c.setAutoCommit(false);
            try {
                save(c, userId, days);
                c.commit();
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        }
        return new ImportResult(read, counted, notTrack, tooShort, dupes, days.size());
    }

    /** Writes the grouped plays to the database. A play count already saved for a song+day is never added to. */
    private void save(Connection c, int userId, Map<Key, SongDay> days) throws SQLException {
        Map<String, Integer> artistIds = new HashMap<>();
        Map<String, Integer> albumIds = new HashMap<>();

        // If this song+day already exists, keep the larger play count (never add to it).
        String upsert = "INSERT INTO songs (user_id, spotify_uri, title, album_id, plays, date_listened) "
                + "VALUES (?, ?, ?, ?, ?, ?) "
                + "ON CONFLICT (user_id, spotify_uri, date_listened) DO UPDATE SET "
                + "plays = MAX(plays, excluded.plays), title = excluded.title, album_id = excluded.album_id";

        try (PreparedStatement up = c.prepareStatement(upsert);
             PreparedStatement find = c.prepareStatement(
                     "SELECT id FROM songs WHERE user_id = ? AND spotify_uri = ? AND date_listened = ?");
             PreparedStatement link = c.prepareStatement(
                     "INSERT OR IGNORE INTO song_artists (song_id, artist_id) VALUES (?, ?)")) {

            for (Map.Entry<Key, SongDay> e : days.entrySet()) {
                Key key = e.getKey();
                SongDay sd = e.getValue();

                up.setInt(1, userId);
                up.setString(2, key.uri());
                up.setString(3, sd.title);
                if (sd.album == null) {
                    up.setNull(4, Types.INTEGER);
                } else {
                    up.setInt(4, cachedId(c, "albums", sd.album, albumIds));
                }
                up.setInt(5, sd.plays);
                up.setString(6, key.date().toString());
                up.executeUpdate();

                if (sd.artist != null) {
                    find.setInt(1, userId);
                    find.setString(2, key.uri());
                    find.setString(3, key.date().toString());
                    try (ResultSet rs = find.executeQuery()) {
                        rs.next();
                        link.setInt(1, rs.getInt(1));
                    }
                    link.setInt(2, cachedId(c, "artists", sd.artist, artistIds));
                    link.executeUpdate();
                }
            }
        }
    }

    /** Gets an album/artist id, asking the database only the first time a name is seen. */
    private int cachedId(Connection c, String table, String name, Map<String, Integer> cache) throws SQLException {
        Integer id = cache.get(name);
        if (id == null) {
            id = Database.idByName(c, table, name);
            cache.put(name, id);
        }
        return id;
    }
}

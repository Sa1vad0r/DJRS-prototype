package com.djrs.io;

import com.djrs.model.Album;
import com.djrs.model.DateRange;
import com.djrs.model.Song;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Everything the app needs to read or write songs.
 *
 * One row in "songs" = one song on one day for one user (plays = how many times that day),
 * which is exactly what the Song model holds (plays + dateListened).
 * Methods that take a Connection are used by other DAOs so several saves share one transaction.
 */
public class SongDao {
    // Separates names inside GROUP_CONCAT, since artist names can contain commas.
    private static final String SEP = String.valueOf((char) 31);

    private static final String SELECT_SONG = """
            SELECT s.id, s.title, s.plays, s.date_listened, s.spotify_uri, s.image_url,
                   al.name AS album_name, al.tracks AS album_tracks,
                   (SELECT GROUP_CONCAT(a.name, char(31)) FROM song_artists sa
                      JOIN artists a ON a.id = sa.artist_id WHERE sa.song_id = s.id) AS artists,
                   (SELECT GROUP_CONCAT(g.name, char(31)) FROM song_genres sg
                      JOIN genres g ON g.id = sg.genre_id WHERE sg.song_id = s.id) AS genres
            FROM songs s
            LEFT JOIN albums al ON al.id = s.album_id
            """;

    public Song findById(int userId, int songId) {
        try (Connection c = Database.connect()) {
            ArrayList<Song> found = query(c, "WHERE s.id = ? AND s.user_id = ?", songId, userId);
            return found.isEmpty() ? null : found.get(0);
        } catch (SQLException e) {
            e.printStackTrace();
            return null;
        }
    }

    /** Every song row a user has (imported and manual), newest first. */
    public ArrayList<Song> findByUser(int userId) {
        try (Connection c = Database.connect()) {
            return query(c, "WHERE s.user_id = ? ORDER BY s.date_listened DESC, s.title", userId);
        } catch (SQLException e) {
            e.printStackTrace();
            return new ArrayList<>();
        }
    }

    /** All of a user's songs listened to inside the date range (both days included). */
    public ArrayList<Song> findByUserAndRange(int userId, DateRange range) {
        try (Connection c = Database.connect()) {
            return query(c, "WHERE s.user_id = ? AND s.date_listened BETWEEN ? AND ? "
                    + "ORDER BY s.date_listened, s.title", userId, from(range), to(range));
        } catch (SQLException e) {
            e.printStackTrace();
            return new ArrayList<>();
        }
    }

    /** The songs saved inside one rewind. */
    public ArrayList<Song> findByRewind(int rewindId) {
        try (Connection c = Database.connect()) {
            return findByRewind(c, rewindId);
        } catch (SQLException e) {
            e.printStackTrace();
            return new ArrayList<>();
        }
    }

    ArrayList<Song> findByRewind(Connection c, int rewindId) throws SQLException {
        return query(c, "JOIN rewind_songs rs ON rs.song_id = s.id WHERE rs.rewind_id = ? "
                + "ORDER BY s.date_listened, s.title", rewindId);
    }

    //  Reports (for AnalysisReport)

    public int totalPlays(int userId, DateRange range) {
        String sql = "SELECT COALESCE(SUM(plays), 0) FROM songs "
                + "WHERE user_id = ? AND date_listened BETWEEN ? AND ?";
        try (Connection c = Database.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setString(2, from(range));
            ps.setString(3, to(range));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return 0;
        }
    }

    /** Most played songs in the range. The same song on different days is added together. */
    public ArrayList<Song> topSongs(int userId, DateRange range, int limit) {
        String sql = "SELECT MIN(id) AS first_id, SUM(plays) AS total FROM songs "
                + "WHERE user_id = ? AND date_listened BETWEEN ? AND ? "
                + "GROUP BY COALESCE(spotify_uri, 'id:' || id) ORDER BY total DESC, first_id LIMIT ?";
        ArrayList<Song> result = new ArrayList<>();
        try (Connection c = Database.connect()) {
            List<int[]> top = new ArrayList<>(); // {songId, totalPlays}
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setInt(1, userId);
                ps.setString(2, from(range));
                ps.setString(3, to(range));
                ps.setInt(4, limit);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        top.add(new int[] { rs.getInt("first_id"), rs.getInt("total") });
                    }
                }
            }
            for (int[] row : top) {
                ArrayList<Song> found = query(c, "WHERE s.id = ?", row[0]);
                if (!found.isEmpty()) {
                    found.get(0).setPlays(row[1]);
                    result.add(found.get(0));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return result;
    }
    public ArrayList<Song> songsInRange(int userId, DateRange range) {
        String sql = "SELECT MIN(id) AS first_id, SUM(plays) AS total FROM songs "
                + "WHERE user_id = ? AND date_listened BETWEEN ? AND ? "
                + "GROUP BY COALESCE(spotify_uri, 'id:' || id) ORDER BY total DESC";
        ArrayList<Song> result = new ArrayList<>();
        try (Connection c = Database.connect()) {
            List<int[]> top = new ArrayList<>(); // {songId, totalPlays}
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setInt(1, userId);
                ps.setString(2, from(range));
                ps.setString(3, to(range));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        top.add(new int[] { rs.getInt("first_id"), rs.getInt("total") });
                    }
                }
            }
            for (int[] row : top) {
                ArrayList<Song> found = query(c, "WHERE s.id = ?", row[0]);
                if (!found.isEmpty()) {
                    found.get(0).setPlays(row[1]);
                    result.add(found.get(0));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return result;
    }

    /** Artist names ranked by total plays in the range, most played first. */
    public ArrayList<String> topArtists(int userId, DateRange range, int limit) {
        return topNames("artists", "song_artists", "artist_id", userId, range, limit);
    }

    /** Genre names ranked by total plays in the range, most played first. */
    public ArrayList<String> topGenres(int userId, DateRange range, int limit) {
        return topNames("genres", "song_genres", "genre_id", userId, range, limit);
    }

    /** Shared ranking query for artists and genres: adds up plays per name, highest first. */
    private ArrayList<String> topNames(String table, String linkTable, String linkColumn,
                                       int userId, DateRange range, int limit) {
        // table/linkTable/linkColumn are fixed words from this class, never user input.
        String sql = "SELECT n.name, SUM(s.plays) AS total FROM songs s "
                + "JOIN " + linkTable + " l ON l.song_id = s.id "
                + "JOIN " + table + " n ON n.id = l." + linkColumn + " "
                + "WHERE s.user_id = ? AND s.date_listened BETWEEN ? AND ? "
                + "GROUP BY n.id ORDER BY total DESC, n.name LIMIT ?";
        ArrayList<String> names = new ArrayList<>();
        try (Connection c = Database.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setString(2, from(range));
            ps.setString(3, to(range));
            ps.setInt(4, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    names.add(rs.getString("name"));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return names;
    }

    // ================= Writing =================

    /** Saves a new (manually added) song. Sets the real database id on the song and returns it. */
    public Song insert(int userId, Song song) {
        try (Connection c = Database.connect()) {
            insert(c, userId, song);
            return song;
        } catch (SQLException e) {
            e.printStackTrace();
            return null;
        }
    }

    public boolean update(int userId, Song song) {
        try (Connection c = Database.connect()) {
            return update(c, userId, song);
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean delete(int userId, int songId) {
        try (Connection c = Database.connect();
             PreparedStatement ps = c.prepareStatement("DELETE FROM songs WHERE id = ? AND user_id = ?")) {
            ps.setInt(1, songId);
            ps.setInt(2, userId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    /** Update the song if it already has a database id, otherwise insert it. Returns the real id. */
    int save(Connection c, int userId, Song song) throws SQLException {
        if (idOf(song) > 0 && update(c, userId, song)) {
            return idOf(song);
        }
        return insert(c, userId, song);
    }

    int insert(Connection c, int userId, Song song) throws SQLException {
        String sql = "INSERT INTO songs (user_id, spotify_uri, title, album_id, plays, date_listened) "
                + "VALUES (?, NULL, ?, ?, ?, ?)";
        int id;
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, userId);
            ps.setString(2, song.getTitle());
            setAlbum(c, ps, 3, song.getAlbum());
            ps.setInt(4, song.getPlays());
            ps.setString(5, dateOf(song).toString());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                id = keys.getInt(1);
            }
        }
        replaceLinks(c, id, "artists", "song_artists", "artist_id", song.getArtists());
        replaceLinks(c, id, "genres", "song_genres", "genre_id", song.getGenres());
        song.setSongID(String.valueOf(id));
        return id;
    }

    boolean update(Connection c, int userId, Song song) throws SQLException {
        int id = idOf(song);
        if (id <= 0) {
            return false;
        }
        String sql = "UPDATE songs SET title = ?, album_id = ?, plays = ?, date_listened = ? "
                + "WHERE id = ? AND user_id = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, song.getTitle());
            setAlbum(c, ps, 2, song.getAlbum());
            ps.setInt(3, song.getPlays());
            ps.setString(4, dateOf(song).toString());
            ps.setInt(5, id);
            ps.setInt(6, userId);
            if (ps.executeUpdate() == 0) {
                return false;
            }
        }
        replaceLinks(c, id, "artists", "song_artists", "artist_id", song.getArtists());
        replaceLinks(c, id, "genres", "song_genres", "genre_id", song.getGenres());
        return true;
    }

    /** Manually added songs that are in no rewind anymore are removed. Imported songs are never touched. */
    void deleteOrphanManualSongs(Connection c, int userId) throws SQLException {
        String sql = "DELETE FROM songs WHERE user_id = ? AND spotify_uri IS NULL "
                + "AND id NOT IN (SELECT song_id FROM rewind_songs)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.executeUpdate();
        }
    }

    /** Remembers a cover-art URL for every row of this Spotify track, so we only ask Spotify once. */
    public void saveImageUrl(String spotifyUri, String imageUrl) {
        try (Connection c = Database.connect();
             PreparedStatement ps = c.prepareStatement("UPDATE songs SET image_url = ? WHERE spotify_uri = ?")) {
            ps.setString(1, imageUrl);
            ps.setString(2, spotifyUri);
            ps.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // ================= Helpers =================

    /** Runs the base song SELECT plus the given WHERE/ORDER tail, filling in the ? parameters in order. */
    private ArrayList<Song> query(Connection c, String tail, Object... params) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(SELECT_SONG + tail)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                ArrayList<Song> songs = new ArrayList<>();
                while (rs.next()) {
                    songs.add(map(rs));
                }
                return songs;
            }
        }
    }

    /** Turns one database row into a Song (splitting the joined artist and genre text into lists). */
    private Song map(ResultSet rs) throws SQLException {
        String albumName = rs.getString("album_name");
        Album album = albumName == null ? new Album() : new Album(albumName, rs.getInt("album_tracks"));
        Song song = new Song(String.valueOf(rs.getInt("id")), rs.getString("title"),
                split(rs.getString("artists")), album, split(rs.getString("genres")),
                rs.getInt("plays"), LocalDate.parse(rs.getString("date_listened")));
        song.setSpotifyUri(rs.getString("spotify_uri"));
        song.setImageUrl(rs.getString("image_url"));
        return song;
    }

    private static ArrayList<String> split(String joined) {
        if (joined == null || joined.isEmpty()) {
            return new ArrayList<>();
        }
        return new ArrayList<>(Arrays.asList(joined.split(SEP)));
    }

    private void setAlbum(Connection c, PreparedStatement ps, int index, Album album) throws SQLException {
        if (album == null || album.getName() == null || album.getName().isBlank()) {
            ps.setNull(index, Types.INTEGER);
        } else {
            ps.setInt(index, Database.idByName(c, "albums", album.getName().trim()));
        }
    }

    /** Replaces a song's artist (or genre) links with the given names. Fixed table words only. */
    private void replaceLinks(Connection c, int songId, String table, String linkTable,
                              String linkColumn, List<String> names) throws SQLException {
        try (PreparedStatement del = c.prepareStatement("DELETE FROM " + linkTable + " WHERE song_id = ?")) {
            del.setInt(1, songId);
            del.executeUpdate();
        }
        if (names == null) {
            return;
        }
        try (PreparedStatement ins = c.prepareStatement(
                "INSERT OR IGNORE INTO " + linkTable + " (song_id, " + linkColumn + ") VALUES (?, ?)")) {
            for (String name : names) {
                if (name == null || name.isBlank()) {
                    continue;
                }
                ins.setInt(1, songId);
                ins.setInt(2, Database.idByName(c, table, name.trim()));
                ins.executeUpdate();
            }
        }
    }

    private static int idOf(Song song) {
        try {
            return Integer.parseInt(song.getSongID());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static LocalDate dateOf(Song song) {
        return song.getDateListened() != null ? song.getDateListened() : LocalDate.now();
    }

    private static String from(DateRange range) {
        return range.getStart().toLocalDate().toString();
    }

    private static String to(DateRange range) {
        return range.getEnd().toLocalDate().toString();
    }
}

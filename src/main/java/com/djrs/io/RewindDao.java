package com.djrs.io;

import com.djrs.model.DateRange;
import com.djrs.model.Rewind;
import com.djrs.model.Song;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Create, read, update and delete rewinds (with their songs).
 * Every method takes the user's id so one user can never touch another user's rewinds.
 */
public class RewindDao {
    private final SongDao songDao = new SongDao();

    /** Saves a new rewind and its songs. Sets the real database id on the rewind and returns it. */
    public Rewind create(int userId, Rewind rewind) {
        try (Connection c = Database.connect()) {
            c.setAutoCommit(false);
            try {
                String sql = "INSERT INTO rewinds (user_id, title, start_date, end_date) VALUES (?, ?, ?, ?)";
                int id;
                try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, userId);
                    ps.setString(2, rewind.getTitle());
                    ps.setString(3, rewind.getDateRange().getStart().toString());
                    ps.setString(4, rewind.getDateRange().getEnd().toString());
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        keys.next();
                        id = keys.getInt(1);
                    }
                }
                saveSongs(c, userId, id, rewind);
                c.commit();
                rewind.setRewindId(String.valueOf(id));
                return rewind;
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return null;
        }
    }

    /** All of a user's rewinds, newest first, each with its songs loaded. */
    public ArrayList<Rewind> findByUser(int userId) {
        ArrayList<Rewind> rewinds = new ArrayList<>();
        String sql = "SELECT id, title, start_date, end_date FROM rewinds WHERE user_id = ? "
                + "ORDER BY start_date DESC, id DESC";
        try (Connection c = Database.connect()) {
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setInt(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        rewinds.add(map(rs));
                    }
                }
            }
            for (Rewind rewind : rewinds) {
                rewind.setSongsMap(toMap(songDao.findByRewind(c, Integer.parseInt(rewind.getRewindId()))));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return rewinds;
    }

    public Rewind findById(int userId, int rewindId) {
        String sql = "SELECT id, title, start_date, end_date FROM rewinds WHERE id = ? AND user_id = ?";
        try (Connection c = Database.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, rewindId);
            ps.setInt(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                Rewind rewind = map(rs);
                rewind.setSongsMap(toMap(songDao.findByRewind(c, rewindId)));
                return rewind;
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return null;
        }
    }

    /** Saves the rewind's title, dates and songs. Returns false if the rewind isn't this user's. */
    public boolean update(int userId, Rewind rewind) {
        int id = Integer.parseInt(rewind.getRewindId());
        try (Connection c = Database.connect()) {
            c.setAutoCommit(false);
            try {
                String sql = "UPDATE rewinds SET title = ?, start_date = ?, end_date = ? WHERE id = ? AND user_id = ?";
                try (PreparedStatement ps = c.prepareStatement(sql)) {
                    ps.setString(1, rewind.getTitle());
                    ps.setString(2, rewind.getDateRange().getStart().toString());
                    ps.setString(3, rewind.getDateRange().getEnd().toString());
                    ps.setInt(4, id);
                    ps.setInt(5, userId);
                    if (ps.executeUpdate() == 0) {
                        c.rollback();
                        return false;
                    }
                }
                saveSongs(c, userId, id, rewind);
                c.commit();
                return true;
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean delete(int userId, int rewindId) {
        try (Connection c = Database.connect()) {
            c.setAutoCommit(false);
            try {
                int rows;
                try (PreparedStatement ps = c.prepareStatement("DELETE FROM rewinds WHERE id = ? AND user_id = ?")) {
                    ps.setInt(1, rewindId);
                    ps.setInt(2, userId);
                    rows = ps.executeUpdate();
                }
                songDao.deleteOrphanManualSongs(c, userId);
                c.commit();
                return rows > 0;
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    /** Deletes every rewind a user has. Their imported songs stay. */
    public boolean deleteAllForUser(int userId) {
        try (Connection c = Database.connect()) {
            c.setAutoCommit(false);
            try {
                try (PreparedStatement ps = c.prepareStatement("DELETE FROM rewinds WHERE user_id = ?")) {
                    ps.setInt(1, userId);
                    ps.executeUpdate();
                }
                songDao.deleteOrphanManualSongs(c, userId);
                c.commit();
                return true;
            } catch (SQLException ex) {
                c.rollback();
                throw ex;
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
            return false;
        }
    }

    /** Saves each song (new ones get a real id), then rewrites the rewind's song links from scratch. */
    private void saveSongs(Connection c, int userId, int rewindId, Rewind rewind) throws SQLException {
        try (PreparedStatement del = c.prepareStatement("DELETE FROM rewind_songs WHERE rewind_id = ?")) {
            del.setInt(1, rewindId);
            del.executeUpdate();
        }
        try (PreparedStatement link = c.prepareStatement(
                "INSERT OR IGNORE INTO rewind_songs (rewind_id, song_id) VALUES (?, ?)")) {
            ArrayList<Song> saved = new ArrayList<>(rewind.getSongsMap().values());
            for (Song song : saved) {
                int songId = songDao.save(c, userId, song); // new songs get their real id here
                link.setInt(1, rewindId);
                link.setInt(2, songId);
                link.executeUpdate();
            }
            rewind.setSongsMap(toMap(saved)); // re-key the map by the songs' real ids
        }
        songDao.deleteOrphanManualSongs(c, userId);
    }

    private static Map<String, Song> toMap(List<Song> songs) {
        Map<String, Song> map = new LinkedHashMap<>();
        for (Song song : songs) {
            map.put(song.getSongID(), song);
        }
        return map;
    }

    private Rewind map(ResultSet rs) throws SQLException {
        DateRange range = new DateRange(LocalDateTime.parse(rs.getString("start_date")),
                LocalDateTime.parse(rs.getString("end_date")));
        return new Rewind(String.valueOf(rs.getInt("id")), rs.getString("title"), range);
    }
}

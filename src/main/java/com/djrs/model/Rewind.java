package com.djrs.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

public class Rewind {
    // Holds the rewind data, including the list of songs and metadata.
    private String rewindId;
    private String title; // Title for the rewind
    private String imagePath; // Path for the
    private DateRange dateRange;
    private Map<String, Song> songsMap; // List of songs included in the rewind

    public Rewind() {
        rewindId = "";
        title = "";
        imagePath = "";
        dateRange = new DateRange(LocalDateTime.now(), LocalDateTime.now());
        songsMap = new LinkedHashMap<>();
    }

    public Rewind(String rewindId, String title, DateRange dateRange) {
        this.rewindId = rewindId;
        this.title = title;
        imagePath = "";
        this.dateRange = dateRange;
        songsMap = new LinkedHashMap<>();
    }

    public Rewind(String rewindId, String title, String imagePath, DateRange dateRange) {
        this.rewindId = rewindId;
        this.title = title;
        this.imagePath = imagePath;
        this.dateRange = dateRange;
        songsMap = new LinkedHashMap<>();
    }

    public Rewind(String rewindId, String title, LocalDateTime startDate, LocalDateTime endDate) {
        this.rewindId = rewindId;
        this.title = title;
        dateRange = new DateRange(startDate, endDate);
        songsMap = new LinkedHashMap<>();
    }

    public Rewind(String rewindId, String title, String imagePath, LocalDateTime startDate, LocalDateTime endDate) {
        this.rewindId = rewindId;
        this.title = title;
        this.imagePath = imagePath;
        dateRange = new DateRange(startDate, endDate);
        songsMap = new LinkedHashMap<>();
    }

    public String getTitle() {
        return this.title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getRewindId() {
        return rewindId;
    }

    public String getImagePath() {
        return imagePath;
    }

    public void setImagePath(String imagePath) {
        this.imagePath = imagePath;
    }

    public DateRange getDateRange() {
        return dateRange;
    }

    public void setRewindId(String rewindId) {
        this.rewindId = rewindId;
    }

    public Map<String, Song> getSongsMap() {
        return songsMap;
    }

    public void setSongsMap(Map<String, Song> songsMap) {
        this.songsMap = songsMap;
    }

    public boolean addSong(Song song) {
        String newSongID = song.getSongID();

        if (song == null || newSongID == null) {
            return false;
        }

        if (songsMap.containsKey(newSongID)) {
            Song existingSong = songsMap.get(song.getSongID());
            LocalDate newSongDateListened = song.getDateListened();

            existingSong.addPlay();

            if (existingSong.getDateListened().isBefore(newSongDateListened)) {
                existingSong.setDateListened(newSongDateListened);
            }
        } else {
            if (song.getPlays() <= 0) {
                song.setPlays(1);
            }
            songsMap.put(newSongID, song);
        }
        return true;
    }

    public boolean addManualSong(Song song) {
        if (song == null || (song.getSongID() != null && !song.getSongID().isBlank())) {
            return false;
        }

        String newId = UUID.randomUUID().toString();
        song.setSongID(newId);
        songsMap.put(song.getSongID(), song);

        return true;
    }

    private boolean hasDatabaseId(Song song) {
        try {
            return Integer.parseInt(song.getSongID()) > 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public void setDateRange(DateRange dateRange) {
        this.dateRange = dateRange;
    }

    public ArrayList<Song> searchSong(String query) {
        // Find song through title first, then through artist
        ArrayList<Song> initialQuery = new ArrayList<>();

        initialQuery = searchSongByTitle(query);
        Set<Song> songsSet = new LinkedHashSet<>(initialQuery);

        songsSet.addAll(searchSongByArtist(query));
        ArrayList<Song> finalQuery = new ArrayList<>(songsSet);
        return finalQuery;
    }

    public Song findSong(Song song) {
        return songsMap.get(song.getSongID());
    }

    public ArrayList<Song> searchSongByTitle(String title) {
        ArrayList<Song> foundSongs = new ArrayList<>();
        for (Song song : songsMap.values()) {
            if (song.getTitle().equals(title)) {
                foundSongs.add(song);
            }
        }
        return foundSongs;
    }

    public ArrayList<Song> searchSongByArtist(String artist) {
        ArrayList<Song> foundSongs = new ArrayList<>();
        for (Song song : songsMap.values()) {
            if (song.findArtist(artist) != null) {
                foundSongs.add(song);
            }
        }
        return foundSongs;
    }

    public boolean updateSong(Song song) {
        Song foundSong = findSong(song);

        if (foundSong == null)
            return false;

        // Update song info
        foundSong.setTitle(song.getTitle());
        foundSong.setArtists(song.getArtists());
        foundSong.setAlbum(song.getAlbum());
        foundSong.setGenres(song.getGenres());
        foundSong.setDateListened(song.getDateListened());

        return true;
    }
}

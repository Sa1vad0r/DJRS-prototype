package com.djrs.model;

import java.util.*;

/** The numbers shown in a rewind presentation: total plays plus ranked songs, artists and genres. */
public class AnalysisReport {
    // Insights for the actual rewind presentation
    private int totalPlays;
    private ArrayList<Song> topSongs;
    private ArrayList<Map.Entry<String, Integer>> topArtists;
    private ArrayList<Map.Entry<String, Integer>> topGenres;

    public AnalysisReport() {
        totalPlays = 0;
        topSongs = new ArrayList<>();
        topArtists = new ArrayList<>();
        topGenres = new ArrayList<>();
    }

    /**
     * Totals the plays and ranks songs, artists and genres by play count (highest first).
     * Only each song's first artist and first genre are counted.
     * @return false if the rewind is null or has no songs
     */
    public boolean generateReport(Rewind rewind) {
        if (rewind == null || rewind.getSongsMap().isEmpty()) {
            totalPlays = 0;
            return false;
        }
        Map<String, Song> songsMap = rewind.getSongsMap();

        // ----- Count the total plays of the rewind -----
        Map<String, Integer> playCounts = new LinkedHashMap<>();
        for (Song song : songsMap.values()) {
            int count = song.getPlays();

            if (count == 0) continue;

            totalPlays += count;
            playCounts.merge(song.getSongID(), count, Integer::sum);
        }

        // ----- Sort the play counts by descending order -----
        ArrayList<Map.Entry<String, Integer>> playCountEntries = new ArrayList<>(playCounts.entrySet());
        Collections.sort(playCountEntries, (a, b) -> Integer.compare(b.getValue(), a.getValue()));

        // Add to top songs
        int index = 0;
        for (Map.Entry<String, Integer> entry : playCountEntries) {
            if (index >= songsMap.size()) break;
            topSongs.add(songsMap.get(entry.getKey()));
            index++;
        }

        // ----- Get artist count -----
        Map<String, Integer> artistCounts = new LinkedHashMap<>();
        for (Song song : songsMap.values()) {
            int count = song.getPlays();
            if (count == 0 || song.getArtists().isEmpty()) continue;
            artistCounts.merge(song.getArtists().get(0), count, Integer::sum);
        }

        ArrayList<Map.Entry<String, Integer>> artistEntries = new ArrayList<>(artistCounts.entrySet());
        Collections.sort(artistEntries, (a, b) -> Integer.compare(b.getValue(), a.getValue()));

        index = 0;
        for (Map.Entry<String, Integer> entry : artistEntries) {
            if (index >= songsMap.size()) break;
            topArtists.add(entry);
            index++;
        }

        // ----- Get genre count -----
        Map<String, Integer> genreCounts = new LinkedHashMap<>();
        for (Song song : songsMap.values()) {
            int count = song.getPlays();
            if (count == 0 || song.getGenres().isEmpty()) continue;
            genreCounts.merge(song.getGenres().get(0), count, Integer::sum);
        }

        ArrayList<Map.Entry<String, Integer>> genreEntries = new ArrayList<>(genreCounts.entrySet());
        Collections.sort(genreEntries, (a, b) -> Integer.compare(b.getValue(), a.getValue()));

        index = 0;
        for (Map.Entry<String, Integer> entry : genreEntries) {
            if (index >= songsMap.size()) break;
            topGenres.add(entry);
            index++;
        }

        return true;
    }

    public int getTotalPlays() {
        return totalPlays;
    }

    public ArrayList<Song> getTopSongs() {
        return topSongs;
    }

    public ArrayList<Map.Entry<String, Integer>> getTopArtists() {
        return topArtists;
    }

   public ArrayList<Map.Entry<String, Integer>> getTopGenres() {
       return topGenres;
   }
}

package com.djrs.io;

import com.djrs.model.Song;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * Looks up a song's cover art with Spotify's Web API.
 *
 * Steps: (1) trade our Client ID + Secret for a temporary token, (2) ask Spotify for the track,
 * (3) read the biggest image in album.images. The URL is saved in the database, so each song is
 * only looked up once.
 *
 * Keys are read from spotify.properties in the project folder (next to pom.xml), or, if that file
 * is missing, from the environment variables SPOTIFY_CLIENT_ID and SPOTIFY_CLIENT_SECRET.
 * Without keys, songs just show no art.
 */
public final class SpotifyArtService {
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10)).build();
    // One background thread, so we never flood Spotify with requests (and never block the UI).
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "spotify-art");
        t.setDaemon(true);
        return t;
    });
    private static final SongDao SONG_DAO = new SongDao();

    private static String token;
    private static long tokenExpiresAtMs;
    private static long blockedUntilMs; // set when Spotify says "slow down" (HTTP 429)

    private SpotifyArtService() {
    }

    /** True when both environment variables are set. */
    public static boolean isConfigured() {
        return notBlank(clientId()) && notBlank(clientSecret());
    }

    private static final java.util.Properties FILE = loadFile();

    private static java.util.Properties loadFile() {
        java.util.Properties props = new java.util.Properties();
        java.nio.file.Path path = java.nio.file.Path.of("spotify.properties"); // relative to where the app runs
        if (java.nio.file.Files.exists(path)) {
            try (java.io.Reader in = java.nio.file.Files.newBufferedReader(path)) {
                props.load(in);
            } catch (java.io.IOException e) {
                System.out.println("[SpotifyArt] Could not read spotify.properties: " + e.getMessage());
            }
        }
        return props;
    }

    private static String clientId() {
        String v = FILE.getProperty("client_id");
        return notBlank(v) && !v.startsWith("PASTE_") ? v.trim() : System.getenv("SPOTIFY_CLIENT_ID");
    }

    private static String clientSecret() {
        String v = FILE.getProperty("client_secret");
        return notBlank(v) && !v.startsWith("PASTE_") ? v.trim() : System.getenv("SPOTIFY_CLIENT_SECRET");
    }

    /**
     * Gets the cover art URL for a song in the background, then calls onUrl with it
     * (or with null if there is none). onUrl runs on the background thread: use Platform.runLater for UI.
     */
    public static void imageUrlAsync(Song song, Consumer<String> onUrl) {
        if (song.getImageUrl() != null && !song.getImageUrl().isBlank()) {
            onUrl.accept(song.getImageUrl()); // already known
            return;
        }
        String trackId = trackId(song.getSpotifyUri());
        if (trackId == null || !isConfigured()) {
            onUrl.accept(null);
            return;
        }
        WORKER.submit(() -> {
            String url = fetchImageUrl(trackId);
            if (url != null) {
                song.setImageUrl(url);
                SONG_DAO.saveImageUrl(song.getSpotifyUri(), url);
            }
            onUrl.accept(url);
        });
    }

    /** "spotify:track:abc123" -> "abc123". Anything else (podcasts, manual songs) -> null. */
    static String trackId(String uri) {
        if (uri == null || !uri.startsWith("spotify:track:")) {
            return null;
        }
        String id = uri.substring("spotify:track:".length());
        return id.isBlank() ? null : id;
    }

    /**
     * Asks Spotify for a track's cover art URL. Returns null on any problem.
     * On HTTP 429 (too many requests) it pauses all lookups; on 401 it drops the old token.
     */
    private static String fetchImageUrl(String trackId) {
        try {
            String t = accessToken();
            if (t == null) {
                return null;
            }
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.spotify.com/v1/tracks/"
                            + URLEncoder.encode(trackId, StandardCharsets.UTF_8)))
                    .header("Authorization", "Bearer " + t)
                    .timeout(Duration.ofSeconds(10))
                    .build();
            HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() == 429) {
                long wait = res.headers().firstValueAsLong("Retry-After").orElse(30);
                blockedUntilMs = System.currentTimeMillis() + wait * 1000;
                return null;
            }
            if (res.statusCode() == 401) {
                token = null; // expired, get a new one next time
                return null;
            }
            if (res.statusCode() != 200) {
                System.out.println("[SpotifyArt] Track lookup failed: HTTP " + res.statusCode());
                return null;
            }
            JsonArray images = JsonParser.parseString(res.body()).getAsJsonObject()
                    .getAsJsonObject("album").getAsJsonArray("images");
            return images.isEmpty() ? null : images.get(0).getAsJsonObject().get("url").getAsString();
        } catch (Exception e) {
            System.out.println("[SpotifyArt] Lookup error: " + e.getMessage());
            return null;
        }
    }

    /** Gets (and reuses) the temporary token. Only ever called from the single worker thread. */
    private static String accessToken() throws Exception {
        long now = System.currentTimeMillis();
        if (now < blockedUntilMs) {
            return null;
        }
        if (token != null && now < tokenExpiresAtMs) {
            return token;
        }
        String login = clientId() + ":" + clientSecret();
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("https://accounts.spotify.com/api/token"))
                .header("Authorization", "Basic "
                        + Base64.getEncoder().encodeToString(login.getBytes(StandardCharsets.UTF_8)))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("grant_type=client_credentials"))
                .timeout(Duration.ofSeconds(10))
                .build();
        HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() != 200) {
            System.out.println("[SpotifyArt] Could not get token: HTTP " + res.statusCode()
                    + " (check your Client ID / Secret)");
            blockedUntilMs = now + 60_000; // don't hammer the login endpoint
            return null;
        }
        JsonObject json = JsonParser.parseString(res.body()).getAsJsonObject();
        token = json.get("access_token").getAsString();
        tokenExpiresAtMs = now + (json.get("expires_in").getAsLong() - 60) * 1000; // refresh a minute early
        return token;
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}

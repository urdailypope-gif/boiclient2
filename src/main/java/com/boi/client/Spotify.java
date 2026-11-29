package com.boi.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Shows what is playing on your Spotify account.
 * Needs a free Spotify developer app (client ID) with redirect URI http://127.0.0.1:8888/callback
 */
public class Spotify {
    static final String REDIRECT = "http://127.0.0.1:8888/callback";
    static final String SCOPE = "user-read-currently-playing user-read-playback-state";
    static final HttpClient HTTP = HttpClient.newHttpClient();

    public static volatile String title = "", artist = "";
    public static volatile long progress = 0, duration = 0;
    public static volatile boolean playing = false, connected = false;
    public static volatile String status = "Not connected";

    static String access = ""; static long accessUntil = 0;
    static String verifier = "";
    static ScheduledExecutorService pool;

    public static void start(State s) {
        if (pool != null) return;
        pool = Executors.newSingleThreadScheduledExecutor(r -> { Thread t = new Thread(r, "boi-spotify"); t.setDaemon(true); return t; });
        pool.scheduleWithFixedDelay(() -> { try { poll(s); } catch (Exception e) { status = "Error: " + e.getMessage(); } }, 2, 4, TimeUnit.SECONDS);
    }

    /** Opens the Spotify login page and waits for the redirect. Returns the URL (also tries to open it). */
    public static String login(State s) throws Exception {
        if (s.spotifyClientId.isBlank()) throw new IllegalStateException("Set your client ID first: /boi spotify id <clientId>");
        byte[] rnd = new byte[48]; new SecureRandom().nextBytes(rnd);
        verifier = Base64.getUrlEncoder().withoutPadding().encodeToString(rnd);
        String challenge = Base64.getUrlEncoder().withoutPadding().encodeToString(
            MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
        String url = "https://accounts.spotify.com/authorize?response_type=code"
            + "&client_id=" + enc(s.spotifyClientId) + "&scope=" + enc(SCOPE)
            + "&redirect_uri=" + enc(REDIRECT) + "&code_challenge_method=S256&code_challenge=" + challenge;

        HttpServer srv = HttpServer.create(new InetSocketAddress("127.0.0.1", 8888), 0);
        srv.createContext("/callback", ex -> {
            String q = ex.getRequestURI().getRawQuery();
            String code = null;
            if (q != null) for (String kv : q.split("&")) if (kv.startsWith("code=")) code = URLDecoder.decode(kv.substring(5), StandardCharsets.UTF_8);
            String body = code != null ? "Boi Client is connected to Spotify. You can close this tab." : "Spotify login failed. Close this tab and try again.";
            byte[] b = body.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "text/plain; charset=utf-8");
            ex.sendResponseHeaders(200, b.length); ex.getResponseBody().write(b); ex.close();
            final String c = code;
            new Thread(() -> {
                try { if (c != null) exchange(s, c); } catch (Exception e) { status = "Login error: " + e.getMessage(); }
                srv.stop(0);
            }, "boi-spotify-login").start();
        });
        srv.start();
        // auto-stop the listener after 3 minutes if nothing happens
        Executors.newSingleThreadScheduledExecutor(r -> { Thread t = new Thread(r); t.setDaemon(true); return t; })
            .schedule(() -> srv.stop(0), 3, TimeUnit.MINUTES);
        openBrowser(url);
        status = "Waiting for login...";
        return url;
    }

    public static void logout(State s) { s.spotifyRefresh = ""; s.save(); access = ""; connected = false; title = artist = ""; status = "Not connected"; }

    static void exchange(State s, String code) throws Exception {
        String form = "grant_type=authorization_code&code=" + enc(code) + "&redirect_uri=" + enc(REDIRECT)
            + "&client_id=" + enc(s.spotifyClientId) + "&code_verifier=" + enc(verifier);
        storeToken(s, post(form));
    }

    static void refresh(State s) throws Exception {
        String form = "grant_type=refresh_token&refresh_token=" + enc(s.spotifyRefresh) + "&client_id=" + enc(s.spotifyClientId);
        storeToken(s, post(form));
    }

    static JsonObject post(String form) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create("https://accounts.spotify.com/api/token"))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(form)).build();
        HttpResponse<String> r = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
        if (r.statusCode() != 200) throw new IllegalStateException("token " + r.statusCode());
        return JsonParser.parseString(r.body()).getAsJsonObject();
    }

    static void storeToken(State s, JsonObject o) {
        access = o.get("access_token").getAsString();
        accessUntil = System.currentTimeMillis() + (o.get("expires_in").getAsLong() - 60) * 1000;
        if (o.has("refresh_token")) { s.spotifyRefresh = o.get("refresh_token").getAsString(); s.save(); }
        connected = true; status = "Connected";
    }

    static void poll(State s) throws Exception {
        if (s.spotifyRefresh.isBlank() || s.spotifyClientId.isBlank()) { connected = false; return; }
        if (access.isEmpty() || System.currentTimeMillis() > accessUntil) refresh(s);
        HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.spotify.com/v1/me/player/currently-playing"))
            .header("Authorization", "Bearer " + access).GET().build();
        HttpResponse<String> r = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
        if (r.statusCode() == 204) { playing = false; title = ""; artist = ""; status = "Nothing playing"; return; }
        if (r.statusCode() == 401) { access = ""; return; }
        if (r.statusCode() != 200) { status = "Spotify " + r.statusCode(); return; }
        JsonObject o = JsonParser.parseString(r.body()).getAsJsonObject();
        JsonElement item = o.get("item");
        if (item == null || item.isJsonNull()) { title = ""; return; }
        JsonObject it = item.getAsJsonObject();
        title = it.get("name").getAsString();
        StringBuilder a = new StringBuilder();
        JsonArray arr = it.getAsJsonArray("artists");
        for (int i = 0; i < arr.size(); i++) { if (i > 0) a.append(", "); a.append(arr.get(i).getAsJsonObject().get("name").getAsString()); }
        artist = a.toString();
        duration = it.get("duration_ms").getAsLong();
        progress = o.get("progress_ms").getAsLong();
        playing = o.get("is_playing").getAsBoolean();
        status = playing ? "Playing" : "Paused";
    }

    static String enc(String v) { return URLEncoder.encode(v, StandardCharsets.UTF_8); }

    static void openBrowser(String url) {
        try {
            String os = System.getProperty("os.name", "").toLowerCase();
            if (os.contains("win")) new ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", url).start();
            else if (os.contains("mac")) new ProcessBuilder("open", url).start();
            else new ProcessBuilder("xdg-open", url).start();
        } catch (Exception ignored) {}
    }
}

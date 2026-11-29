package com.boi.client;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Shows what is playing in the Spotify DESKTOP app on Windows.
 * No login or API: the app shows "Artist - Song" in its window title while a song plays.
 */
public class Spotify {
    public static volatile String title = "", artist = "";
    public static volatile long progress = 0, duration = 0;   // not available without the API
    public static volatile boolean playing = false, connected = false;
    public static volatile String status = "Open the Spotify desktop app";

    static ScheduledExecutorService pool;

    public static void start(State s) {
        if (pool != null) return;
        boolean win = System.getProperty("os.name", "").toLowerCase().contains("win");
        if (!win) { status = "Spotify display works on Windows only"; return; }
        pool = Executors.newSingleThreadScheduledExecutor(r -> { Thread t = new Thread(r, "boi-spotify"); t.setDaemon(true); return t; });
        pool.scheduleWithFixedDelay(() -> { try { poll(); } catch (Exception e) { status = "Error: " + e.getMessage(); } }, 2, 3, TimeUnit.SECONDS);
    }

    static void poll() throws Exception {
        Process p = new ProcessBuilder("tasklist", "/v", "/fi", "imagename eq Spotify.exe", "/fo", "csv", "/nh").redirectErrorStream(true).start();
        String best = null; boolean found = false;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (!line.toLowerCase().contains("spotify.exe")) continue;
                found = true;
                String t = line.substring(line.lastIndexOf("\",\"") + 3);
                if (t.endsWith("\"")) t = t.substring(0, t.length() - 1);
                t = t.trim();
                if (!t.isEmpty() && !t.equalsIgnoreCase("N/A") && !t.equalsIgnoreCase("N/D")) best = t;
            }
        }
        p.waitFor(3, TimeUnit.SECONDS);
        connected = found;
        if (!found) { title = ""; artist = ""; playing = false; status = "Open the Spotify desktop app"; return; }
        if (best == null || best.equals("Spotify") || best.equals("Spotify Free") || best.equals("Spotify Premium")) {
            title = ""; artist = ""; playing = false; status = "Nothing playing"; return;
        }
        int i = best.indexOf(" - ");
        if (i > 0) { artist = best.substring(0, i); title = best.substring(i + 3); }
        else { artist = ""; title = best; }
        playing = true; status = "Playing";
    }

    // kept so older code compiles; no login is needed any more
    public static String login(State s) { return ""; }
    public static void logout(State s) {}
}

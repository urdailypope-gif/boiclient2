package com.boi.client;

import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.*;

/** All saved settings and stats. Saved to config/boiclient.json */
public class State {
    public static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("boiclient.json");

    public static final String[] MODULES = {"Profit", "Transactions", "Spotify", "FPS", "Ping", "Keystrokes", "Coords"};
    public static final String[] THEME_NAMES = {"Electric", "Sunset", "Emerald", "Crimson", "Limelight", "Goldrush", "Plasma", "Nebula"};
    public static final int[] THEME_COLORS = {0x3B82F6, 0xFF6B35, 0x1ED48A, 0xE23B3B, 0xB5E61D, 0xFFB000, 0xE63CC8, 0x9B5CF6};

    public Map<String, Boolean> enabled = new LinkedHashMap<>();
    public int theme = 0;
    public boolean debug = false;
    public String spotifyClientId = "";
    public String spotifyRefresh = "";
    public String date = LocalDate.now().toString();
    public double sales, spent;
    public int sold, bought;
    public List<Tx> txs = new ArrayList<>();
    /** Profit of each finished day, date -> profit. */
    public Map<String, Double> daily = new LinkedHashMap<>();

    public static class Tx { public String type, item; public double amount; public String time; }

    public static State load() {
        State s = new State();
        try {
            if (Files.exists(FILE)) {
                State l = GSON.fromJson(Files.readString(FILE), State.class);
                if (l != null) s = l;
            }
        } catch (Exception ignored) {}
        if (s.spotifyClientId == null) s.spotifyClientId = "";
        if (s.spotifyRefresh == null) s.spotifyRefresh = "";
        if (s.enabled == null) s.enabled = new LinkedHashMap<>();
        if (s.txs == null) s.txs = new ArrayList<>();
        if (s.daily == null) s.daily = new LinkedHashMap<>();
        for (String m : MODULES) s.enabled.putIfAbsent(m, true);
        return s;
    }

    public void save() { try { Files.writeString(FILE, GSON.toJson(this)); } catch (Exception ignored) {} }

    public int accent() { return 0xFF000000 | THEME_COLORS[Math.floorMod(theme, THEME_COLORS.length)]; }
    public boolean on(String m) { return enabled.getOrDefault(m, true); }

    public void rollDay() {
        String today = LocalDate.now().toString();
        if (!today.equals(date)) {
            if (sold + bought > 0) daily.put(date, sales - spent);
            while (daily.size() > 30) daily.remove(daily.keySet().iterator().next());
            date = today; sales = spent = 0; sold = bought = 0; save(); }
    }
}

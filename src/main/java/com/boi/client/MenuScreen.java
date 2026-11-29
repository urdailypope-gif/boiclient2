package com.boi.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** Boi Client menu: dark panel, sidebar, stat cards, graph, Christmas lights. */
public class MenuScreen extends Screen {
    static final String[] TABS = {"Home", "Modules", "Transactions", "Theme"};
    static final int NAVY = 0xF00A1428, NAVY2 = 0xFF0F1D3A, CARD = 0xFF12234A, LINE = 0xFF1E3566;
    static final int TXT = 0xFFFFFFFF, MUTE = 0xFF8FA3C7, GREEN = 0xFF4BE08A, RED = 0xFFF0746C;
    static final int[] BULBS = {0xFFFF5A5A, 0xFFFFD54A, 0xFF5AA0FF, 0xFF5AE08A, 0xFFFFFFFF};

    final State s;
    int tab = 0;
    int px, py, pw, ph, sw = 104, cx, cy, cw;

    public MenuScreen(State s) { super(Text.literal("Boi Client")); this.s = s; }

    /** A flat button that draws itself. */
    static class Flat extends ButtonWidget {
        final Supplier<String> label; final BooleanSupplier on; final int kind; final int color;
        // kind: 0 = sidebar tab, 1 = toggle switch, 2 = color swatch
        Flat(int x, int y, int w, int h, int kind, int color, Supplier<String> label, BooleanSupplier on, PressAction press) {
            super(x, y, w, h, net.minecraft.text.Text.literal(""), press, DEFAULT_NARRATION_SUPPLIER);
            this.kind = kind; this.color = color; this.label = label; this.on = on;
        }
        @Override protected void drawIcon(DrawContext c, int mx, int my, float d) {
            var tr = MinecraftClient.getInstance().textRenderer;
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            boolean sel = on.getAsBoolean(), hov = isHovered();
            c.fill(x, y, x + w, y + h, kind == 0 ? NAVY2 : 0xFF0A1428);
            if (kind == 0) {
                if (sel) { fillR(c, x, y, w, h, 0xFF1B3A80); c.fill(x, y + 2, x + 2, y + h - 2, BoiAccent.get()); }
                else if (hov) fillR(c, x, y, w, h, 0xFF142B5C);
                c.drawTextWithShadow(tr, label.get(), x + 9, y + (h - 8) / 2, sel ? TXT : MUTE);
            } else if (kind == 1) {
                fillR(c, x, y, w, h, sel ? BoiAccent.get() : 0xFF2A3A5E);
                int k = sel ? x + w - h + 2 : x + 2;
                fillR(c, k, y + 2, h - 4, h - 4, 0xFFFFFFFF);
            } else {
                fillR(c, x, y, w, h, 0xFF000000 | color);
                if (sel) outline(c, x - 2, y - 2, w + 4, h + 4, 0xFFFFFFFF);
                else if (hov) outline(c, x - 1, y - 1, w + 2, h + 2, 0xFFB0C0E0);
                c.drawCenteredTextWithShadow(tr, label.get(), x + w / 2, y + h / 2 - 4, 0xFFFFFFFF);
            }
        }
    }
    /** Holds the current accent color so widgets can read it. */
    static class BoiAccent { static int v = 0xFF3B82F6; static int get() { return v; } }

    static void fillR(DrawContext c, int x, int y, int w, int h, int col) {
        c.fill(x + 1, y, x + w - 1, y + h, col);
        c.fill(x, y + 1, x + w, y + h - 1, col);
    }
    static void outline(DrawContext c, int x, int y, int w, int h, int col) {
        c.fill(x, y, x + w, y + 1, col); c.fill(x, y + h - 1, x + w, y + h, col);
        c.fill(x, y, x + 1, y + h, col); c.fill(x + w - 1, y, x + w, y + h, col);
    }

    void layout() {
        pw = Math.min(width - 16, 440); ph = Math.min(height - 16, 250);
        px = (width - pw) / 2; py = (height - ph) / 2;
        cx = px + sw + 10; cy = py + 26; cw = pw - sw - 20;
        BoiAccent.v = s.accent();
    }

    @Override protected void init() {
        layout();
        for (int i = 0; i < TABS.length; i++) {
            int idx = i;
            addDrawableChild(new Flat(px + 8, py + 56 + i * 22, sw - 12, 19, 0, 0, () -> TABS[idx], () -> tab == idx,
                b -> { tab = idx; clearAndInit(); }));
        }
        if (tab == 1) {
            for (int i = 0; i < State.MODULES.length; i++) {
                String m = State.MODULES[i];
                addDrawableChild(new Flat(cx + cw - 36, cy + 24 + i * 24, 30, 14, 1, 0, () -> "", () -> s.on(m),
                    b -> { s.enabled.put(m, !s.on(m)); s.save(); }));
            }
        }
        if (tab == 3) {
            int w = (cw - 18) / 4;
            for (int i = 0; i < State.THEME_NAMES.length; i++) {
                int idx = i;
                addDrawableChild(new Flat(cx + (i % 4) * (w + 6), cy + 30 + (i / 4) * 48, w, 38, 2, State.THEME_COLORS[i],
                    () -> State.THEME_NAMES[idx], () -> s.theme == idx,
                    b -> { s.theme = idx; s.save(); BoiAccent.v = s.accent(); }));
            }
        }
    }

    @Override public void renderBackground(DrawContext c, int mx, int my, float delta) {
        super.renderBackground(c, mx, my, delta);
        layout();
        var tr = textRenderer;
        int acc = s.accent();
        // panel + border
        fillR(c, px - 1, py - 1, pw + 2, ph + 2, acc & 0x66FFFFFF | 0x66000000);
        fillR(c, px, py, pw, ph, NAVY);
        c.fill(px + sw, py + 20, px + sw + 1, py + ph - 8, LINE);
        // Christmas lights string
        c.fill(px + 4, py + 5, px + pw - 4, py + 6, 0xFF1F5A34);
        long t = System.currentTimeMillis() / 500;
        for (int x = px + 8, i = 0; x < px + pw - 8; x += 14, i++) {
            int col = BULBS[i % BULBS.length];
            if (((t + i) % 3) == 0) col = (col & 0x00FFFFFF) | 0x99000000;
            c.fill(x, py + 6, x + 4, py + 11, col);
        }
        // sidebar header
        c.drawTextWithShadow(tr, "BOI CLIENT", px + 12, py + 20, acc);
        c.drawTextWithShadow(tr, "v1.0  Right Shift", px + 12, py + 32, MUTE);
        String name = client != null && client.player != null ? client.player.getName().getString() : "player";
        fillR(c, px + 8, py + ph - 30, sw - 12, 22, CARD);
        c.drawTextWithShadow(tr, name.length() > 11 ? name.substring(0, 11) : name, px + 14, py + ph - 23, TXT);
        s.rollDay();
        // greeting
        c.drawTextWithShadow(tr, "Hello, " + name, cx, py + 12, MUTE);
        if (tab == 0) drawProfit(c); else if (tab == 1) drawModules(c); else if (tab == 2) drawTx(c);
        else c.drawTextWithShadow(tr, "Theme color", cx, cy + 10, TXT);
    }

    void drawProfit(DrawContext c) {
        var tr = textRenderer;
        double p = s.sales - s.spent;
        c.drawTextWithShadow(tr, "Profit of the Day  " + s.date, cx, cy + 2, TXT);
        int w = (cw - 12) / 3, y = cy + 16;
        card(c, cx, y, w, "SOLD (" + s.sold + ")", "+$" + Auction.fmt(s.sales), GREEN);
        card(c, cx + w + 6, y, w, "BOUGHT (" + s.bought + ")", "-$" + Auction.fmt(s.spent), RED);
        card(c, cx + 2 * (w + 6), y, w, "PROFIT", (p < 0 ? "-" : "+") + "$" + Auction.fmt(p), p < 0 ? RED : GREEN);
        // step graph of running profit
        // now playing card
        fillR(c, cx, y + 44, cw, 26, CARD);
        String np = Spotify.title.isEmpty() ? (Spotify.connected ? "Nothing playing" : "Spotify: /boi spotify id <clientId>, then /boi spotify login") : Spotify.title + " - " + Spotify.artist;
        if (np.length() > 58) np = np.substring(0, 58) + "..";
        c.drawTextWithShadow(tr, "NOW PLAYING", cx + 6, y + 49, MUTE);
        c.drawTextWithShadow(tr, np, cx + 6, y + 59, TXT);
        int gy = y + 74, gh = Math.max(40, py + ph - 70 - gy);
        fillR(c, cx, gy, cw, gh, CARD);
        c.drawTextWithShadow(tr, "MONEY THIS SESSION", cx + 6, gy + 5, MUTE);
        List<Double> run = new ArrayList<>(); double sum = 0; run.add(0.0);
        for (State.Tx x : s.txs) { sum += x.type.equals("SOLD") ? x.amount : -x.amount; run.add(sum); }
        double mn = 0, mx = 0; for (double v : run) { mn = Math.min(mn, v); mx = Math.max(mx, v); }
        if (mx - mn < 1) mx = mn + 1;
        int gx0 = cx + 8, gx1 = cx + cw - 8, gy0 = gy + 18, gy1 = gy + gh - 6;
        int prevY = gy1 - (int) ((run.get(0) - mn) / (mx - mn) * (gy1 - gy0));
        int n = run.size();
        for (int i = 1; i < n; i++) {
            int x0 = gx0 + (int) ((i - 1) / (double) Math.max(1, n - 1) * (gx1 - gx0));
            int x1 = gx0 + (int) (i / (double) Math.max(1, n - 1) * (gx1 - gx0));
            int yy = gy1 - (int) ((run.get(i) - mn) / (mx - mn) * (gy1 - gy0));
            c.fill(x0, prevY, x1, prevY + 1, GREEN);
            c.fill(x1, Math.min(prevY, yy), x1 + 1, Math.max(prevY, yy) + 1, GREEN);
            prevY = yy;
        }
        if (n == 1) c.drawCenteredTextWithShadow(tr, "No sales yet", cx + cw / 2, gy + gh / 2, MUTE);
        // previous days
        int y2 = gy + gh + 6;
        c.drawTextWithShadow(tr, "Previous days", cx, y2, acc());
        List<Map.Entry<String, Double>> days = new ArrayList<>(s.daily.entrySet());
        if (days.isEmpty()) c.drawTextWithShadow(tr, "none yet", cx + 80, y2, MUTE);
        for (int i = days.size() - 1, k = 0; i >= 0 && k < 3; i--, k++) {
            double v = days.get(i).getValue();
            c.drawTextWithShadow(tr, days.get(i).getKey() + " " + (v < 0 ? "-" : "+") + "$" + Auction.fmt(v), cx + 80 + k * 105, y2, v < 0 ? RED : GREEN);
        }
    }

    int acc() { return s.accent(); }

    void card(DrawContext c, int x, int y, int w, String label, String value, int col) {
        fillR(c, x, y, w, 38, CARD);
        c.drawTextWithShadow(textRenderer, label, x + 6, y + 6, MUTE);
        c.drawTextWithShadow(textRenderer, value, x + 6, y + 21, col);
    }

    void drawModules(DrawContext c) {
        c.drawTextWithShadow(textRenderer, "Modules", cx, cy + 6, TXT);
        for (int i = 0; i < State.MODULES.length; i++) {
            int y = cy + 20 + i * 24;
            fillR(c, cx, y, cw, 22, CARD);
            c.drawTextWithShadow(textRenderer, State.MODULES[i], cx + 8, y + 7, TXT);
        }
    }

    void drawTx(DrawContext c) {
        c.drawTextWithShadow(textRenderer, "Transactions  " + s.txs.size(), cx, cy + 2, TXT);
        int y = cy + 16;
        if (s.txs.isEmpty()) c.drawTextWithShadow(textRenderer, "Nothing yet. Buy or sell something on /ah.", cx, y, MUTE);
        for (int i = s.txs.size() - 1, k = 0; i >= 0 && k < 11; i--, k++) {
            State.Tx x = s.txs.get(i);
            boolean sold = x.type.equals("SOLD");
            fillR(c, cx, y, cw, 14, CARD);
            String item = x.item.length() > 24 ? x.item.substring(0, 24) + ".." : x.item;
            c.drawTextWithShadow(textRenderer, (sold ? "+" : "-") + "$" + Auction.fmt(x.amount), cx + 5, y + 3, sold ? GREEN : RED);
            c.drawTextWithShadow(textRenderer, item, cx + 70, y + 3, TXT);
            c.drawTextWithShadow(textRenderer, x.time, cx + cw - 32, y + 3, MUTE);
            y += 16;
        }
    }

    @Override public boolean shouldPause() { return false; }
}

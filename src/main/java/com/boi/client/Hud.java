package com.boi.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;

import java.util.List;

public class Hud {
    static final int BG = 0xD00A1428, WHITE = 0xFFFFFFFF, MUTE = 0xFFB0B8C0, GREEN = 0xFF5FD68A, RED = 0xFFF0746C;

    public static void render(DrawContext ctx, State s) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;
        s.rollDay();
        TextRenderer tr = mc.textRenderer;
        int acc = s.accent();
        int y = 6;

        if (s.on("Profit")) {
            double p = s.sales - s.spent;
            y = panel(ctx, tr, 6, y, 150, 34, acc);
            ctx.drawTextWithShadow(tr, "Profit today", 12, y - 30, MUTE);
            ctx.drawTextWithShadow(tr, (p < 0 ? "-" : "+") + "$" + Auction.fmt(p), 12, y - 19, p < 0 ? RED : GREEN);
        }
        if (s.on("Transactions")) {
            List<State.Tx> t = s.txs;
            int n = Math.min(5, t.size());
            int h = 16 + Math.max(n, 1) * 11;
            y = panel(ctx, tr, 6, y, 170, h, acc);
            int ty = y - h + 4;
            ctx.drawTextWithShadow(tr, "Transactions", 12, ty, MUTE); ty += 11;
            if (n == 0) ctx.drawTextWithShadow(tr, "none yet", 12, ty, MUTE);
            for (int i = 0; i < n; i++) {
                State.Tx x = t.get(t.size() - 1 - i);
                boolean sold = x.type.equals("SOLD");
                String item = x.item.length() > 16 ? x.item.substring(0, 16) + ".." : x.item;
                ctx.drawTextWithShadow(tr, (sold ? "+" : "-") + "$" + Auction.fmt(x.amount) + " " + item, 12, ty, sold ? GREEN : RED);
                ty += 11;
            }
        }
        if (s.on("Spotify")) {
            String t = Spotify.title.isEmpty() ? (Spotify.connected ? "Nothing playing" : "Spotify: not connected") : Spotify.title;
            String a = Spotify.artist;
            if (t.length() > 26) t = t.substring(0, 26) + "..";
            if (a.length() > 26) a = a.substring(0, 26) + "..";
            y = panel(ctx, tr, 6, y, 150, 34, acc);
            ctx.drawTextWithShadow(tr, t, 12, y - 30, WHITE);
            ctx.drawTextWithShadow(tr, a, 12, y - 19, MUTE);
            if (Spotify.duration > 0) {
                int w = 138, f = (int) (w * Math.min(1.0, Spotify.progress / (double) Spotify.duration));
                ctx.fill(12, y - 8, 12 + w, y - 6, 0xFF2A3A5E);
                ctx.fill(12, y - 8, 12 + f, y - 6, acc);
            }
        }
        if (s.on("FPS") || s.on("Ping") || s.on("Coords")) {
            StringBuilder sb = new StringBuilder();
            if (s.on("FPS")) sb.append(mc.getCurrentFps()).append(" FPS  ");
            if (s.on("Ping")) {
                PlayerListEntry e = mc.getNetworkHandler() == null ? null : mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
                sb.append(e == null ? 0 : e.getLatency()).append(" ms  ");
            }
            if (s.on("Coords")) sb.append((int) mc.player.getX()).append(" ").append((int) mc.player.getY()).append(" ").append((int) mc.player.getZ());
            String str = sb.toString().trim();
            y = panel(ctx, tr, 6, y, tr.getWidth(str) + 12, 16, acc);
            ctx.drawTextWithShadow(tr, str, 12, y - 12, WHITE);
        }
        if (s.on("Keystrokes")) {
            var o = mc.options;
            key(ctx, tr, 6 + 22, y, "W", o.forwardKey.isPressed(), acc);
            key(ctx, tr, 6, y + 22, "A", o.leftKey.isPressed(), acc);
            key(ctx, tr, 6 + 22, y + 22, "S", o.backKey.isPressed(), acc);
            key(ctx, tr, 6 + 44, y + 22, "D", o.rightKey.isPressed(), acc);
        }
    }

    /** Draws a panel with an accent line at the left. Returns the y for the next panel. */
    static int panel(DrawContext ctx, TextRenderer tr, int x, int y, int w, int h, int acc) {
        ctx.fill(x, y, x + w, y + h, BG);
        ctx.fill(x, y, x + 2, y + h, acc);
        return y + h + 4;
    }

    static void key(DrawContext ctx, TextRenderer tr, int x, int y, String label, boolean down, int acc) {
        ctx.fill(x, y, x + 20, y + 20, down ? acc : BG);
        ctx.drawTextWithShadow(tr, label, x + 10 - tr.getWidth(label) / 2, y + 6, WHITE);
    }
}

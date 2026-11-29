package com.boi.client;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.regex.*;

/** Reads auction chat lines. Several wordings are accepted. Use /boi debug to see lines that don't match. */
public class Auction {
    static final String AMT = "\\$\\s?([\\d.,]+\\s?[kmbt]?)\\b";
    // type: true = sale (money in), false = purchase (money out); item/amount are regex group numbers
    record P(Pattern re, boolean sale, int item, int amt) {}
    static final P[] PATTERNS = {
        // "You sold Diamond x64 for $12.8K"  /  "Sold 1 Totem of Undying for $43.7K"
        new P(Pattern.compile("(?i)\\bsold\\s+(.+?)\\s+(?:to\\s+\\S+\\s+)?for\\s+" + AMT), true, 1, 2),
        // "Steve bought your Elytra for $1.2M"
        new P(Pattern.compile("(?i)\\bbought\\s+your\\s+(.+?)\\s+for\\s+" + AMT), true, 1, 2),
        // "Your Elytra has been sold for $1.2M" / "Your Elytra sold for $1.2M"
        new P(Pattern.compile("(?i)\\byour\\s+(.+?)\\s+(?:has\\s+been\\s+|was\\s+)?sold\\s+for\\s+" + AMT), true, 1, 2),
        // "You bought 1 Totem of Undying for $43.7K" / "Bought 1 Totem ... for $43.7K" / purchased
        new P(Pattern.compile("(?i)\\b(?:bought|purchased)\\s+(.+?)\\s+(?:from\\s+\\S+\\s+)?for\\s+" + AMT), false, 1, 2),
        // Fallback for /sell and other wordings: any line with "sold" and a $ amount, e.g. "Sold 64 Diamond: $12.8K"
        new P(Pattern.compile("(?i)\\bsold\\b(.*?)" + AMT), true, 1, 2),
        // "+$12.8K" next to the word selling/sell
        new P(Pattern.compile("(?i)\\bsell(?:ing)?\\b(.*?)" + AMT), true, 1, 2),
    };

    public static boolean handle(State s, String line) {
        s.rollDay();
        line = line.trim();
        for (P p : PATTERNS) {
            Matcher m = p.re().matcher(line);
            if (!m.find()) continue;
            double amt = parse(m.group(p.amt()));
            if (amt <= 0) continue;
            if (p.sale()) { s.sales += amt; s.sold++; } else { s.spent += amt; s.bought++; }
            State.Tx t = new State.Tx();
            String item = m.group(p.item()).replaceAll("^[\\s:,\\-]+|[\\s:,\\-]+$", ""); if (item.isEmpty()) item = "items";
            t.type = p.sale() ? "SOLD" : "BOUGHT"; t.item = item; t.amount = amt;
            t.time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
            s.txs.add(t);
            while (s.txs.size() > 100) s.txs.remove(0);
            s.save();
            return true;
        }
        return false;
    }

    public static double parse(String x) {
        x = x.trim().toLowerCase().replace(",", "");
        double mult = 1;
        if (!x.isEmpty()) switch (x.charAt(x.length() - 1)) {
            case 'k' -> mult = 1e3; case 'm' -> mult = 1e6; case 'b' -> mult = 1e9; case 't' -> mult = 1e12;
        }
        if (mult != 1) x = x.substring(0, x.length() - 1).trim();
        try { return Double.parseDouble(x) * mult; } catch (Exception e) { return 0; }
    }

    public static String fmt(double v) {
        double a = Math.abs(v);
        if (a >= 1e12) return String.format("%.2fT", a / 1e12);
        if (a >= 1e9) return String.format("%.2fB", a / 1e9);
        if (a >= 1e6) return String.format("%.2fM", a / 1e6);
        if (a >= 1e3) return String.format("%.1fK", a / 1e3);
        return String.format("%.0f", a);
    }
}

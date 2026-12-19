package io.github.savamiso2.bowconquest.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

public final class Text {
    private Text() {}

    public static final Component PREFIX = Component.text("[弓] ", NamedTextColor.GOLD);

    public static Component c(String s, TextColor color) {
        return Component.text(s, color).decoration(TextDecoration.ITALIC, false);
    }

    public static Component info(String s) {
        return PREFIX.append(Component.text(s, NamedTextColor.YELLOW));
    }

    public static Component err(String s) {
        return PREFIX.append(Component.text(s, NamedTextColor.RED));
    }

    public static String bar(double ratio, int len) {
        int n = (int) Math.round(Math.max(0, Math.min(1, ratio)) * len);
        return "■".repeat(n) + "□".repeat(len - n);
    }

    public static String time(int seconds) {
        seconds = Math.max(0, seconds);
        return String.format("%02d:%02d", seconds / 60, seconds % 60);
    }
}

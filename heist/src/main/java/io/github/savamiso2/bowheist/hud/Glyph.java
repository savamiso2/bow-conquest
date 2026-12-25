package io.github.savamiso2.bowheist.hud;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextDecoration;

/** tools/build_pack.py のフォントと合わせた文字の割り当て。 */
public final class Glyph {
    private Glyph() {}
    public static final Key HUD = Key.key("bowheist", "hud");
    public static final Key GUI = Key.key("bowheist", "gui");
    public static final Key SPACE = Key.key("bowheist", "space");

    public static final char COIN = '\uE000', ARROW = '\uE001', BAG = '\uE002', HAND = '\uE003',
            POUCH = '\uE004', EXIT = '\uE005', CLOCK = '\uE006';
    public static final char POUCH4 = '\uE100', POUCH5 = '\uE101', SHOP = '\uE102';

    public static Component icon(char c) {
        return Component.text(String.valueOf(c)).font(HUD).color(NamedTextColor.WHITE).shadowColor(ShadowColor.none());
    }

    /** px ぶん動かす（負なら左へ）。 */
    public static Component shift(int px) {
        StringBuilder sb = new StringBuilder();
        char base = px < 0 ? '\uF800' : '\uF820';
        int n = Math.abs(px);
        for (int bit = 8; bit >= 0; bit--) {
            while (n >= (1 << bit)) {
                sb.append((char) (base + bit));
                n -= 1 << bit;
            }
        }
        return Component.text(sb.toString()).font(SPACE);
    }

    /** チェスト画面のタイトルに背景画像を敷く。 */
    public static Component guiTitle(char bg, Component title) {
        return Component.text()
                .append(shift(-8))
                .append(Component.text(String.valueOf(bg)).font(GUI).color(NamedTextColor.WHITE).shadowColor(ShadowColor.none()))
                .append(shift(-177 + 8))
                .append(title.color(NamedTextColor.WHITE).decoration(TextDecoration.ITALIC, false))
                .build();
    }

    public static String money(int v) {
        return String.format("%,d", v);
    }
}

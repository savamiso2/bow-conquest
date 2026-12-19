package io.github.savamiso2.bowconquest.hud;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;

/**
 * フォントグリフでHUDを組むための道具。幅はすべて Glyphs.ADV（生成時に画像から計算）で数える。
 * 「ビジュアルと内部数値を分ける」ため、ここは描くだけで、値は呼び出し側が渡す。
 */
public final class GlyphText {
    private GlyphText() {}

    public static final Key SPACE = Key.key("bowconquest", "space");
    public static final Key HUD = Key.key("bowconquest", "hud");
    public static final Key TOP = Key.key("bowconquest", "top");
    public static final Key UI = Key.key("bowconquest", "ui");
    public static final Key CENTER = Key.key("bowconquest", "center");
    public static final Key WORLD = Key.key("bowconquest", "world");

    /** 生成グリフの合計幅（px）。 */
    public static int width(String s) {
        int w = 0;
        for (int i = 0; i < s.length(); i++) {
            int idx = s.charAt(i) - Glyphs.BASE;
            if (idx >= 0 && idx < Glyphs.ADV.length) w += Glyphs.ADV[idx];
        }
        return w;
    }

    /** 任意のピクセルぶん左右に送る文字列（負で左）。 */
    public static String spaceChars(int px) {
        StringBuilder sb = new StringBuilder();
        char base = px < 0 ? '\uF801' : '\uF821';
        int n = Math.abs(px);
        for (int bit = 8; bit >= 0; bit--) {
            while (n >= (1 << bit)) {
                sb.append((char) (base + bit));
                n -= 1 << bit;
            }
        }
        return sb.toString();
    }

    public static Component shift(int px) {
        if (px == 0) return Component.empty();
        return Component.text(spaceChars(px)).font(SPACE);
    }

    /** グリフ文字列を、白・影なしで指定フォントの部品にする。 */
    public static Component glyph(String s, Key font) {
        return Component.text(s, NamedTextColor.WHITE).font(font).shadowColor(ShadowColor.none());
    }

    /** 数字をグリフに置き換える（digits は "0123456789./x:" の順の14文字）。 */
    public static String digits(String text, String digits) {
        StringBuilder sb = new StringBuilder();
        for (char c : text.toCharArray()) {
            int i = switch (c) {
                case '.' -> 10;
                case '/' -> 11;
                case 'x' -> 12;
                case ':' -> 13;
                default -> c >= '0' && c <= '9' ? c - '0' : -1;
            };
            if (i >= 0) sb.append(digits.charAt(i));
        }
        return sb.toString();
    }

    /**
     * 幅 baseWidth の部品の真ん中に、幅 overWidth の部品を重ねる。合計の送り幅は baseWidth のまま。
     */
    public static void overlay(TextComponent.Builder b, Component base, int baseWidth, Component over, int overWidth) {
        b.append(base);
        int s1 = -((baseWidth + overWidth) / 2);
        b.append(shift(s1));
        b.append(over);
        b.append(shift(-(s1 + overWidth)));
    }

    public static char at(String s, int i) {
        return s.charAt(Math.max(0, Math.min(s.length() - 1, i)));
    }
}

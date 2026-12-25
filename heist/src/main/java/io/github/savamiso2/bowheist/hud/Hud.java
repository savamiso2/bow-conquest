package io.github.savamiso2.bowheist.hud;

import io.github.savamiso2.bowheist.game.Arrow;
import io.github.savamiso2.bowheist.game.Side;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;

import java.util.List;

/**
 * 画面のHUDを1行の文字として組む。上はボスバーの名前、下はアクションバー。
 * 絵と数字は tools/hud_art.py のフォント、帯・コンパス・ゲージは tools/shaders/text.* が描く。
 * ここは値を受け取って並べるだけで、試合の状態は持たない。
 */
public final class Hud {
    private Hud() {}

    private static final Key FONT = Key.key("bowheist", "ingame");

    /** 色の番号（text.vsh の tint）。 */
    public static final int WHITE = 0, RED = 1, BLUE = 2, GOLD = 3, DIM = 4, INK = 5, ALERT = 6, SAND = 7;
    /** 置き場所: そのまま / 画面の左端 / 右端。 */
    private static final int MID = 0, LEFT = 1, RIGHT = 2;
    /** シェーダーが描く部品の番号（text.fsh の part）。 */
    private static final int PLATE_RED = 0, PLATE_BLUE = 1, CLOCK = 2, DIAL = 3, NEEDLE = 4, HP = 5, SHADE = 6, TILE = 7, TICKS = 8, VALUE = 9, CREW = 10, FALLEN = 11, SHARDS = 12, STRIP = 13;

    /** 自分の搬入口への向き。turn は 0〜1（上が正面、時計回り）。 */
    public record Pointer(double turn, int distance, boolean open) {}

    /** 上のHUD。moveLeft が負なら搬入口の輪を出さない。lead は勝っているチーム（同点なら null）。 */
    public record Top(Side me, int red, int blue, int seconds, double left, int round, double moveLeft, int moveSeconds, boolean moveSoon, Pointer pointer, double shine) {
        Side lead() {
            return red == blue ? null : red > blue ? Side.RED : Side.BLUE;
        }
    }

    public record Ammo(Arrow type, int count, boolean selected) {}

    /** 運んでいる物。have / need は掴んでいる人数と、持ち上がる人数。value が負なら頭。 */
    public record Carry(String name, int value, double condition, int have, int need) {}

    /** 下のHUD。reload が負ならリロードしていない。 */
    public record Low(double hp, double maxHp, boolean bandage, int arrows, int mag, double reload, boolean normalSelected, List<Ammo> special,
                      int shards, int maxShards, int shardValue, Carry carry) {}

    /** 真ん中の短いお知らせ。 */
    public record Notice(String text, int color) {}

    // ------------------------------------------------------------ 並べる道具

    /** 画面中央からの位置（px）を指定して置く。左右同じ幅で閉じるので、中央揃えの行でも位置がずれない。 */
    private static final class Line {
        private static final int HALF = 230;
        private final TextComponent.Builder b = Component.text();
        private int cur = -HALF;

        private void add(int x, Component c, int width) {
            if (x != cur) b.append(Glyph.shift(x - cur));
            b.append(c);
            cur = x + width;
        }

        void glyph(int x, String s, int side, int tint) {
            if (!s.isEmpty()) add(x, Component.text(s, color(254, 80 + side, tint)).font(FONT).shadowColor(ShadowColor.none()), width(s));
        }

        void part(int x, String s, int kind, double amount, int state) {
            int v = (int) Math.round(Math.max(0, Math.min(1, amount)) * 255);
            add(x, Component.text(s, color(253, v, kind * 16 + state)).font(FONT).shadowColor(ShadowColor.none()), width(s));
        }

        /** バニラの字。dy は行の高さから下へずらすpx（-20〜43）。 */
        void text(int x, String s, int dy, int tint) {
            int g = (dy + 20) * 4;
            add(x, Component.text(s, color(254, g, tint)).shadowColor(ShadowColor.shadowColor(254, g, INK, 215)), textWidth(s));
        }

        void centered(String s, int dy, int tint) {
            text(-textWidth(s) / 2, s, dy, tint);
        }

        Component done() {
            b.append(Glyph.shift(HALF - cur));
            return b.build();
        }
    }

    private static TextColor color(int r, int g, int b) {
        return TextColor.color(r, g, b);
    }

    private static int width(String s) {
        int w = 0;
        for (int i = 0; i < s.length(); i++) w += HudGlyphs.ADV[s.charAt(i) - HudGlyphs.BASE];
        return w;
    }

    /** バニラの字の送り幅。日本語は9px。 */
    static int textWidth(String s) {
        int w = 0;
        for (char c : s.toCharArray()) {
            if (c > 0x7E) w += 9;
            else if ("i!.,:;'|".indexOf(c) >= 0) w += 2;
            else if ("l`".indexOf(c) >= 0) w += 3;
            else if (" It()[]{}*\"".indexOf(c) >= 0) w += 4;
            else if ("fk<>".indexOf(c) >= 0) w += 5;
            else w += c == '@' || c == '~' ? 7 : 6;
        }
        return w;
    }

    private static String digits(String set, String text) {
        StringBuilder sb = new StringBuilder();
        for (char c : text.toCharArray()) {
            int i = HudGlyphs.ORDER.indexOf(c);
            if (i >= 0) sb.append(set.charAt(i));
        }
        return sb.toString();
    }

    private static String clock(int s) {
        return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
    }

    private static int icon(Arrow a) {
        return switch (a) {
            case NORMAL -> 0;
            case IMPACT -> 1;
            case PIN -> 2;
            case PULL -> 3;
            case CUT -> 4;
            case SMOKE -> 5;
        };
    }

    private static final int BANDAGE = 6, COIN = 7;

    private static String at(String s, int i) {
        return s.substring(i, i + 1);
    }

    // ------------------------------------------------------------ 上

    public static Component top(Top t) {
        Line l = new Line();
        for (Side s : Side.values()) {
            boolean red = s == Side.RED;
            l.part(red ? -118 : 28, HudGlyphs.PLATE, red ? PLATE_RED : PLATE_BLUE, t.shine, (t.me == s ? 1 : 0) + (t.lead() == s ? 2 : 0));
            l.glyph(red ? -106 : 97, at(HudGlyphs.TEAM, red ? 0 : 1), MID, SAND);
            String n = digits(HudGlyphs.NUM_TOP, Glyph.money(red ? t.red : t.blue));
            l.glyph(red ? -39 - width(n) : 40, n, MID, WHITE);
        }
        boolean hot = t.seconds <= 30;
        l.part(-32, HudGlyphs.CLOCK, CLOCK, t.left, t.round + (hot ? 4 : 0));
        String c = digits(HudGlyphs.NUM_TOP, clock(t.seconds));
        l.glyph(-(width(c) - 2) / 2, c, MID, hot ? ALERT : SAND);
        if (t.moveLeft >= 0) {
            l.part(-100, HudGlyphs.STRIP, STRIP, 1, 0);
            l.part(-14, HudGlyphs.DIAL, DIAL, t.moveLeft, t.moveSoon ? 1 : 0);
            int text = t.moveSoon ? ALERT : SAND;
            String m = digits(HudGlyphs.NUM_DIAL, clock(t.moveSeconds));
            int x = -18 - width(m);
            l.glyph(x, m, MID, text);
            String label = at(HudGlyphs.WORDS, t.pointer == null || t.pointer.open ? 0 : 1);
            l.glyph(x - width(label), label, MID, text);
            if (t.pointer != null && t.me != null) {
                l.part(-14, HudGlyphs.DIAL, NEEDLE, t.pointer.turn, (t.me == Side.BLUE ? 1 : 0) + (t.pointer.open ? 0 : 2));
                String d = digits(HudGlyphs.NUM_DIAL, t.pointer.distance + "m");
                int tint = t.pointer.open ? t.me == Side.RED ? RED : BLUE : DIM;
                l.glyph(18, d, MID, tint);
                l.glyph(18 + width(d), at(HudGlyphs.WORDS, t.pointer.open ? 2 : 3), MID, tint);
            }
        }
        return l.done();
    }

    // ------------------------------------------------------------ 下

    public static Component low(Low s, Notice notice) {
        Line l = new Line();
        // 左下: 体力と包帯
        boolean weak = s.hp <= s.maxHp * 0.3;
        l.part(-212, HudGlyphs.SHADE, SHADE, 1, 0);
        String hp = digits(HudGlyphs.NUM_LOW, String.valueOf((int) Math.ceil(s.hp)));
        l.glyph(-199, hp, LEFT, weak ? ALERT : WHITE);
        l.glyph(-197 + width(hp), digits(HudGlyphs.NUM_FOOT, "/" + (int) s.maxHp), LEFT, DIM);
        if (s.bandage) l.glyph(-130, at(HudGlyphs.ICON_FOOT, BANDAGE), LEFT, WHITE);
        l.part(-200, HudGlyphs.HP, HP, s.hp / s.maxHp, weak ? 1 : 0);

        // 真ん中: 運んでいる物とお知らせ
        if (s.carry != null) {
            Carry c = s.carry;
            l.centered(c.name, 0, SAND);
            if (c.value >= 0) {
                String v = digits(HudGlyphs.NUM_VALUE, Glyph.money(c.value));
                l.glyph(-(width(v) - 2) / 2, v, MID, GOLD);
                l.part(-60, HudGlyphs.VALUE, VALUE, c.condition, 0);
            }
            int n = Math.min(5, Math.max(c.have, c.need));
            if (n > 1) l.part(-(n * 9 - 1) / 2, HudGlyphs.CREW, CREW, (c.have * 16 + c.need) / 255.0, 0);
        }
        if (notice != null) l.centered(notice.text, -14, notice.color);

        // 右下: 特殊矢と普通の矢
        l.part(52, HudGlyphs.SHADE, SHADE, 1, 1);
        int x = 152 - 26 * s.special.size();
        for (Ammo a : s.special) {
            l.part(x, HudGlyphs.TILE, TILE, 1, (a.selected ? 1 : 0) + (a.count == 0 ? 2 : 0));
            l.glyph(x + 4, at(HudGlyphs.ICON_TILE, icon(a.type)), RIGHT, a.count == 0 ? DIM : WHITE);
            String n = digits(HudGlyphs.NUM_TILE, String.valueOf(a.count));
            l.glyph(x + 23 - width(n), n, RIGHT, a.count == 0 ? DIM : WHITE);
            x += 26;
        }
        boolean reloading = s.reload >= 0;
        l.glyph(161, at(HudGlyphs.ICON_FOOT, 0), RIGHT, s.normalSelected ? WHITE : DIM);
        String n = digits(HudGlyphs.NUM_LOW, String.valueOf(s.arrows));
        l.glyph(200 - width(n), n, RIGHT, s.arrows == 0 ? ALERT : s.normalSelected ? WHITE : DIM);
        l.part(158, HudGlyphs.TICKS, TICKS, reloading ? s.reload : s.arrows / (double) s.mag, reloading ? 1 : 0);
        if (s.shards > 0) {
            String v = digits(HudGlyphs.NUM_SHARD, String.valueOf(s.shardValue));
            l.glyph(200 - width(v), v, RIGHT, GOLD);
            l.glyph(182 - width(v), at(HudGlyphs.ICON_SHARD, COIN), RIGHT, WHITE);
            l.part(152, HudGlyphs.SHARDS, SHARDS, s.shards / (double) s.maxShards, 0);
        }
        return l.done();
    }

    /** 倒れている間。hits は頭の残り耐久（0 なら壊された）。left は搬入口が移るまでの残り。 */
    public static Component down(int hits, double left, int seconds, Notice notice) {
        Line l = new Line();
        l.part(-18, HudGlyphs.FALLEN, FALLEN, left, Math.max(0, hits));
        l.glyph(-8, HudGlyphs.SKULL, MID, hits > 0 ? WHITE : DIM);
        l.centered(notice != null ? notice.text : hits > 0 ? "味方が頭を搬入口へ運ぶと復活" : "頭が壊された", -12, notice != null ? notice.color : SAND);
        l.centered("全員の復活まで " + clock(seconds), -1, hits > 0 ? DIM : ALERT);
        return l.done();
    }

    /** 1行だけの文字（準備中・結果など）。 */
    public static Component plain(String text, int color) {
        Line l = new Line();
        l.centered(text, 0, color);
        return l.done();
    }
}

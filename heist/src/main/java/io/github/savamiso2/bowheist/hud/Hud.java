package io.github.savamiso2.bowheist.hud;

import io.github.savamiso2.bowheist.game.Arrow;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;

import java.util.List;

/**
 * 画面のHUDを1行の文字として組む。上はボスバーの名前、下はアクションバー。
 * 見た目はバニラの部品（手持ち枠・ハート・ボスバー・アイテム）と、傾いた黒い板、太い数字。絵は tools/hud_art.py が作る。
 * ここは値を受け取って並べるだけで、試合の状態は持たない。x はすべて画面の真ん中から。
 */
public final class Hud {
    private Hud() {}

    private static final Key FONT = Key.key("bowheist", "ingame"), NOTE = Key.key("bowheist", "note");

    /** 色の番号（text.vsh の tint）。 */
    public static final int WHITE = 0, GOLD = 1, ALERT = 2, OPEN = 3, WAIT = 4, DIM = 5;
    private static final int BLACK_PLATE = 9, ALARM_PLATE = 10;

    /** 自分の搬入口への向き。turn は 0〜1（0 が正面、時計回り）。 */
    public record Pointer(double turn, int distance, boolean open) {}

    /** 上のHUD。round は 0 から。moveLeft（搬入口が移るまでの割合）が負なら試合前後。 */
    public record Top(int red, int blue, int seconds, int round, int rounds, double moveLeft, int moveSeconds, boolean moveSoon, boolean open, Pointer pointer) {}

    public record Ammo(Arrow type, int count, boolean selected) {}

    /** 運んでいる物。have / need は掴んでいる人数と、持ち上がる人数。value が負なら頭。 */
    public record Carry(int value, double condition, int have, int need) {}

    /** 下のHUD。hearts はハート半分の数（0〜20）。reload が負ならリロードしていない。 */
    public record Low(int hearts, int arrows, double reload, boolean normalSelected, List<Ammo> special,
                      int shards, int maxShards, int shardValue, Carry carry) {}

    /** 板に乗せて出す短いお知らせ。 */
    public record Notice(String text, int color) {}

    // ------------------------------------------------------------ 並べる道具

    /** 左右同じ幅で閉じるので、中央揃えの行でも位置がずれない。 */
    private static final class Line {
        private static final int HALF = 230;
        private final TextComponent.Builder b = Component.text();
        private int cur = -HALF;

        private void add(int x, char c, Key font, TextColor color, int width) {
            if (x != cur) b.append(Glyph.shift(x - cur));
            b.append(Component.text(String.valueOf(c), color).font(font).shadowColor(ShadowColor.none()));
            cur = x + width;
        }

        void glyph(int x, String set, int i, int tint) {
            char c = set.charAt(i);
            add(x, c, FONT, TextColor.color(253, 0, tint), HudGlyphs.ADV[c - 0xE000]);
        }

        void glyph(int x, String set) {
            glyph(x, set, 0, WHITE);
        }

        /** 太い数字。gap は隣との間（縁つきの字は -1 で縁を重ねる）。 */
        void digits(int x, String set, String text, int gap, int tint) {
            for (char c : text.toCharArray()) {
                int i = HudGlyphs.ORDER.indexOf(c);
                glyph(x, set, i, tint);
                x += adv(set, i) + gap;
            }
        }

        void right(int x, String set, String text, int tint) {
            digits(x - width(set, text, 1), set, text, 1, tint);
        }

        /** ゲージ。幅 1・2・4…64 の絵をつなぐ。 */
        void bar(int x, String set, int px, int tint) {
            for (int bit = 6; bit >= 0; bit--) {
                for (; px >= 1 << bit; px -= 1 << bit, x += 1 << bit) glyph(x, set, bit, tint);
            }
        }

        private void note(int x, int dy, String set, int i, int tint) {
            char c = set.charAt(i);
            add(x, c, NOTE, TextColor.color(254, (dy + 40) * 4, tint), NoteGlyphs.ADV[c - 0xE000]);
        }

        /** 板に乗せた文を真ん中に。dy は板の上端の高さ（画面の下から65pxが 0、下が正）。 */
        void note(String text, int dy, int tint, boolean alarm) {
            String plate = NoteGlyphs.PLATE;
            int color = alarm ? ALARM_PLATE : BLACK_PLATE, w = noteWidth(text), x = -w / 2 - 4, left = w + 6;
            note(x - 3, dy, plate, 0, color);
            int at = x;
            for (int bit = 4; bit >= 0; bit--) for (; left >= 1 << bit; left -= 1 << bit, at += 1 << bit) note(at, dy, plate, 2 + bit, color);
            note(at, dy, plate, 1, color);
            at = x + 4;
            for (char c : text.toCharArray()) {
                int j = NoteGlyphs.JP_ORDER.indexOf(c);
                if (j >= 0) note(at, dy, NoteGlyphs.JP, j, tint);
                else if (c != ' ') note(at, dy, NoteGlyphs.ASCII, ascii(c), tint);
                at += noteAdv(c);
            }
        }

        Component done() {
            b.append(Glyph.shift(HALF - cur));
            return b.build();
        }
    }

    /** 絵の幅。 */
    private static int adv(String set, int i) {
        return HudGlyphs.ADV[set.charAt(i) - 0xE000] - 1;
    }

    private static int width(String set, String text, int gap) {
        int w = -gap;
        for (char c : text.toCharArray()) w += adv(set, HudGlyphs.ORDER.indexOf(c)) + gap;
        return w;
    }

    private static int ascii(char c) {
        int i = NoteGlyphs.ASCII_ORDER.indexOf(c);
        return i < 0 ? NoteGlyphs.ASCII_ORDER.indexOf('?') : i;
    }

    private static int noteAdv(char c) {
        if (c == ' ') return 4;
        return NoteGlyphs.JP_ORDER.indexOf(c) >= 0 ? 9 : NoteGlyphs.ADV[NoteGlyphs.ASCII.charAt(ascii(c)) - 0xE000] - 1;
    }

    private static int noteWidth(String text) {
        int w = 0;
        for (char c : text.toCharArray()) w += noteAdv(c);
        return w;
    }

    private static int part(double amount, int max) {
        return (int) Math.round(Math.max(0, Math.min(1, amount)) * max);
    }

    private static String clock(int s) {
        s = Math.max(0, s);
        return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
    }

    /** hud_art.py の ITEMS の並び。 */
    private static int item(Arrow a) {
        return switch (a) {
            case NORMAL -> 0;
            case CUT -> 1;
            case IMPACT -> 2;
            case PIN -> 3;
            case PULL -> 4;
            case SMOKE -> 5;
        };
    }

    private static final int NUGGET = 6;
    /** 板つきの文の高さ: ハートのすぐ上、運んでいる物の値段の上、いちばん下。 */
    private static final int ABOVE = 13, OVER_PRICE = -6, BOTTOM = 23;

    // ------------------------------------------------------------ 上

    public static Component top(Top t) {
        Line l = new Line();
        l.glyph(-99, HudGlyphs.SCORE, 0, WHITE);
        l.glyph(27, HudGlyphs.SCORE, 1, WHITE);
        l.glyph(-31, HudGlyphs.CLOCK);
        l.right(-36, HudGlyphs.NUM_SCORE, Glyph.money(t.red), WHITE);
        l.digits(36, HudGlyphs.NUM_SCORE, Glyph.money(t.blue), 1, WHITE);
        String c = clock(t.seconds);
        l.digits(-width(HudGlyphs.NUM_CLOCK, c, 1) / 2, HudGlyphs.NUM_CLOCK, c, 1, t.seconds <= 30 ? ALERT : WHITE);
        // 得点の押し合い。どちらも 0 なら半分ずつ
        int sum = t.red + t.blue, red = sum == 0 ? 91 : (int) Math.round(182.0 * t.red / sum);
        l.glyph(-91, HudGlyphs.PUSH);
        if (red > 1) {
            l.glyph(-91, HudGlyphs.PUSH_RED, 7, WHITE);
            l.bar(-89, HudGlyphs.PUSH_RED, Math.min(red, 180) - 2, WHITE);
            if (red > 180) l.glyph(89, HudGlyphs.PUSH_RED, 8, WHITE);
        }
        for (int i = 0; i < t.rounds; i++) l.glyph(-(t.rounds * 12 - 2) / 2 + i * 12, HudGlyphs.ROUND, i < t.round ? 1 : i == t.round ? 2 : 0, WHITE);
        if (t.moveLeft < 0 && t.pointer == null) return l.done();
        // 搬入口: 矢印、距離、動くまでの残り
        int tint = t.open ? t.moveSoon ? ALERT : GOLD : WAIT;
        l.glyph(-47, HudGlyphs.GATE);
        if (t.pointer != null) {
            String m = String.valueOf(Math.min(999, t.pointer.distance));
            l.glyph(-42, HudGlyphs.NEEDLE, (int) Math.round(t.pointer.turn * 16) & 15, t.pointer.open ? GOLD : WAIT);
            l.digits(-21, HudGlyphs.NUM_GATE, m, 1, t.pointer.open ? WHITE : WAIT);
            l.glyph(-19 + width(HudGlyphs.NUM_GATE, m, 1), HudGlyphs.UNIT, 0, WAIT);
        }
        if (t.moveLeft >= 0) {
            l.right(40, HudGlyphs.NUM_GATE, clock(t.moveSeconds), t.moveSoon && t.open ? ALERT : WAIT);
            l.bar(-46, HudGlyphs.GATE_LINE, part(t.moveLeft, 90), tint);
        }
        return l.done();
    }

    // ------------------------------------------------------------ 下

    public static Component low(Low s, Notice notice) {
        Line l = new Line();
        hearts(l, s.carry == null ? HudGlyphs.HEARTS : HudGlyphs.HEARTS_CARRY, s.hearts);
        if (s.carry != null) carry(l, s.carry);
        else quiver(l, s);
        notice(l, notice, s.carry == null ? ABOVE : OVER_PRICE);
        return l.done();
    }

    private static void notice(Line l, Notice n, int dy) {
        if (n != null) l.note(n.text, dy, n.color == ALERT ? WHITE : n.color, n.color == ALERT);
    }

    private static void hearts(Line l, String set, int half) {
        for (int i = 0; i < 10; i++) {
            l.glyph(-40 + i * 8, set, 0, WHITE);
            if (half > i * 2) l.glyph(-40 + i * 8, set, half > i * 2 + 1 ? 1 : 2, WHITE);
        }
    }

    private static void carry(Line l, Carry c) {
        if (c.value >= 0) {
            String m = Glyph.money(c.value);
            int w = width(HudGlyphs.PRICE, m, -1), x = -(w + 14) / 2;
            l.glyph(x - 4, HudGlyphs.NUGGET);
            l.digits(x + 14, HudGlyphs.PRICE, m, -1, WHITE);
        } else l.glyph(-9, HudGlyphs.HEAD);
        int n = Math.min(5, Math.max(c.have, c.need));
        if (n > 1) for (int i = 0; i < n; i++) l.glyph(50 + i * 6, HudGlyphs.PERSON, i < c.have ? 0 : 1, i < c.have && c.have < c.need ? ALERT : WHITE);
        l.glyph(-45, HudGlyphs.WEAR);
        l.bar(-44, HudGlyphs.WEAR_FILL, part(c.condition, 88), c.condition < 0.35 ? ALERT : GOLD);
    }

    private static void quiver(Line l, Low s) {
        l.glyph(-31, HudGlyphs.SLOTS);
        slot(l, 0, 0, s.arrows, s.normalSelected);
        if (s.reload >= 0) l.glyph(-28, HudGlyphs.RELOAD, 15 - Math.min(15, (int) (s.reload * 16)), WHITE);
        int i = 1;
        for (Ammo a : s.special) if (i < 3) slot(l, i++, item(a.type), a.count, a.selected);
        // 拾った欠片の合計
        l.glyph(42, HudGlyphs.SIDE_SLOT);
        l.glyph(45, HudGlyphs.ITEMS, NUGGET, s.shards > 0 ? WHITE : DIM);
        if (s.shards > 0) count(l, 63, s.shardValue, s.shards >= s.maxShards ? ALERT : GOLD);
    }

    private static void slot(Line l, int i, int item, int count, boolean selected) {
        int x = -31 + i * 20;
        if (selected) l.glyph(x - 1, HudGlyphs.CHOSEN);
        l.glyph(x + 3, HudGlyphs.ITEMS, item, count > 0 ? WHITE : DIM);
        count(l, x + 20, count, count > 0 ? WHITE : ALERT);
    }

    /** バニラの個数と同じ場所の小さい数字。 */
    private static void count(Line l, int right, int n, int tint) {
        String t = String.valueOf(n);
        for (int i = t.length() - 1; i >= 0; i--) {
            int d = t.charAt(i) - '0';
            right -= adv(HudGlyphs.COUNT, d) - 1;
            l.glyph(right, HudGlyphs.COUNT, d, tint);
        }
    }

    /** スニークで頭になっている間。 */
    public static Component tucked(int hearts, Notice notice) {
        Line l = new Line();
        hearts(l, HudGlyphs.HEARTS, hearts);
        notice(l, notice, ABOVE);
        return l.done();
    }

    /** 倒れている間。hits は頭の残り耐久（0 なら壊された）。left は搬入口が移るまでの残り。 */
    public static Component down(int hits, int maxHits, double left, int seconds, Notice notice) {
        Line l = new Line();
        l.glyph(-47, HudGlyphs.DOWN);
        l.glyph(-38, HudGlyphs.SKULL, 0, hits > 0 ? WHITE : DIM);
        for (int i = 0; i < Math.min(3, maxHits); i++) l.glyph(-24 + i * 8, HudGlyphs.LIVES, i < hits ? 0 : 1, i < hits ? GOLD : WHITE);
        l.right(40, HudGlyphs.NUM_DOWN, clock(seconds), WHITE);
        l.bar(-46, HudGlyphs.DOWN_LINE, part(left, 90), ALERT);
        notice(l, notice != null ? notice : new Notice(hits > 0 ? "味方が頭を搬入口へ運ぶか、時間が来ると復活" : "頭が壊された。時間が来ると復活", WHITE), ABOVE);
        return l.done();
    }

    /** 画面のいちばん下の1行（観戦中など）。 */
    public static Component plain(String text, int color) {
        Line l = new Line();
        l.note(text, BOTTOM, color, false);
        return l.done();
    }
}

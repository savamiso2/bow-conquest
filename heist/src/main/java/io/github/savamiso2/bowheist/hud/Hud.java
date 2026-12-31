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
 * 絵は heist/hud/ と tools/hud_art.py のフォント、縁の光とゲージの縞は tools/shaders/text.* が描く。
 * ここは値を受け取って並べるだけで、試合の状態は持たない。
 */
public final class Hud {
    private Hud() {}

    private static final Key FONT = Key.key("bowheist", "ingame");

    /** 色の番号（text.vsh の tint）。 */
    public static final int WHITE = 0, GOLD = 1, ALERT = 2, OPEN = 3, WAIT = 4, DIM = 5;

    /** 自分の搬入口への向き。turn は 0〜1（0 が正面、時計回り）。 */
    public record Pointer(double turn, int distance, boolean open) {}

    /** 上のHUD。round は 0 から。moveLeft（搬入口が移るまでの割合）が負なら試合前後。boost は値段が上がっているチーム（-1 赤、1 青、0 なし）。glint は縁の光の位置（0 なら光らない）。 */
    public record Top(int red, int blue, int seconds, int round, int rounds, double moveLeft, int moveSeconds, boolean moveSoon, boolean open, Pointer pointer, int boost, double glint) {}

    public record Ammo(Arrow type, int count, boolean selected) {}

    /** 運んでいる物。have / need は掴んでいる人数と、持ち上がる人数。value が負なら頭。 */
    public record Carry(int value, double condition, int have, int need) {}

    /** 下のHUD。reload が負ならリロードしていない。named は今切り替えた矢（なければ null）。 */
    public record Low(int arrows, int mag, double reload, boolean normalSelected, List<Ammo> special,
                      int shards, int maxShards, int shardValue, Carry carry, Arrow named, double glint) {}

    // ------------------------------------------------------------ 並べる道具

    /** 左端（画面中央から -half）からの位置で置く。左右同じ幅で閉じるので、中央揃えの行でも位置がずれない。 */
    private static final class Line {
        private static final int HALF = 230;
        private final TextComponent.Builder b = Component.text();
        private final int left, flow;
        private int cur = -HALF;

        /** origin は絵の左端（中央から）。 */
        Line(int origin, double glint) {
            left = origin;
            flow = (int) Math.round(Math.max(0, Math.min(1, glint)) * 255);
        }

        private void add(int x, Component c, int width) {
            if (x != cur) b.append(Glyph.shift(x - cur));
            b.append(c);
            cur = x + width;
        }

        void glyph(int x, String set, int i, int tint) {
            char c = set.charAt(i);
            add(left + x, Component.text(String.valueOf(c), TextColor.color(253, flow, tint)).font(FONT).shadowColor(ShadowColor.none()), HudGlyphs.ADV[c - HudGlyphs.BASE]);
        }

        /** 数字。gap は隣との間（太い縁の字は -1 で縁を重ねる）。 */
        void digits(int x, String set, String order, String text, int gap, int tint) {
            for (char c : text.toCharArray()) {
                int i = order.indexOf(c);
                glyph(x, set, i, tint);
                x += adv(set, i) + gap;
            }
        }

        /** ゲージ。幅 1・2・4…32 の絵をつなぐ。 */
        void bar(int x, String set, double amount, int max, int tint) {
            int px = (int) Math.round(Math.max(0, Math.min(1, amount)) * max);
            for (int bit = 5; bit >= 0; bit--) {
                for (; px >= 1 << bit; px -= 1 << bit, x += 1 << bit) glyph(x, set, bit, tint);
            }
        }

        Component done() {
            b.append(Glyph.shift(HALF - cur));
            return b.build();
        }
    }

    /** 絵の幅。 */
    private static int adv(String set, int i) {
        return HudGlyphs.ADV[set.charAt(i) - HudGlyphs.BASE] - 1;
    }

    private static int width(String set, String order, String text, int gap) {
        int w = -gap;
        for (char c : text.toCharArray()) w += adv(set, order.indexOf(c)) + gap;
        return w;
    }

    private static String clock(int s) {
        s = Math.max(0, s);
        return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
    }

    /** arrows.png の並び。 */
    private static int shaft(Arrow a) {
        return switch (a) {
            case NORMAL -> 0;
            case CUT -> 1;
            case IMPACT -> 2;
            case PIN -> 3;
            case PULL -> 4;
            case SMOKE -> 5;
        };
    }

    /** 矢羽と同じ色。 */
    private static TextColor color(Arrow a) {
        return TextColor.color(switch (a) {
            case NORMAL -> 0xFFFFFF;
            case CUT -> 0xFF6B60;
            case IMPACT -> 0xFFA63C;
            case PIN -> 0x7CC4FF;
            case PULL -> 0x6FE08A;
            case SMOKE -> 0xC9C9D6;
        });
    }

    private static final int EMPTY = 6;
    // ------------------------------------------------------------ 上

    public static Component top(Top t) {
        Line l = new Line(-105, t.glint);
        l.glyph(0, HudGlyphs.TOP, 0, WHITE);
        l.glyph(12, HudGlyphs.TOP_COIN, 0, WHITE);
        l.glyph(187, HudGlyphs.TOP_COIN, 0, WHITE);
        if (t.red != t.blue) l.glyph(t.red > t.blue ? 44 : 159, HudGlyphs.LEAD, 0, WHITE);
        String a = Glyph.money(t.red), b = Glyph.money(t.blue);
        l.digits(69 - width(HudGlyphs.NUM_MONEY, HudGlyphs.ORDER, a, -1), HudGlyphs.NUM_MONEY, HudGlyphs.ORDER, a, -1, WHITE);
        l.digits(184 - width(HudGlyphs.NUM_MONEY, HudGlyphs.ORDER, b, -1), HudGlyphs.NUM_MONEY, HudGlyphs.ORDER, b, -1, WHITE);
        for (int i = 0; i < t.rounds; i++) l.glyph(105 - (t.rounds * 7 - 2) / 2 + i * 7, HudGlyphs.PIPS, i < t.round ? 0 : i == t.round ? 1 : 2, WHITE);
        String c = clock(t.seconds);
        l.digits(105 - width(HudGlyphs.NUM_CLOCK, HudGlyphs.CLOCK_ORDER, c, -1) / 2, HudGlyphs.NUM_CLOCK, HudGlyphs.CLOCK_ORDER, c, -1, t.seconds <= 30 ? ALERT : WHITE);
        if (t.moveLeft >= 0) {
            int tint = t.moveSoon && t.open ? ALERT : t.open ? OPEN : WAIT;
            l.glyph(79, HudGlyphs.GATE, 0, tint);
            l.bar(88, HudGlyphs.GATE_FILL, t.moveLeft, 20, tint);
            l.digits(112, HudGlyphs.NUM_GATE, HudGlyphs.CLOCK_ORDER, clock(t.moveSeconds), 1, tint);
        }
        if (t.pointer != null) { // 搬入口の向きと距離。枠の真下に下げた札
            int x = 74, tint = t.pointer.open ? OPEN : WAIT;
            l.glyph(x, HudGlyphs.TAG, 0, WHITE);
            l.glyph(x + 7, HudGlyphs.COMPASS, (int) Math.round(t.pointer.turn * 16) & 15, tint);
            String m = Math.min(999, t.pointer.distance) + "m";
            l.digits(x + 54 - width(HudGlyphs.NUM_TAG, HudGlyphs.ORDER, m, -1), HudGlyphs.NUM_TAG, HudGlyphs.ORDER, m, -1, t.pointer.open ? WHITE : WAIT);
        }
        if (t.boost != 0) { // 前のラウンドで負けた側の得点の下に、倍率の札
            int x = t.boost < 0 ? 33 : 140;
            l.glyph(x, HudGlyphs.TAG, 1, WHITE);
            String m = "x" + io.github.savamiso2.bowheist.game.Match.BOOST;
            l.digits(x + 19 - width(HudGlyphs.NUM_TAG, HudGlyphs.ORDER, m, -1) / 2, HudGlyphs.NUM_TAG, HudGlyphs.ORDER, m, -1, GOLD);
        }
        return l.done();
    }

    // ------------------------------------------------------------ 下

    private static void low(Line l, int right, String text, int tint) {
        l.digits(right - width(HudGlyphs.NUM_LOW, HudGlyphs.ORDER, text, -1), HudGlyphs.NUM_LOW, HudGlyphs.ORDER, text, -1, tint);
    }

    public static Component low(Low s) {
        Line l = new Line(-91, s.glint);
        if (s.carry != null) carry(l, s.carry);
        else {
            quiver(l, s);
            // 切り替えた矢の名前。普通のアクションバーの文字のまま、真ん中に出す（全角は1字 9px）
            if (s.named != null) l.add(-s.named.name.length() * 9 / 2, Component.text(s.named.name, color(s.named)), s.named.name.length() * 9);
        }
        return l.done();
    }

    private static void carry(Line l, Carry c) {
        l.glyph(0, HudGlyphs.BAND_CARRY, 0, WHITE);
        if (c.value >= 0) {
            l.glyph(7, HudGlyphs.LOW_COIN, 0, WHITE);
            low(l, 60, Glyph.money(c.value), GOLD);
        } else l.glyph(29, HudGlyphs.SKULL, 0, WHITE);
        l.bar(69, HudGlyphs.FILL4, c.condition, 72, c.condition < 0.35 ? ALERT : OPEN);
        int n = Math.min(5, Math.max(c.have, c.need));
        for (int i = 0; i < n; i++) l.glyph(175 - n * 6 + i * 6, HudGlyphs.PERSON, i < c.have ? 0 : 1, i < c.have && c.have < c.need ? ALERT : WHITE);
    }

    private static void quiver(Line l, Low s) {
        l.glyph(0, HudGlyphs.BAND, 0, WHITE);
        // 普通の矢
        if (s.reload >= 0) l.bar(7, HudGlyphs.FILL7, s.reload, 54, GOLD);
        else {
            if (s.normalSelected) l.glyph(6, HudGlyphs.CHOSEN, 1, WHITE);
            for (int i = 0; i < s.mag; i++) l.glyph(34 - (s.mag * 8 - 3) / 2 + i * 8, HudGlyphs.ARROWS, i < s.arrows ? 0 : EMPTY, s.normalSelected ? WHITE : DIM);
        }
        // 特殊矢
        int x = 68;
        if (s.special.size() > 2) { // 練習場: 全種類を絵だけで並べる（減らないので本数は出さない）
            for (int i = 0; i < s.special.size(); i++) {
                Ammo a = s.special.get(i);
                if (a.selected) l.glyph(67 + i * 11, HudGlyphs.CHOSEN, 2, WHITE);
                l.glyph(70 + i * 11, HudGlyphs.ARROWS, shaft(a.type), WHITE);
            }
        } else for (Ammo a : s.special) {
            if (a.selected) l.glyph(x, HudGlyphs.CHOSEN, 0, WHITE);
            l.glyph(x + 3, HudGlyphs.ARROWS, a.count == 0 ? EMPTY : shaft(a.type), WHITE);
            low(l, x + 23, "x" + a.count, a.count == 0 ? ALERT : a.selected ? WHITE : DIM);
            x += 28;
        }
        // 拾った欠片の合計
        l.glyph(133, HudGlyphs.LOW_COIN, 0, s.shards > 0 ? WHITE : DIM);
        low(l, 172, String.valueOf(s.shardValue), s.shards >= s.maxShards ? ALERT : s.shards > 0 ? GOLD : DIM);
    }

    /** スニークで頭になっている間。hp は残り体力（0〜1）、hearts は体力の数字。 */
    public static Component tucked(double hp, int hearts, double glint) {
        Line l = new Line(-91, glint);
        l.glyph(0, HudGlyphs.BAND_DOWN, 0, WHITE);
        l.glyph(22, HudGlyphs.PERSON, 0, WHITE);
        l.bar(52, HudGlyphs.FILL7, hp, 82, hp <= 0.35 ? ALERT : OPEN);
        low(l, 174, String.valueOf(hearts), hp <= 0.35 ? ALERT : WHITE);
        return l.done();
    }

    /** 倒れている間。hits は頭の残り耐久（0 なら壊された）。left は搬入口が移るまでの残り。 */
    public static Component down(int hits, int maxHits, double left, int seconds, double glint) {
        Line l = new Line(-91, glint);
        l.glyph(0, HudGlyphs.BAND_DOWN, 0, WHITE);
        l.glyph(8, HudGlyphs.SKULL, 0, hits > 0 ? WHITE : DIM);
        for (int i = 0; i < Math.min(3, maxHits); i++) l.glyph(22 + i * 7, HudGlyphs.LIVES, i < hits ? 1 : 2, WHITE);
        l.bar(52, HudGlyphs.FILL7, left, 82, ALERT);
        low(l, 174, clock(seconds), WHITE);
        return l.done();
    }
}

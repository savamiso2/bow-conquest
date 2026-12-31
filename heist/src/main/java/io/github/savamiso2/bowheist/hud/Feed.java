package io.github.savamiso2.bowheist.hud;

import io.github.savamiso2.bowheist.game.Side;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 画面の右上のお知らせ（倒した・倒れた・復活・運び込んだ）。チャットの代わり。
 * 2本目のボスバーの名前として出し、右端へ寄せるのと出入りの動きは tools/shaders/text.vsh（色 251）が描く。
 * 文は搬入口が開いた・移ったの2つだけで、あとは絵と名前と数字。絵は tools/feed_art.py。
 */
public final class Feed {
    /** 1つを出しておく長さ（tick）。text.vsh の 100 と同じ。 */
    public static final int LIFE = 100;
    private static final int ROWS = 5, NAME = 12, EDGE = 4;
    private static final Key FONT = Key.key("bowheist", "feed");
    private static final int WHITE = 0, GOLD = 1, ALERT = 2, OPEN = 3, RED = 7, BLUE = 8;
    private static final int BOW = 0, SKULL = 1, HEART = 2, COIN = 3, GATE = 4, POSTER = 5;

    /** 部品: 字（icon が負）か絵。 */
    private record Part(String text, int icon, int tint) {}

    /** own は関わった人（その人の画面では板が明るくなる）。only なら、その人の画面にだけ出す。 */
    private record Entry(int tick, List<Part> parts, List<UUID> own, boolean only) {}

    private final List<Entry> entries = new ArrayList<>();

    private static int team(Side s) {
        return s == null ? WHITE : s == Side.RED ? RED : BLUE;
    }

    private static Part text(String s, int tint) {
        return new Part(s, -1, tint);
    }

    private static Part icon(int i, int tint) {
        return new Part("", i, tint);
    }

    private static Part name(String s, Side side) {
        return text(s.length() > NAME ? s.substring(0, NAME - 1) + "." : s, team(side));
    }

    private void add(int tick, List<UUID> own, Part... parts) {
        entries.add(new Entry(tick, List.of(parts), own, false));
    }

    public void kill(int tick, UUID by, String byName, Side bySide, UUID who, String name, Side side) {
        add(tick, List.of(by, who), name(byName, bySide), icon(BOW, WHITE), name(name, side));
    }

    public void down(int tick, UUID who, String name, Side side) {
        add(tick, List.of(who), icon(SKULL, WHITE), name(name, side));
    }

    public void headBroken(int tick, UUID who, String name, Side side) {
        add(tick, List.of(who), icon(SKULL, ALERT), name(name, side));
    }

    public void revived(int tick, UUID who, String name, Side side) {
        add(tick, List.of(who), icon(HEART, WHITE), name(name, side));
    }

    /** 運び込んだ。by は最後に触った人（いなければ null で、値段だけをチームの色で出す）。 */
    public void banked(int tick, UUID by, String byName, int value, Side side) {
        if (by == null) add(tick, List.of(), icon(COIN, WHITE), text(Glyph.money(value), team(side)));
        else add(tick, List.of(by), name(byName, side), icon(COIN, WHITE), text(Glyph.money(value), GOLD));
    }

    /** 賞金首の宝が決まった。 */
    public void wanted(int tick) {
        add(tick, List.of(), icon(POSTER, WHITE), text("WANTED", GOLD));
    }

    /** 賞金首の宝を運び込んで、相手の得点を奪った。 */
    public void stolen(int tick, UUID by, String byName, int value, Side side) {
        if (by == null) add(tick, List.of(), icon(POSTER, WHITE), text(Glyph.money(value), team(side)));
        else add(tick, List.of(by), name(byName, side), icon(POSTER, WHITE), text(Glyph.money(value), GOLD));
    }

    public void padsMoved(int tick, boolean first) {
        add(tick, List.of(), icon(GATE, WHITE), text(first ? FeedGlyphs.OPEN_TEXT : FeedGlyphs.MOVED_TEXT, OPEN));
    }

    /** ロビーでチームに入った。 */
    public void joined(int tick, UUID who, String name, Side side) {
        add(tick, List.of(who), name(name, side), text(side == Side.RED ? FeedGlyphs.RED_JOIN_TEXT : FeedGlyphs.BLUE_JOIN_TEXT, team(side)));
    }

    /** ランダムチームで決まったチーム。全員ぶん同時に出るので、本人にだけ見せる。 */
    public void assigned(int tick, UUID who, String name, Side side) {
        joined(tick, who, name, side);
        Entry e = entries.removeLast();
        entries.add(new Entry(e.tick, e.parts, e.own, true));
    }

    public void clear() {
        entries.clear();
    }

    /** viewer の画面に出す中身。clock はその人のワールドの時刻。同じお知らせの間は同じ物を返すので、送り直されない。 */
    public Component show(UUID viewer, int tick, long clock) {
        entries.removeIf(e -> tick - e.tick >= LIFE);
        Line l = new Line();
        List<Entry> seen = entries.stream().filter(e -> !e.only || e.own.contains(viewer)).toList();
        seen = seen.subList(Math.max(0, seen.size() - ROWS), seen.size());
        for (int i = 0; i < seen.size(); i++) {
            Entry e = seen.get(i);
            l.row(e, e.own.contains(viewer), (int) ((clock - (tick - e.tick)) % 24000 & 255), i);
        }
        return l.done();
    }

    private static final class Line {
        private static final int HALF = 230, RIGHT = -3;
        private final TextComponent.Builder b = Component.text();
        private int cur = -HALF, birth, row;

        private void glyph(int x, char c, int tint) {
            if (x != cur) b.append(Glyph.shift(x - cur));
            b.append(Component.text(String.valueOf(c), TextColor.color(251, birth, tint | row << 4)).font(FONT).shadowColor(ShadowColor.none()));
            cur = x + FeedGlyphs.ADV[c - 0xE000];
        }

        /** x は画面の真ん中から。シェーダーが画面の右端からに直す。 */
        void row(Entry e, boolean own, int birth, int row) {
            this.birth = birth;
            this.row = row;
            int inner = -4;
            for (Part p : e.parts) inner += width(p) + 4;
            String plate = own ? FeedGlyphs.OWN : FeedGlyphs.PLATE;
            int x = RIGHT - EDGE * 2 - inner - 4;
            glyph(x, plate.charAt(0), WHITE);
            int at = x + EDGE, left = inner + 4;
            for (int bit = 6; bit >= 0; bit--) for (; left >= 1 << bit; left -= 1 << bit, at += 1 << bit) glyph(at, plate.charAt(2 + bit), WHITE);
            glyph(at, plate.charAt(1), WHITE);
            at = x + EDGE + 2;
            for (Part p : e.parts) {
                if (p.icon >= 0) glyph(at, FeedGlyphs.ICON.charAt(p.icon), p.tint);
                else {
                    int u = at;
                    for (char c : p.text.toCharArray()) {
                        if (c != ' ') glyph(u, find(c), p.tint);
                        u += adv(c);
                    }
                }
                at += width(p) + 4;
            }
        }

        Component done() {
            if (cur == -HALF) return Component.empty();
            b.append(Glyph.shift(HALF - cur));
            return b.build();
        }
    }

    private static char find(char c) {
        int i = FeedGlyphs.ASCII_ORDER.indexOf(c);
        if (i >= 0) return FeedGlyphs.ASCII.charAt(i);
        i = FeedGlyphs.JP_ORDER.indexOf(c);
        return i >= 0 ? FeedGlyphs.JP.charAt(i) : FeedGlyphs.ASCII.charAt(FeedGlyphs.ASCII_ORDER.indexOf('?'));
    }

    private static int adv(char c) {
        if (c == ' ') return 4;
        return FeedGlyphs.JP_ORDER.indexOf(c) >= 0 ? 8 : FeedGlyphs.ADV[find(c) - 0xE000] - 1;
    }

    private static int width(Part p) {
        if (p.icon >= 0) return FeedGlyphs.ADV[FeedGlyphs.ICON.charAt(p.icon) - 0xE000] - 1;
        int w = 0;
        for (char c : p.text.toCharArray()) w += adv(c);
        return w;
    }
}

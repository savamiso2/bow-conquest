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
 * 画面の右上のお知らせ（倒した・運び込んだ・搬入口が移った など）。チャットの代わり。
 * 2本目のボスバーの名前として出し、右端へ寄せるのと出入りの動きは tools/shaders/text.vsh（色 251）が描く。
 * 絵と使える字は tools/feed_art.py。
 */
public final class Feed {
    /** 1つを出しておく長さ（tick）。text.vsh の 100 と同じ。 */
    public static final int LIFE = 100;
    private static final int ROWS = 5, NAME = 12, EDGE = 3;
    private static final Key FONT = Key.key("bowheist", "feed");
    private static final int WHITE = 0, GOLD = 1, ALERT = 2, OPEN = 3, RED = 7, BLUE = 8;
    private static final int BOW = 0, SKULL = 1, HEART = 2, COIN = 3, GATE = 4;

    /** 部品: 字（icon が負）か絵。 */
    private record Part(String text, int icon, int tint) {}

    /** own は関わった人（その人の画面では板に金の線が付く）。 */
    private record Entry(int tick, List<Part> parts, List<UUID> own) {
        /** 左の縁の色: 最初に名前が出るチーム。いなければ金。 */
        int edge() {
            for (Part p : parts) if (p.tint == RED || p.tint == BLUE) return p.tint + 4;
            return GOLD;
        }
    }

    private final List<Entry> entries = new ArrayList<>();

    private static int team(Side s) {
        return s == null ? WHITE : s == Side.RED ? RED : BLUE;
    }

    private static Part text(String s, int tint) {
        return new Part(s, -1, tint);
    }

    private static Part icon(int i) {
        return new Part("", i, WHITE);
    }

    private static Part name(String s, Side side) {
        return text(s.length() > NAME ? s.substring(0, NAME - 1) + "." : s, team(side));
    }

    private void add(int tick, List<UUID> own, Part... parts) {
        entries.add(new Entry(tick, List.of(parts), own));
        if (entries.size() > ROWS) entries.removeFirst();
    }

    public void kill(int tick, UUID by, String byName, Side bySide, UUID who, String name, Side side) {
        add(tick, List.of(by, who), name(byName, bySide), icon(BOW), name(name, side));
    }

    public void down(int tick, UUID who, String name, Side side) {
        add(tick, List.of(who), icon(SKULL), name(name, side), text(FeedGlyphs.DOWN_TEXT, WHITE));
    }

    public void headBroken(int tick, UUID who, String name, Side side) {
        add(tick, List.of(who), icon(SKULL), name(name, side), text(FeedGlyphs.BROKEN_TEXT, ALERT));
    }

    public void revived(int tick, UUID who, String name, Side side) {
        add(tick, List.of(who), icon(HEART), name(name, side), text(FeedGlyphs.REVIVED_TEXT, OPEN));
    }

    /** 運び込んだ。what は戦利品の名前、by は最後に触った人（いなければ null）。 */
    public void banked(int tick, UUID by, String what, int value, Side side) {
        add(tick, by == null ? List.of() : List.of(by), text(what, team(side)), icon(COIN), text(Glyph.money(value), GOLD));
    }

    public void shards(int tick, UUID by, int value, Side side) {
        banked(tick, by, FeedGlyphs.SHARDS_TEXT, value, side);
    }

    public void padsSoon(int tick) {
        add(tick, List.of(), icon(GATE), text(FeedGlyphs.SOON_TEXT, WHITE));
    }

    public void padsMoved(int tick, boolean first) {
        add(tick, List.of(), icon(GATE), text(first ? FeedGlyphs.OPEN_TEXT : FeedGlyphs.MOVED_TEXT, OPEN));
    }

    public void fresh(int tick) {
        add(tick, List.of(), icon(COIN), text(FeedGlyphs.FRESH_TEXT, GOLD));
    }

    public void roundEnd(int tick) {
        add(tick, List.of(), text(FeedGlyphs.END_TEXT, GOLD));
    }

    public void clear() {
        entries.clear();
    }

    /** viewer の画面に出す中身。clock はその人のワールドの時刻。同じお知らせの間は同じ物を返すので、送り直されない。 */
    public Component show(UUID viewer, int tick, long clock) {
        entries.removeIf(e -> tick - e.tick >= LIFE);
        Line l = new Line();
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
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
            int inner = 0;
            for (Part p : e.parts) inner += width(p) + 4;
            String plate = own ? FeedGlyphs.OWN : FeedGlyphs.PLATE;
            int x = RIGHT - EDGE * 2 - inner - 6;
            glyph(x, plate.charAt(0), WHITE);
            int at = x + EDGE, left = inner + 6;
            for (int bit = 5; bit >= 0; bit--) for (; left >= 1 << bit; left -= 1 << bit, at += 1 << bit) glyph(at, plate.charAt(2 + bit), WHITE);
            glyph(at, plate.charAt(1), WHITE);
            glyph(x, FeedGlyphs.EDGE.charAt(0), e.edge());
            at = x + EDGE + 6;
            for (Part p : e.parts) {
                if (p.icon >= 0) glyph(at, FeedGlyphs.ICON.charAt(p.icon), WHITE);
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
        if (p.icon >= 0) return 16;
        int w = 0;
        for (char c : p.text.toCharArray()) w += adv(c);
        return w;
    }
}

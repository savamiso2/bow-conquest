package io.github.savamiso2.bowheist.hud;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;

import java.util.List;

/**
 * 結果画面。上はボスバーの名前、下はアクションバーに出す。絵は tools/result_art.py のフォント。
 * 流れ: 合計が数え上がる → 勝った側の布が広がる → 戦利品の山が積み終わったら順位の板が下りる。
 */
public final class ResultHud {
    private ResultHud() {}

    private static final Key FONT = Key.key("bowheist", "result"), LOW = Key.key("bowheist", "result_low");
    private static final int WHITE = 0, GOLD = 1, DIM = 5, RED = 7, BLUE = 8;
    /** 合計を数え上げる長さと、布が広がりきるまで（tick）。 */
    public static final int COUNT = 50, REVEAL = COUNT + 10;
    private static final int ROWS = 5, CLOTH = 6;

    /** 順位の1行。red は赤チームか。 */
    public record Row(int place, String name, boolean red, int banked, int kills, int deaths, boolean own) {}

    /**
     * age は結果画面が始まってからの tick。rounds は各ラウンドを多く運んだ側（1 赤 / -1 青 / 0 引き分けか記録なし）。
     * board は順位の板が出てからの tick（負ならまだ出さない）。
     */
    public record Result(int red, int blue, List<Integer> rounds, int age, int board, List<Row> rows) {}

    private static final class Line {
        private static final int HALF = 230;
        private final TextComponent.Builder b = Component.text();
        private final Key font;
        private int cur = -HALF;

        Line(Key font) {
            this.font = font;
        }

        private void add(int x, char c, TextColor color) {
            if (x != cur) b.append(Glyph.shift(x - cur));
            b.append(Component.text(String.valueOf(c), color).font(font).shadowColor(ShadowColor.none()));
            cur = x + ResultGlyphs.ADV[c - 0xE000];
        }

        /** x は画面中央から。light は縁の光の位置（0〜1、0 なら光らない）。 */
        void glyph(int x, String set, int i, int tint, double light) {
            add(x, set.charAt(i), TextColor.color(253, (int) Math.round(Math.max(0, Math.min(1, light)) * 255), tint));
        }

        void glyph(int x, String set, int i, int tint) {
            glyph(x, set, i, tint, 0);
        }

        /** 決めた高さから dy だけ下へ（-40〜23）。 */
        void moved(int x, int dy, String set, int i, int tint) {
            add(x, set.charAt(i), TextColor.color(254, (dy + 40) * 4, tint));
        }

        /** 右端をそろえた数字。 */
        void digits(int right, String set, String text, int tint) {
            int x = right + 1;
            for (int i = text.length() - 1; i >= 0; i--) {
                int g = HudGlyphs.ORDER.indexOf(text.charAt(i));
                x -= width(set, g) - 1;
                glyph(x - 1, set, g, tint);
            }
        }

        /** 板の行の字。 */
        void ascii(int x, int dy, String text, int tint) {
            for (char c : text.toCharArray()) {
                int i = index(c);
                moved(x, dy, ResultGlyphs.ASCII, i, tint);
                x += width(ResultGlyphs.ASCII, i);
            }
        }

        Component done() {
            b.append(Glyph.shift(HALF - cur));
            return b.build();
        }
    }

    private static int width(String set, int i) {
        return ResultGlyphs.ADV[set.charAt(i) - 0xE000] - 1;
    }

    private static int index(char c) {
        int i = ResultGlyphs.ASCII_ORDER.indexOf(c);
        return i < 0 ? ResultGlyphs.ASCII_ORDER.indexOf('?') : i;
    }

    private static int width(String text) {
        int w = 0;
        for (char c : text.toCharArray()) w += width(ResultGlyphs.ASCII, index(c));
        return w;
    }

    public static Component top(Result r) {
        Line l = new Line(FONT);
        double t = Math.min(1, r.age / (double) COUNT), ease = 1 - Math.pow(1 - t, 3);
        score(l, r, ease);
        if (r.age >= COUNT) cloth(l, r);
        if (r.board >= 0) board(l, r);
        return l.done();
    }

    private static void score(Line l, Result r, double ease) {
        int x = -107, red = (int) Math.round(r.red * ease), blue = (int) Math.round(r.blue * ease);
        l.glyph(x, ResultGlyphs.SCORE, 0, WHITE, light(r.age, REVEAL + 10));
        l.glyph(x + 8, ResultGlyphs.COIN, 0, WHITE);
        l.glyph(x + 195, ResultGlyphs.COIN, 0, WHITE);
        l.digits(x + 86, ResultGlyphs.NUM, Glyph.money(red), WHITE);
        l.digits(x + 192, ResultGlyphs.NUM, Glyph.money(blue), WHITE);
        int n = r.rounds.size();
        for (int i = 0; i < n; i++) {
            if (r.age < 10 + i * 12) continue;
            int w = r.rounds.get(i);
            l.glyph(-(n * 10 - 3) / 2 + i * 10, ResultGlyphs.GEM, w > 0 ? 0 : w < 0 ? 1 : 2, WHITE);
        }
        // 取り分の棒。両端から伸びて、取り分の所で出会う
        int all = 200, sum = r.red + r.blue;
        int left = sum == 0 ? 0 : (int) Math.round(all * (r.red / (double) sum));
        share(l, x + 7, (int) Math.round(left * ease), 0, false);
        share(l, x + 207, (int) Math.round((sum == 0 ? 0 : all - left) * ease), 6, true);
    }

    private static void share(Line l, int x, int px, int from, boolean back) {
        for (int bit = 5; bit >= 0; bit--) {
            for (; px >= 1 << bit; px -= 1 << bit) {
                if (back) x -= 1 << bit;
                l.glyph(x, ResultGlyphs.SHARE, from + bit, WHITE);
                if (!back) x += 1 << bit;
            }
        }
    }

    /** 勝った側の布。まん中から左右へ広がり、広がりきると見出しと冠が乗って光が走る。 */
    private static void cloth(Line l, Result r) {
        int kind = r.red == r.blue ? 2 : r.red > r.blue ? 0 : 1;
        int n = Math.min(CLOTH, 1 + (r.age - COUNT) * CLOTH / (REVEAL - COUNT)), x = -n * 16;
        double sweep = light(r.age, REVEAL) * (n * 32 + 52) - 26; // 布の中での光の位置（px）
        l.glyph(x - 26, ResultGlyphs.RIBBON, kind * 3, WHITE, part(sweep, -26, 26));
        for (int i = 0; i < n; i++) l.glyph(x + i * 32, ResultGlyphs.RIBBON, kind * 3 + 1, WHITE, part(sweep, i * 32, 32));
        l.glyph(x + n * 32, ResultGlyphs.RIBBON, kind * 3 + 2, WHITE, part(sweep, n * 32, 26));
        if (r.age < REVEAL) return;
        if (kind < 2) l.glyph(-5, ResultGlyphs.CROWN, 0, WHITE);
        String text = kind == 2 ? "引き分け" : (kind == 0 ? "赤" : "青") + "チームの勝ち";
        int step = kind == 2 ? 22 : 19;
        for (int i = 0; i < text.length(); i++)
            l.glyph(-(text.length() * step) / 2 + 1 + i * step, ResultGlyphs.TITLE, ResultGlyphs.TITLE_ORDER.indexOf(text.charAt(i)), WHITE);
    }

    private static double part(double sweep, int from, int width) {
        double v = (sweep - from) / width;
        return v <= 0 || v >= 1 ? 0 : v;
    }

    /** 始まりの tick から1秒で走り、その後は5秒ごとにくり返す。 */
    private static double light(int age, int start) {
        int t = (age - start) % 100;
        return age < start || t >= 20 ? 0 : t / 20.0;
    }

    private static void board(Line l, Result r) {
        int x = -115;
        l.glyph(x, ResultGlyphs.BOARD, 0, WHITE);
        for (int i = 0; i < 6; i++) l.glyph(x + 19 + i * 32, ResultGlyphs.BOARD, 1, WHITE);
        l.glyph(x + 211, ResultGlyphs.BOARD, 2, WHITE);
        l.glyph(x + 135, ResultGlyphs.HEAD, 0, GOLD);
        l.glyph(x + 170, ResultGlyphs.HEAD, 1, WHITE);
        l.glyph(x + 197, ResultGlyphs.HEAD, 2, WHITE);
        int n = Math.min(ROWS, r.rows.size());
        for (int i = 0; i < n; i++) {
            if (r.board < 4 + (n - 1 - i) * 5) continue; // 下の順位から出す
            Row row = r.rows.get(i);
            int dy = (i - 2) * 11;
            if (row.own) {
                for (int k = 0; k < 6; k++) l.moved(x + 6 + k * 32, dy, ResultGlyphs.OWN, 0, WHITE);
                l.moved(x + 197, dy, ResultGlyphs.OWN, 1, WHITE);
            }
            if (row.place <= 3) l.moved(x + 9, dy, ResultGlyphs.MEDAL, row.place - 1, WHITE);
            else l.ascii(x + 10, dy, String.valueOf(row.place), DIM);
            l.ascii(x + 22, dy, row.name, row.red ? RED : BLUE);
            right(l, x + 167, dy, Glyph.money(row.banked), GOLD);
            right(l, x + 190, dy, String.valueOf(row.kills), WHITE);
            right(l, x + 217, dy, String.valueOf(row.deaths), WHITE);
        }
    }

    private static void right(Line l, int right, int dy, String text, int tint) {
        l.ascii(right - width(text), dy, text, tint);
    }

    /** 下の帯: 自分の順位・運び込んだ額・倒した数と倒れた数。 */
    public static Component low(Row own, int age) {
        Line l = new Line(LOW);
        int x = -91;
        l.glyph(x, ResultGlyphs.BAND, 0, WHITE, light(age, REVEAL + 20));
        l.digits(x + 25, ResultGlyphs.LOW_NUM, String.valueOf(own.place), own.place == 1 ? GOLD : WHITE);
        l.glyph(x + 28, ResultGlyphs.PLACE, 0, own.place == 1 ? GOLD : WHITE);
        l.glyph(x + 48, ResultGlyphs.LOW_COIN, 0, WHITE);
        l.digits(x + 109, ResultGlyphs.LOW_NUM, Glyph.money(own.banked), GOLD);
        l.glyph(x + 120, ResultGlyphs.ARROW, 0, WHITE);
        l.digits(x + 143, ResultGlyphs.LOW_NUM, String.valueOf(own.kills), WHITE);
        l.glyph(x + 149, ResultGlyphs.SKULL, 0, WHITE);
        l.digits(x + 174, ResultGlyphs.LOW_NUM, String.valueOf(own.deaths), WHITE);
        return l.done();
    }

    /** 戦利品の山の上に浮かべる金額（ディスプレイの字なので、重ねずに並べる）。 */
    public static Component pile(int value) {
        TextComponent.Builder b = Component.text().append(world(ResultGlyphs.PILE_COIN.charAt(0), NamedTextColor.WHITE)).append(Glyph.shift(2));
        for (char c : Glyph.money(value).toCharArray())
            b.append(world(ResultGlyphs.PILE_NUM.charAt(HudGlyphs.ORDER.indexOf(c)), TextColor.color(0xFFD75E))).append(Glyph.shift(-1));
        return b.build();
    }

    private static Component world(char c, TextColor color) {
        return Component.text(String.valueOf(c), color).font(LOW).shadowColor(ShadowColor.none());
    }
}

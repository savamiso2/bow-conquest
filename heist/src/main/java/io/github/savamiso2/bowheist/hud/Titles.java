package io.github.savamiso2.bowheist.hud;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.entity.Player;

import java.time.Duration;

/**
 * 画面の真ん中に出す見出し。バニラの字は使わず、絵（tools/title_art.py）をサブタイトルの行に出す。
 * 動き（飛びこむ・光る・消える）は文字のシェーダーが、出した時刻から描く。
 */
public final class Titles {
    private Titles() {}

    private static final Key FONT = Key.key("bowheist", "title");
    /** 動きの種類。text.vsh の titleMove と同じ番号。 */
    private static final int LETTERS = 0, SHOT = 1, BANNER = 2, FALL = 3, COUNT = 4, BROKEN = 5;

    /** ロゴ。矢が字を射抜く。 */
    public static void logo(Player p) {
        int birth = birth(p);
        TextComponent.Builder b = Component.text();
        int w = add(b, TitleGlyph.LOGO_ARROW, SHOT, birth);
        b.append(Glyph.shift(-w));
        add(b, TitleGlyph.LOGO, LETTERS, birth);
        send(p, b.build(), 100);
        Sfx.to(p, "throw", 0.7, 1);
        Sfx.to(p, "bank", 0.7, 1);
    }

    /** ラウンドの始まり（0〜2）。 */
    public static void round(Player p, int round) {
        one(p, TitleGlyph.valueOf("ROUND" + (round + 1)), BANNER, 56);
    }

    /** 倒れた。 */
    public static void down(Player p) {
        one(p, TitleGlyph.DOWN, FALL, 56);
    }

    /** 頭を壊された。 */
    public static void broken(Player p) {
        one(p, TitleGlyph.BROKEN, BROKEN, 56);
    }

    /** 始まるまでの 5〜1。 */
    public static void count(Player p, int seconds) {
        one(p, TitleGlyph.valueOf("COUNT" + seconds), COUNT, 19);
    }

    private static void one(Player p, TitleGlyph g, int kind, int ticks) {
        TextComponent.Builder b = Component.text();
        add(b, g, kind, birth(p));
        send(p, b.build(), ticks);
    }

    private static int birth(Player p) {
        return (int) (p.getWorld().getGameTime() % 24000 & 255);
    }

    /** 絵を足し、その幅を返す。送り幅は絵の幅 + 1 なので、1px 戻して継ぎ目をなくす。 */
    private static int add(TextComponent.Builder b, TitleGlyph g, int kind, int birth) {
        for (int i = 0; i < g.parts; i++) {
            b.append(Component.text(String.valueOf((char) (g.first + i)), TextColor.color(252, birth, kind | i << 4 | g.parts - 1 << 5)).font(FONT).shadowColor(ShadowColor.none()));
            b.append(Glyph.shift(-1));
        }
        return g.parts * g.width;
    }

    private static void send(Player p, Component art, int ticks) {
        p.showTitle(Title.title(Component.empty(), art, Title.Times.times(Duration.ZERO, Duration.ofMillis((ticks + 1) * 50L), Duration.ZERO)));
    }
}

package io.github.savamiso2.bowheist.hud;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 画面の真ん中に出す見出し。バニラの字は使わず、絵（heist/hud/title/）をサブタイトルの行に出す。
 * 動き（飛びこむ・光る・消える）は文字のシェーダーが、出した時刻から描く。
 */
public final class Titles {
    private Titles() {}

    private static final Key FONT = Key.key("bowheist", "title");
    /** 動きの種類。text.vsh の titleMove、text.fsh の titleArt と同じ番号。 */
    private static final int LOGO = 0, ROUND = 1, COUNT = 2, LAST_COUNT = 3, EVENT = 4;
    /** その人に最後に出した見出しの番号。次の見出しが出たら、前のコマ送りはやめる。 */
    private static final Map<UUID, Integer> LAST = new HashMap<>();
    private static int serial;

    /** 1コマ。from は出し始めてからの tick。 */
    private record Frame(int from, TitleGlyph art) {}

    private static final Frame[] LOGO_FRAMES = {
            new Frame(0, TitleGlyph.LOGO_DARK), new Frame(4, TitleGlyph.LOGO_PEEK), new Frame(6, TitleGlyph.LOGO_LEFT), new Frame(10, TitleGlyph.LOGO_BLINK),
            new Frame(12, TitleGlyph.LOGO_MAIN), new Frame(27, TitleGlyph.LOGO_STEAL1), new Frame(28, TitleGlyph.LOGO_STEAL2), new Frame(29, TitleGlyph.LOGO_STEAL3),
            new Frame(30, TitleGlyph.LOGO_STEAL4), new Frame(31, TitleGlyph.LOGO_GRIN), new Frame(40, TitleGlyph.LOGO_GONE)};

    /** ロゴ。「コ」の暗がりの泥棒が目を開け、宝石を盗んで消える。 */
    public static void logo(Player p) {
        play(p, LOGO, 50, LOGO_FRAMES);
        later(p, 27, () -> Sfx.to(p, "coins", 0.8, 1));
    }

    /** ラウンドの始まり（0〜2）。 */
    public static void round(Player p, int round) {
        String n = "ROUND" + (round + 1);
        play(p, ROUND, 58, new Frame(0, TitleGlyph.valueOf(n + "_DARK")), new Frame(6, TitleGlyph.valueOf(n + "_LEFT")),
                new Frame(12, TitleGlyph.valueOf(n + "_BLINK")), new Frame(14, TitleGlyph.valueOf(n + "_MAIN")));
    }

    /** 特殊イベントの始まり。 */
    public static void event(Player p, io.github.savamiso2.bowheist.game.GameEvent e) {
        play(p, EVENT, 44, new Frame(0, TitleGlyph.valueOf("EVENT_" + e.name())));
    }

    /** 始まるまでの 5〜1。 */
    public static void count(Player p, int seconds) {
        if (seconds >= 1 && seconds <= 5) play(p, COUNT, 19, new Frame(0, TitleGlyph.valueOf("COUNT" + seconds)));
    }

    /** ラウンドが終わるまでの 5〜1。戦っている最中なので小さく、照準にかからない所に出す。 */
    public static void lastCount(Player p, int seconds) {
        if (seconds >= 1 && seconds <= 5) play(p, LAST_COUNT, 19, new Frame(0, TitleGlyph.valueOf("COUNT" + seconds)));
    }

    /** コマを順に出す。出た時刻はどのコマも同じなので、シェーダーの動きは途切れない。 */
    private static void play(Player p, int kind, int ticks, Frame... frames) {
        int birth = birth(p);
        LAST.put(p.getUniqueId(), ++serial);
        for (Frame f : frames) {
            if (f.from == 0) send(p, art(f.art, kind, birth), ticks);
            else later(p, f.from, () -> send(p, art(f.art, kind, birth), ticks - f.from));
        }
        int mine = serial;
        later(p, ticks, () -> LAST.remove(p.getUniqueId(), mine));
    }

    private static void later(Player p, int ticks, Runnable what) {
        int mine = LAST.get(p.getUniqueId());
        Bukkit.getScheduler().runTaskLater(JavaPlugin.getProvidingPlugin(Titles.class), () -> {
            if (LAST.getOrDefault(p.getUniqueId(), 0) == mine && p.isOnline()) what.run();
        }, ticks);
    }

    /** 出ている見出しをやめる（別の場面に移った時）。 */
    public static void clear(Player p) {
        if (LAST.remove(p.getUniqueId()) != null) p.clearTitle();
    }

    private static int birth(Player p) {
        return (int) (p.getWorld().getGameTime() % 24000 & 255);
    }

    /** 送り幅は絵の幅 + 1 なので、1px 戻して継ぎ目をなくす。 */
    private static Component art(TitleGlyph g, int kind, int birth) {
        TextComponent.Builder b = Component.text();
        for (int i = 0; i < g.parts; i++) {
            b.append(Component.text(String.valueOf((char) (g.first + i)), TextColor.color(252, birth, kind | i << 4 | g.parts - 1 << 5)).font(FONT).shadowColor(ShadowColor.none()));
            b.append(Glyph.shift(-1));
        }
        return b.build();
    }

    private static void send(Player p, Component art, int ticks) {
        p.showTitle(Title.title(Component.empty(), art, Title.Times.times(Duration.ZERO, Duration.ofMillis((ticks + 1) * 50L), Duration.ZERO)));
    }
}

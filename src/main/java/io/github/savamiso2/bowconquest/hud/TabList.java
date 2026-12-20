package io.github.savamiso2.bowconquest.hud;

import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.game.CapturePoint;
import io.github.savamiso2.bowconquest.game.GameManager;
import io.github.savamiso2.bowconquest.game.GamePlayer;
import io.github.savamiso2.bowconquest.game.Team;
import io.github.savamiso2.bowconquest.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Tabを押したときのスコアボード（OWの試合中スコア画面ふう）。
 * 上: 試合名・点数・残り時間・拠点、列見出し。各行: チーム色の帯・キャラカード・名前・K/A/D・与ダメ・復活までの秒数。
 * 下: 自分の成績。行はすべて同じ幅 ROW_W にそろえるので、列見出しと縦の位置が合う。
 * リソースパックがあるときだけ使う（空白フォントとグリフが要る）。
 */
public final class TabList {
    // 行の中の位置（px）。右寄せの列は右端の位置。
    private static final int X_CARD = 4;
    private static final int X_NAME = 15;
    private static final int NAME_W = 80;
    private static final int R_K = X_NAME + NAME_W + 22;
    private static final int R_A = R_K + 22;
    private static final int R_D = R_A + 22;
    private static final int R_DMG = R_D + 34;
    private static final int R_RESP = R_DMG + 20;
    private static final int ROW_W = R_RESP + 3;
    /** バニラのTabは行の左に顔(8px+1)、右に回線アイコン(13px)の場所を取る。見出しをそれに合わせる。 */
    private static final int HEAD_W = 9;
    private static final int PING_W = 13;

    private static final TextColor GRAY = TextColor.color(0x9A93A6);
    private static final TextColor DIM = TextColor.color(0x5E5868);
    private static final TextColor PAPER = TextColor.color(0xFFE8C8);
    private static final TextColor GOLD = TextColor.color(0xF5C542);

    private final BowConquestPlugin plugin;
    private final Map<UUID, Component> lastName = new HashMap<>();
    private final Map<UUID, Integer> lastOrder = new HashMap<>();

    public TabList(BowConquestPlugin plugin) {
        this.plugin = plugin;
    }

    private boolean enabled() {
        return plugin.settings().modelsEnabled;
    }

    /** HUDの更新と一緒に呼ぶ（0.5〜1秒ごと）。 */
    public void update(GameManager game) {
        if (!enabled()) return;
        int now = game.tick();
        // 並び: 赤チーム → 青チーム → 観戦。チーム内は撃破の多い順。
        List<GamePlayer> red = sorted(game, Team.RED), blue = sorted(game, Team.BLUE);
        int order = 1000;
        for (GamePlayer gp : red) row(gp, order--, now);
        order = 500;
        for (GamePlayer gp : blue) row(gp, order--, now);
        for (Player p : Bukkit.getOnlinePlayers()) {
            GamePlayer gp = game.get(p);
            if (gp == null || gp.team == null) set(p, observerRow(p.getName()), 0);
        }
        Component header = header(game);
        for (Player p : Bukkit.getOnlinePlayers()) p.sendPlayerListHeaderAndFooter(header, footer(game.get(p)));
    }

    /** 試合が終わった・パックを外したときに元に戻す。 */
    public void reset(Player p) {
        lastName.remove(p.getUniqueId());
        lastOrder.remove(p.getUniqueId());
        p.playerListName(null);
        p.setPlayerListOrder(0);
        p.sendPlayerListHeaderAndFooter(Component.empty(), Component.empty());
    }

    public void resetAll() {
        for (Player p : Bukkit.getOnlinePlayers()) reset(p);
        lastName.clear();
        lastOrder.clear();
    }

    private List<GamePlayer> sorted(GameManager game, Team t) {
        List<GamePlayer> l = new ArrayList<>();
        for (GamePlayer gp : game.players()) if (gp.team == t) l.add(gp);
        l.sort(Comparator.<GamePlayer>comparingInt(g -> -g.kills).thenComparingDouble(g -> -g.damageDealt).thenComparing(g -> g.name));
        return l;
    }

    private void row(GamePlayer gp, int order, int now) {
        Player p = gp.player();
        if (p == null) return;
        boolean dead = gp.state == GamePlayer.State.DEAD;
        Row r = new Row();
        r.glyph(Glyphs.TAB_STRIPE, TextColor.color(gp.team.color.asRGB()));
        r.moveTo(X_CARD);
        if (gp.arcana != null) {
            String card = Glyphs.TAB_CARD.get(gp.arcana.id());
            if (card != null) r.glyph(card, dead ? DIM : NamedTextColor.WHITE);
        }
        r.moveTo(X_NAME);
        TextColor nameCol = dead ? DIM : gp.team.text;
        r.text(clip(gp.name, NAME_W - 4), nameCol);
        r.right(R_K, String.valueOf(gp.kills), PAPER);
        r.right(R_A, String.valueOf(gp.assists), PAPER);
        r.right(R_D, String.valueOf(gp.deaths), PAPER);
        r.right(R_DMG, String.valueOf((int) Math.round(gp.damageDealt)), GRAY);
        if (dead) {
            int left = Math.max(0, (gp.respawnAt - now + 19) / 20);
            r.right(R_RESP, left + "s", GOLD);
        }
        r.moveTo(ROW_W);
        set(p, r.build(), order);
    }

    private Component observerRow(String name) {
        Row r = new Row();
        r.glyph(Glyphs.TAB_STRIPE, DIM);
        r.moveTo(X_CARD);
        r.text("観戦", DIM);
        r.moveTo(X_NAME + 14);
        r.text(clip(name, NAME_W - 18), GRAY);
        r.moveTo(ROW_W);
        return r.build();
    }

    private void set(Player p, Component name, int order) {
        UUID id = p.getUniqueId();
        if (!name.equals(lastName.get(id))) {
            lastName.put(id, name);
            p.playerListName(name);
        }
        Integer o = lastOrder.get(id);
        if (o == null || o != order) {
            lastOrder.put(id, order);
            p.setPlayerListOrder(order);
        }
    }

    // ------------------------------------------------------------------ 上と下

    private Component header(GameManager game) {
        int red = game.score(Team.RED), blue = game.score(Team.BLUE);
        String clock = switch (game.phase()) {
            case PICKING -> "キャラ選択 " + game.phaseSecondsLeft() + "秒";
            case COUNTDOWN -> "開始まで " + game.phaseSecondsLeft() + "秒";
            default -> Text.time(game.timeLeft());
        };
        TextComponent.Builder b = Component.text();
        b.append(Component.newline());
        b.append(Component.text("弓 拠点占領戦", PAPER).decorate(TextDecoration.BOLD));
        b.append(Component.newline());
        b.append(Component.text("目標 " + game.targetScore() + "点", DIM));
        b.append(Component.newline()).append(Component.newline());
        b.append(Component.text("赤  ", Team.RED.text));
        b.append(Component.text(String.valueOf(red), Team.RED.text).decorate(TextDecoration.BOLD));
        b.append(Component.text("    " + clock + "    ", PAPER));
        b.append(Component.text(String.valueOf(blue), Team.BLUE.text).decorate(TextDecoration.BOLD));
        b.append(Component.text("  青", Team.BLUE.text));
        b.append(Component.newline());
        boolean first = true;
        for (CapturePoint cp : game.points()) {
            if (!first) b.append(Component.text("   "));
            first = false;
            TextColor col = cp.owner == null ? GRAY : cp.owner.text;
            String state = cp.contested ? " 交戦中" : cp.lockdownUntil > game.tick() ? " 封鎖中" : "";
            b.append(Component.text("■ ", col)).append(Component.text(cp.name, PAPER));
            if (!state.isEmpty()) b.append(Component.text(state, GOLD));
        }
        b.append(Component.newline()).append(Component.newline());
        b.append(columnLabels());
        return b.build();
    }

    /** 列見出し。顔と回線アイコンの場所も含めて行と同じ幅にし、中央寄せで行の列と縦にそろえる。 */
    private Component columnLabels() {
        Row r = new Row();
        r.moveTo(X_NAME);
        r.text("プレイヤー", DIM);
        r.right(R_K, "K", DIM);
        r.right(R_A, "A", DIM);
        r.right(R_D, "D", DIM);
        r.right(R_DMG, "DMG", DIM);
        r.moveTo(ROW_W);
        return Component.text().append(GlyphText.shift(HEAD_W)).append(r.build()).append(GlyphText.shift(PING_W)).build();
    }

    private Component footer(GamePlayer me) {
        TextComponent.Builder b = Component.text();
        b.append(Component.newline());
        if (me != null && me.team != null) {
            if (me.arcana != null) {
                b.append(Component.text(me.arcana.displayName, PAPER));
                b.append(Component.text("（" + me.arcana.role.label + "）", me.arcana.role.color));
                b.append(Component.text("   "));
            }
            b.append(Component.text("撃破 ", DIM)).append(Component.text(me.kills, PAPER));
            b.append(Component.text("   アシスト ", DIM)).append(Component.text(me.assists, PAPER));
            b.append(Component.text("   死亡 ", DIM)).append(Component.text(me.deaths, PAPER));
            b.append(Component.text("   与ダメージ ", DIM)).append(Component.text((int) Math.round(me.damageDealt), PAPER));
        } else {
            b.append(Component.text("観戦中", GRAY));
        }
        b.append(Component.newline());
        return b.build();
    }

    // ------------------------------------------------------------------ 行を組む

    private static String clip(String s, int maxW) {
        if (Feed.textWidth(s) <= maxW) return s;
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray()) {
            if (Feed.textWidth(sb.toString() + c + "..") > maxW) break;
            sb.append(c);
        }
        return sb + "..";
    }

    /** 左から部品を置きながら現在位置を数える。 */
    private static final class Row {
        private final TextComponent.Builder b = Component.text();
        private int x;

        void glyph(String g, TextColor color) {
            b.append(Component.text(g, color).font(GlyphText.UI).shadowColor(ShadowColor.none()));
            x += GlyphText.width(g);
        }

        void text(String s, TextColor color) {
            b.append(Component.text(s, color));
            x += width(s);
        }

        void moveTo(int to) {
            if (to != x) b.append(GlyphText.shift(to - x));
            x = to;
        }

        void right(int edge, String s, TextColor color) {
            moveTo(edge - width(s));
            text(s, color);
        }

        Component build() {
            return b.build();
        }

        /** ASCIIはバニラの幅表、それ以外（かな・漢字）は9pxとして数える。 */
        private static int width(String s) {
            int w = 0;
            for (char c : s.toCharArray()) w += c < 128 ? Feed.textWidth(String.valueOf(c)) : 9;
            return w;
        }
    }
}

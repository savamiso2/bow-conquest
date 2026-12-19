package io.github.savamiso2.bowconquest.hud;

import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.game.GamePlayer;
import io.github.savamiso2.bowconquest.game.Team;
import io.github.savamiso2.bowconquest.skill.Skill;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * 右上のキルログ・ウルトログ。ボスバーの2段目以降の名前に1行ずつ出す。
 * 文字は「フィード用の目印色」(254, 2, B) で送り、テキストシェーダーが画面の右上へ寄せて本来の色に塗り直す。
 * 右端をそろえるため、行の幅を数えて左に空白を足し、右端が中心から +160px に来るようにしている。
 */
public final class Feed {
    private static final int LINES = 5;
    private static final int LIFE = 8 * 20;
    private static final int RIGHT = 160;
    private static final TextColor C_RED = TextColor.color(254, 2, 1);
    private static final TextColor C_BLUE = TextColor.color(254, 2, 2);
    private static final TextColor C_TEXT = TextColor.color(254, 2, 3);
    private static final TextColor C_KEEP = TextColor.color(254, 2, 4);

    private record Entry(Component line, int expireAt) {}

    private final BowConquestPlugin plugin;
    private final List<Entry> entries = new ArrayList<>();
    private final List<BossBar> bars = new ArrayList<>();
    private boolean dirty;

    public Feed(BowConquestPlugin plugin) {
        this.plugin = plugin;
        for (int i = 0; i < LINES; i++) bars.add(BossBar.bossBar(Component.empty(), 0, BossBar.Color.WHITE, BossBar.Overlay.PROGRESS));
    }

    private boolean enabled() {
        return plugin.settings().modelsEnabled;
    }

    public void attach(Player p) {
        if (!enabled()) return;
        for (BossBar b : bars) p.showBossBar(b);
    }

    public void detach(Player p) {
        for (BossBar b : bars) p.hideBossBar(b);
    }

    // ------------------------------------------------------------------ 入口

    public void kill(GamePlayer killer, GamePlayer victim, String cause) {
        if (!enabled()) return;
        Line l = new Line();
        if (killer != null) {
            l.name(killer);
            l.gap(4);
        }
        String ultId = ultIdByName(killer, cause);
        if (ultId != null && Glyphs.INLINE.containsKey(ultId)) {
            l.icon(Glyphs.INLINE.get(ultId), GlyphText.UI);
        } else if ("ヘッドショット".equals(cause)) {
            l.icon(Glyphs.FEED_BOW, GlyphText.UI);
            l.gap(1);
            l.icon(Glyphs.FEED_MARK.substring(1, 2), GlyphText.UI);
        } else if ("弓".equals(cause)) {
            l.icon(Glyphs.FEED_BOW, GlyphText.UI);
        } else {
            l.icon(Glyphs.FEED_MARK.substring(2, 3), GlyphText.UI);
        }
        l.gap(4);
        l.name(victim);
        push(l.build());
    }

    public void ult(GamePlayer gp, Skill s) {
        if (!enabled()) return;
        Line l = new Line();
        l.name(gp);
        l.gap(4);
        String g = Glyphs.INLINE.get(s.id);
        if (g != null) l.icon(g, GlyphText.UI);
        push(l.build());
    }

    private String ultIdByName(GamePlayer killer, String cause) {
        if (killer == null || killer.arcana == null) return null;
        Skill u = plugin.skills().get(killer.arcana.ult);
        return u != null && u.name.equals(cause) ? u.id : null;
    }

    private void push(Component line) {
        entries.addFirst(new Entry(line, plugin.game().tick() + LIFE));
        while (entries.size() > LINES) entries.removeLast();
        dirty = true;
        tick();
    }

    /** 毎tick（HUD更新と一緒に）呼ぶ。 */
    public void tick() {
        int now = plugin.game().tick();
        if (entries.removeIf(e -> e.expireAt <= now)) dirty = true;
        if (!dirty) return;
        dirty = false;
        for (int i = 0; i < LINES; i++) bars.get(i).name(i < entries.size() ? entries.get(i).line : Component.empty());
    }

    public void clear() {
        entries.clear();
        for (BossBar b : bars) b.name(Component.empty());
    }

    // ------------------------------------------------------------------ 行を組む

    /** 部品を並べながら幅を数える。最後に背景と左の空白を足して右端をそろえる。 */
    private static final class Line {
        private final List<Component> parts = new ArrayList<>();
        private int width;

        void name(GamePlayer gp) {
            String n = gp.name;
            parts.add(Component.text(n, gp.team == Team.RED ? C_RED : C_BLUE));
            width += textWidth(n);
        }

        void icon(String glyph, net.kyori.adventure.key.Key font) {
            parts.add(Component.text(glyph, C_KEEP).font(font));
            width += GlyphText.width(glyph);
        }

        void gap(int px) {
            parts.add(GlyphText.shift(px));
            width += px;
        }

        Component build() {
            int pad = 4;
            int panelW = width + pad * 2;
            TextComponent.Builder b = Component.text();
            // 左の空白: 右端が中心 +RIGHT に来るよう、行の全体幅を 2*RIGHT にする
            b.append(GlyphText.shift(2 * RIGHT - panelW));
            b.append(panel(panelW));
            b.append(GlyphText.shift(-panelW + pad));
            for (Component c : parts) b.append(c);
            b.append(GlyphText.shift(pad));
            return b.build().shadowColor(ShadowColor.none());
        }

        /** 幅 w の暗い帯（送り幅もちょうど w）。 */
        private static Component panel(int w) {
            TextComponent.Builder b = Component.text();
            for (int k = 8; k >= 0; k--) {
                while (w >= (1 << k)) {
                    b.append(Component.text(Glyphs.FEED_PANEL.substring(k, k + 1), C_KEEP).font(GlyphText.UI));
                    b.append(GlyphText.shift(-1));
                    w -= 1 << k;
                }
            }
            return b.build();
        }
    }

    /** バニラのフォント（ascii.png）の送り幅。名前に使える文字だけ数えれば足りる。 */
    static int textWidth(String s) {
        int w = 0;
        for (char c : s.toCharArray()) {
            w += switch (c) {
                case 'i', '!', '.', ',', ':', ';', '|', '\'' -> 2;
                case 'l', '`' -> 3;
                case 'I', 't', '[', ']', ' ' -> 4;
                case 'f', 'k', '<', '>', '(', ')', '{', '}', '"', '*' -> 5;
                case '@', '~' -> 7;
                default -> 6;
            };
        }
        return w;
    }
}

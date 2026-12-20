package io.github.savamiso2.bowconquest.hud;

import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.game.CapturePoint;
import io.github.savamiso2.bowconquest.game.GameManager;
import io.github.savamiso2.bowconquest.game.GamePlayer;
import io.github.savamiso2.bowconquest.game.Team;
import io.github.savamiso2.bowconquest.skill.Skill;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

import static io.github.savamiso2.bowconquest.hud.GlyphText.*;

/**
 * リソースパック前提のHUD。
 * 上（ボスバー名）: 赤の点数・赤ゲージ・残り時間・青ゲージ・青の点数、その下に拠点バッジと占領ゲージ。
 * 下（アクションバー）: 矢の本数、スキル1、スキル2、ウルト（バッジの中にクールダウン秒数）。
 */
public final class GlyphHud {
    private static final int SCORE_SLOT = 28;
    private static final int TIMER_SLOT = 44;
    private static final int GAP = 4;
    private static final int POINT_GAP = 6;

    private final BowConquestPlugin plugin;

    public GlyphHud(BowConquestPlugin plugin) {
        this.plugin = plugin;
    }

    // ------------------------------------------------------------ 上

    public Component top(GameManager game, String clock) {
        int target = Math.max(1, game.targetScore());
        int red = game.score(Team.RED), blue = game.score(Team.BLUE);
        TextComponent.Builder b = Component.text();
        int w1 = 0;
        // 赤の点数（右寄せ）
        String rd = digits(String.valueOf(red), Glyphs.NUM_TOP);
        int rw = width(rd);
        b.append(shift(SCORE_SLOT - rw)).append(glyph(rd, TOP));
        w1 += SCORE_SLOT;
        b.append(shift(GAP));
        w1 += GAP;
        String barR = String.valueOf(at(Glyphs.BAR_RED, level(red, target, 40)));
        b.append(glyph(barR, TOP));
        w1 += width(barR);
        // 時計（中央寄せ）
        String td = digits(clock, Glyphs.NUM_TOP);
        int tw = width(td);
        int pad = (TIMER_SLOT - tw) / 2;
        b.append(shift(GAP + pad)).append(glyph(td, TOP)).append(shift(TIMER_SLOT - tw - pad + GAP));
        w1 += GAP + TIMER_SLOT + GAP;
        String barB = String.valueOf(at(Glyphs.BAR_BLUE, level(blue, target, 40)));
        b.append(glyph(barB, TOP));
        w1 += width(barB);
        b.append(shift(GAP));
        w1 += GAP;
        String bd = digits(String.valueOf(blue), Glyphs.NUM_TOP);
        b.append(glyph(bd, TOP)).append(shift(SCORE_SLOT - width(bd)));
        w1 += SCORE_SLOT;

        // 2段目：拠点
        TextComponent.Builder row = Component.text();
        int w2 = 0;
        int now = game.tick();
        boolean first = true;
        for (CapturePoint cp : game.points()) {
            if (!first) {
                row.append(shift(POINT_GAP));
                w2 += POINT_GAP;
            }
            first = false;
            int li = Math.max(0, Math.min(4, cp.name.charAt(0) - 'A'));
            int st = cp.owner == null ? 0 : cp.owner == Team.RED ? 1 : 2;
            if (cp.contested) st += 3;
            String badge = String.valueOf(Glyphs.POINT[li].charAt(st));
            int bw = width(badge);
            Component cap = Component.empty();
            int cw = 0;
            if (cp.progressTeam != null && cp.progress > 0.001) {
                String caps = cp.progressTeam == Team.RED ? Glyphs.CAP_RED : Glyphs.CAP_BLUE;
                String c = String.valueOf(at(caps, Math.max(1, level(cp.progress, 1, 8))));
                cap = glyph(c, TOP);
                cw = width(c);
            }
            if (cp.lockdownUntil > now) {
                cap = glyph(String.valueOf(at(Glyphs.CAP_BLUE, 8)), TOP);
                cw = width(String.valueOf(at(Glyphs.CAP_BLUE, 8)));
            }
            overlay(row, glyph(badge, TOP), bw, cap, cw);
            w2 += bw;
        }
        // 1段目の中央の下に2段目を置き、送り幅は1段目のぶんに戻す
        int back = -((w1 + w2) / 2);
        b.append(shift(back)).append(row.build()).append(shift(-(back + w2)));
        return b.build();
    }

    private static int level(double value, double max, int levels) {
        return (int) Math.max(0, Math.min(levels, Math.round(levels * value / max)));
    }

    // ------------------------------------------------------------ 下（OW風の配置）

    /** 画面中央からの位置(px)を指定して置いていく。最後に左右対称に閉じるので中央揃えが崩れない。 */
    private static final class Line {
        static final int HALF = 214;
        final TextComponent.Builder b = Component.text();
        int cur = -HALF;

        /** 今の色（コアシェーダーへの合図）。白=そのまま、LEFT/RIGHT=画面の端へ寄せる。 */
        int color = WHITE;

        void put(int x, String glyphs) {
            if (glyphs == null || glyphs.isEmpty()) return;
            b.append(shift(x - cur)).append(Component.text(glyphs, net.kyori.adventure.text.format.TextColor.color(color))
                    .font(HUD).shadowColor(net.kyori.adventure.text.format.ShadowColor.none()));
            cur = x + width(glyphs);
        }

        /** 幅 w の枠の中央に置く */
        void center(int x, int w, String glyphs) {
            put(x + (w - width(glyphs)) / 2, glyphs);
        }

        Component done() {
            b.append(shift(HALF - cur));
            return b.build();
        }
    }

    // text.vsh（パックのコアシェーダー）が見る色
    private static final int WHITE = 0xFFFFFF, LEFT = 0xFE0101, RIGHT = 0xFE0102;

    private static final int CARD_X = -208, HP_X = -188;
    private static final int S1_X = 98, S2_X = 123, AMMO_X = 150, LOCK_X = 186;

    public Component actionbar(GamePlayer gp, int arrows, int now) {
        Line l = new Line();
        Player p = gp.player();
        // 左下: キャラカードと体力
        l.color = LEFT;
        String card = Glyphs.CARD_HUD.get(gp.arcana.id());
        l.put(CARD_X, card);
        int hp = p == null ? 0 : (int) Math.ceil(p.getHealth());
        boolean low = hp <= 6;
        l.put(HP_X, digits(String.valueOf(hp), low ? Glyphs.NUM_HP_R : Glyphs.NUM_HP));
        l.put(HP_X, String.valueOf(at(low ? Glyphs.HP_LOW : Glyphs.HP, Math.max(0, Math.min(20, hp)))));

        // 中央: ウルト
        l.color = WHITE;
        ult(l, gp);

        // 右下: スキル2つ（キー表示つき）と矢の本数
        l.color = RIGHT;
        skill(l, gp, 0, plugin.skills().get(gp.arcana.skill1), S1_X, Glyphs.KEY.charAt(0), now);
        skill(l, gp, 1, plugin.skills().get(gp.arcana.skill2), S2_X, Glyphs.KEY.charAt(1), now);
        l.put(AMMO_X, Glyphs.ARROW);
        l.put(AMMO_X + 12, digits(String.valueOf(arrows), arrows == 0 ? Glyphs.NUM_HUD_R : Glyphs.NUM_HUD));
        if (gp.lockUntil > now) l.put(LOCK_X, Glyphs.LOCK);

        // 中央上: お知らせ（ヒット、スキルの結果など）。シェーダーが上へ持ち上げる
        Object[] n = notices.get(gp.id);
        if (n != null) {
            if ((int) n[1] <= now) notices.remove(gp.id);
            else {
                String text = (String) n[0];
                int w = noticeWidth(text);
                l.color = (254 << 16) | (3 << 8) | (int) n[2];
                l.b.append(shift(-w / 2 - l.cur)).append(Component.text(text, net.kyori.adventure.text.format.TextColor.color(l.color))
                        .shadowColor(net.kyori.adventure.text.format.ShadowColor.none()));
                l.cur = -w / 2 + w;
            }
        }
        return l.done();
    }

    private final java.util.Map<java.util.UUID, Object[]> notices = new java.util.HashMap<>();

    /**
     * アクションバーに出していた短いお知らせ。パックのHUDがあるときはHUDの行に混ぜて出す
     * （別のアクションバーを送るとHUDが一瞬消えてちらつくため）。
     */
    public void notice(Player p, Component msg) {
        var g = plugin.game();
        io.github.savamiso2.bowconquest.game.GamePlayer gp = g.get(p);
        if (!plugin.settings().modelsEnabled || gp == null || !gp.alive() || gp.arcana == null || !g.running()) {
            p.sendActionBar(msg);
            return;
        }
        String text = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(msg);
        net.kyori.adventure.text.format.TextColor c = msg.color();
        if (c == null) {
            for (Component ch : msg.children()) if (ch.color() != null) { c = ch.color(); break; }
        }
        notices.put(p.getUniqueId(), new Object[]{text, g.tick() + 40, colorIndex(c)});
        p.sendActionBar(actionbar(gp, g.arrows(p), g.tick()));
    }

    private static int colorIndex(net.kyori.adventure.text.format.TextColor c) {
        if (c == null) return 1;
        var n = net.kyori.adventure.text.format.NamedTextColor.nearestTo(c);
        if (n == NamedTextColor.RED || n == NamedTextColor.DARK_RED) return 2;
        if (n == NamedTextColor.GOLD || n == NamedTextColor.YELLOW) return 3;
        if (n == NamedTextColor.AQUA || n == NamedTextColor.DARK_AQUA || n == NamedTextColor.BLUE || n == NamedTextColor.DARK_BLUE) return 4;
        if (n == NamedTextColor.GRAY || n == NamedTextColor.DARK_GRAY) return 5;
        if (n == NamedTextColor.LIGHT_PURPLE || n == NamedTextColor.DARK_PURPLE) return 6;
        if (n == NamedTextColor.GREEN || n == NamedTextColor.DARK_GREEN) return 7;
        return 1;
    }

    /** バニラのフォントでのおおよその幅（全角は9px）。 */
    private static int noticeWidth(String s) {
        int w = 0;
        for (char ch : s.toCharArray()) w += ch < 128 ? Feed.textWidth(String.valueOf(ch)) : 9;
        return w;
    }

    private void skill(Line l, GamePlayer gp, int slot, Skill s, int x, char key, int now) {
        if (s == null) return;
        String set = Glyphs.SKILL.get(s.id);
        if (set == null) return;
        int left = plugin.skillService().cooldownLeft(gp, slot, now);
        String g;
        String over = null;
        if (gp.armed == s && !gp.armedIsUlt) {
            g = String.valueOf(set.charAt(1));
        } else if (left > 0) {
            g = String.valueOf(set.charAt(2));
            over = digits(String.valueOf((left + 19) / 20), Glyphs.NUM_HUD);
        } else {
            g = String.valueOf(set.charAt(0));
        }
        int w = width(g);
        l.center(x, w, String.valueOf(key));
        l.put(x, g);
        if (over != null) l.center(x, w, over);
    }

    private void ult(Line l, GamePlayer gp) {
        Skill u = plugin.skills().get(gp.arcana.ult);
        if (u == null) return;
        String set = Glyphs.ULT.get(u.id);
        if (set == null) return;
        double ratio = gp.ult / plugin.settings().ultNeeded;
        String g;
        String top = null, inside = null;
        boolean on = (gp.armed != null && gp.armedIsUlt) || gp.ultActiveUntil > plugin.game().tick();
        if (on) {
            g = String.valueOf(set.charAt(1));
        } else if (ratio >= 1) {
            g = String.valueOf(set.charAt(0));
        } else {
            g = String.valueOf(set.charAt(2 + (int) Math.max(0, Math.min(7, Math.floor(ratio * 8)))));
            top = digits(String.valueOf((int) (ratio * 100)), Glyphs.NUM_ULT) + Glyphs.PCT;
        }
        int w = width(g);
        int x = -w / 2;
        // 円ゲージ（シェーダーが描く）: R=253, G=溜まり具合, B=役割
        int fill = (int) Math.round(Math.max(0, Math.min(1, ratio)) * 255);
        if (on) fill = 255;
        int rw = width(Glyphs.ULT_RING);
        l.color = (253 << 16) | (fill << 8) | gp.arcana.role.ordinal();
        l.put(x + (w - rw) / 2, Glyphs.ULT_RING);
        l.color = WHITE;
        l.put(x - 19, Glyphs.KEY_ULT.substring(2, 3));
        l.put(x, g);
        if (top != null) l.center(x, w, top);
        if (inside != null) l.center(x, w, inside);
    }

    // ------------------------------------------------------------ その他

    /** 拠点の上に浮かべる大きなバッジ。 */
    public Component pointLabel(CapturePoint cp) {
        int li = Math.max(0, Math.min(4, cp.name.charAt(0) - 'A'));
        int st = cp.owner == null ? 0 : cp.owner == Team.RED ? 1 : 2;
        if (cp.contested) st += 3;
        return glyph(String.valueOf(Glyphs.POINT_WORLD[li].charAt(st)), WORLD);
    }

    /** 0=命中, 1=ヘッドショット, 2=撃破 */
    public Component marker(int kind) {
        return glyph(String.valueOf(Glyphs.MARKER.charAt(kind)), CENTER);
    }

    public Component inlineSkill(String id) {
        String g = Glyphs.INLINE.get(id);
        // 子にフォントが継がれないよう、親はフォントなしにして後ろに空白を付ける
        return g == null ? Component.empty() : Component.textOfChildren(glyph(g, UI), Component.text(" "));
    }

    public Component card(String arcanaId, boolean big) {
        String g = (big ? Glyphs.CARD_BIG : Glyphs.CARD).get(arcanaId);
        return g == null ? Component.empty() : Component.textOfChildren(glyph(g, UI), Component.text(" "));
    }
}

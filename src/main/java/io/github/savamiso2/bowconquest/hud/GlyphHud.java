package io.github.savamiso2.bowconquest.hud;

import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.game.CapturePoint;
import io.github.savamiso2.bowconquest.game.GameManager;
import io.github.savamiso2.bowconquest.game.GamePlayer;
import io.github.savamiso2.bowconquest.game.Team;
import io.github.savamiso2.bowconquest.skill.Skill;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;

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

    // ------------------------------------------------------------ 下

    public Component actionbar(GamePlayer gp, int arrows, int now) {
        TextComponent.Builder b = Component.text();
        // 矢
        b.append(glyph(Glyphs.ARROW, HUD));
        String n = digits(String.valueOf(arrows), arrows == 0 ? Glyphs.NUM_HUD_R : Glyphs.NUM_HUD);
        b.append(shift(1)).append(glyph(n, HUD));
        b.append(shift(Math.max(2, 18 - width(n))));
        // スキル
        Skill s1 = plugin.skills().get(gp.arcana.skill1);
        Skill s2 = plugin.skills().get(gp.arcana.skill2);
        skillSlot(b, gp, 0, s1, now);
        b.append(shift(3));
        skillSlot(b, gp, 1, s2, now);
        b.append(shift(5));
        ultSlot(b, gp);
        if (gp.lockUntil > now) {
            b.append(shift(3)).append(glyph(Glyphs.LOCK, HUD));
        } else {
            b.append(shift(3 + width(Glyphs.LOCK)));
        }
        return b.build();
    }

    private void skillSlot(TextComponent.Builder b, GamePlayer gp, int slot, Skill s, int now) {
        if (s == null) return;
        String set = Glyphs.SKILL.get(s.id);
        if (set == null) return;
        int left = gp.cooldownUntil[slot] - now;
        String g;
        Component over = Component.empty();
        int ow = 0;
        if (gp.armed == s && !gp.armedIsUlt) {
            g = String.valueOf(set.charAt(1));
        } else if (left > 0) {
            g = String.valueOf(set.charAt(2));
            int sec = (left + 19) / 20;
            String d = digits(String.valueOf(sec), Glyphs.NUM_HUD);
            over = glyph(d, HUD);
            ow = width(d);
        } else {
            g = String.valueOf(set.charAt(0));
        }
        overlay(b, glyph(g, HUD), width(g), over, ow);
    }

    private void ultSlot(TextComponent.Builder b, GamePlayer gp) {
        Skill u = plugin.skills().get(gp.arcana.ult);
        if (u == null) return;
        String set = Glyphs.ULT.get(u.id);
        if (set == null) return;
        double ratio = gp.ult / plugin.settings().ultNeeded;
        String g;
        Component over = Component.empty();
        int ow = 0;
        if ((gp.armed != null && gp.armedIsUlt) || gp.lightShots > 0) {
            g = String.valueOf(set.charAt(1));
            if (gp.lightShots > 0) {
                String d = digits(String.valueOf(gp.lightShots), Glyphs.NUM_HUD_Y);
                over = glyph(d, HUD);
                ow = width(d);
            }
        } else if (ratio >= 1) {
            g = String.valueOf(set.charAt(0));
        } else {
            // 溜まり具合はバッジの下からの塗りで見せる（数字は重ねない）
            g = String.valueOf(set.charAt(2 + (int) Math.max(0, Math.min(7, Math.floor(ratio * 8)))));
        }
        overlay(b, glyph(g, HUD), width(g), over, ow);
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
        return g == null ? Component.empty() : glyph(g, UI);
    }

    public Component card(String arcanaId, boolean big) {
        String g = (big ? Glyphs.CARD_BIG : Glyphs.CARD).get(arcanaId);
        return g == null ? Component.empty() : glyph(g, UI);
    }
}

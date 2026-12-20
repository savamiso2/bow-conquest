package io.github.savamiso2.bowconquest.game;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.skill.Skill;
import io.github.savamiso2.bowconquest.util.Text;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;

import java.util.ArrayList;
import java.util.List;

/**
 * HUD（仕様書の「HUDと表示」）。
 * アクションバー=矢・スキル・ウルト、ボスバー=点数と残り時間、サイドバー=拠点の状況。
 * 見た目は後でフォント／シェーダーHUDに差し替える前提で、文字だけで組んでいる。
 */
public final class HudManager {
    private final BowConquestPlugin plugin;
    private final GameManager game;
    private Scoreboard board;
    private Objective side;
    private BossBar redBar, blueBar, topBar;
    private final List<String> entries = new ArrayList<>();
    private final java.util.Map<CapturePoint, org.bukkit.entity.TextDisplay> labels = new java.util.HashMap<>();
    private final io.github.savamiso2.bowconquest.hud.TabList tab;

    HudManager(BowConquestPlugin plugin, GameManager game) {
        this.plugin = plugin;
        this.game = game;
        this.tab = new io.github.savamiso2.bowconquest.hud.TabList(plugin);
    }

    void setup() {
        board = Bukkit.getScoreboardManager().getNewScoreboard();
        for (Team t : Team.values()) {
            org.bukkit.scoreboard.Team st = board.registerNewTeam(t.name().toLowerCase());
            st.color(t.text);
            st.prefix(Component.text("[" + t.label + "] ", t.text));
            st.setAllowFriendlyFire(false);
            st.setCanSeeFriendlyInvisibles(true);
            st.setOption(org.bukkit.scoreboard.Team.Option.NAME_TAG_VISIBILITY, org.bukkit.scoreboard.Team.OptionStatus.FOR_OTHER_TEAMS);
            st.setOption(org.bukkit.scoreboard.Team.Option.COLLISION_RULE, org.bukkit.scoreboard.Team.OptionStatus.FOR_OWN_TEAM);
        }
        side = board.registerNewObjective("bowconquest", Criteria.DUMMY, Component.text("弓 拠点占領戦", NamedTextColor.GOLD));
        // リソースパックのHUDがあるときはサイドバーを出さない（ご主人の希望）
        if (!plugin.settings().modelsEnabled) side.setDisplaySlot(DisplaySlot.SIDEBAR);
        side.numberFormat(NumberFormat.blank());
        entries.clear();
        redBar = BossBar.bossBar(Component.text("赤"), 0, BossBar.Color.RED, BossBar.Overlay.NOTCHED_10);
        blueBar = BossBar.bossBar(Component.text("青"), 0, BossBar.Color.BLUE, BossBar.Overlay.NOTCHED_10);
        // パックで白のバーを透明にしてあるので、名前（グリフHUD）だけが見える
        topBar = BossBar.bossBar(Component.empty(), 0, BossBar.Color.WHITE, BossBar.Overlay.PROGRESS);
    }

    private boolean glyphs() {
        return plugin.settings().modelsEnabled;
    }

    void attach(Player p, Team team) {
        if (board == null) return;
        p.setScoreboard(board);
        for (org.bukkit.scoreboard.Team st : board.getTeams()) st.removeEntry(p.getName());
        if (team != null) board.getTeam(team.name().toLowerCase()).addEntry(p.getName());
        if (glyphs()) {
            p.showBossBar(topBar);
            plugin.feed().attach(p);
        } else {
            p.showBossBar(redBar);
            p.showBossBar(blueBar);
        }
    }

    void detach(Player p) {
        if (redBar != null) p.hideBossBar(redBar);
        if (blueBar != null) p.hideBossBar(blueBar);
        if (topBar != null) p.hideBossBar(topBar);
        plugin.feed().detach(p);
        tab.reset(p);
        p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
    }

    /** 拠点の上に浮かぶバッジ（壁越しにも見える）。 */
    private void labels() {
        if (!glyphs()) return;
        for (CapturePoint cp : game.points()) {
            org.bukkit.entity.TextDisplay d = labels.get(cp);
            if (d == null || !d.isValid()) {
                d = cp.center.getWorld().spawn(cp.center.clone().add(0, 5.2, 0), org.bukkit.entity.TextDisplay.class, t -> {
                    t.setPersistent(false);
                    t.setBillboard(org.bukkit.entity.Display.Billboard.CENTER);
                    t.setBackgroundColor(org.bukkit.Color.fromARGB(0, 0, 0, 0));
                    t.setShadowed(false);
                    t.setSeeThrough(true);
                    t.setBrightness(new org.bukkit.entity.Display.Brightness(15, 15));
                    t.setViewRange(4f);
                    t.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(),
                            new org.joml.AxisAngle4f(), new org.joml.Vector3f(2.5f), new org.joml.AxisAngle4f()));
                });
                labels.put(cp, d);
            }
            d.text(plugin.glyphHud().pointLabel(cp));
        }
    }

    void teardown() {
        for (org.bukkit.entity.TextDisplay d : labels.values()) d.remove();
        labels.clear();
        tab.resetAll();
        if (side != null) side.unregister();
        board = null;
        side = null;
    }

    /** サイドバーとボスバー。 */
    void update() {
        if (board == null) return;
        int target = Math.max(1, game.targetScore());
        int red = game.score(Team.RED), blue = game.score(Team.BLUE);
        String clock = switch (game.phase()) {
            case PICKING -> "キャラ選択 " + game.phaseSecondsLeft() + "秒";
            case COUNTDOWN -> "開始まで " + game.phaseSecondsLeft() + "秒";
            default -> "残り " + Text.time(game.timeLeft());
        };
        if (glyphs()) {
            boolean live = game.phase() == GameManager.Phase.RUNNING || game.phase() == GameManager.Phase.ENDING;
            topBar.name(live ? plugin.glyphHud().top(game, Text.time(game.timeLeft()))
                    : Component.text(clock, NamedTextColor.WHITE));
        }
        redBar.name(Component.text("赤 " + red + " / " + target + "    " + clock, NamedTextColor.RED));
        redBar.progress(Math.min(1f, red / (float) target));
        blueBar.name(Component.text("青 " + blue + " / " + target, NamedTextColor.BLUE));
        blueBar.progress(Math.min(1f, blue / (float) target));

        labels();
        tab.update(game);
        List<Component> lines = new ArrayList<>();
        lines.add(Component.text(clock, NamedTextColor.WHITE));
        lines.add(Component.empty());
        for (CapturePoint cp : game.points()) {
            NamedTextColor col = cp.owner == null ? NamedTextColor.GRAY : cp.owner.text;
            TextComponent.Builder b = Component.text();
            b.append(Component.text("■ ", col)).append(Component.text("拠点" + cp.name + " ", NamedTextColor.WHITE));
            if (cp.contested) b.append(Component.text("交戦中", NamedTextColor.GOLD));
            else if (cp.lockdownUntil > game.tick()) b.append(Component.text("封鎖中", NamedTextColor.AQUA));
            else if (cp.progress > 0 && cp.progressTeam != null)
                b.append(Component.text(Text.bar(cp.progress, 5), cp.progressTeam.text));
            else b.append(Component.text(cp.owner == null ? "中立" : cp.owner.label, col));
            lines.add(b.build());
        }
        lines.add(Component.empty());
        lines.add(Component.text("赤 " + red, NamedTextColor.RED).append(Component.text("  vs  ", NamedTextColor.DARK_GRAY))
                .append(Component.text(blue + " 青", NamedTextColor.BLUE)));
        while (entries.size() < lines.size()) {
            String e = "§" + Integer.toHexString(entries.size() % 16) + "§r" + (entries.size() >= 16 ? "§r" : "");
            entries.add(e);
        }
        for (int i = 0; i < entries.size(); i++) {
            String e = entries.get(i);
            if (i < lines.size()) {
                var score = side.getScore(e);
                score.setScore(lines.size() - i);
                score.customName(lines.get(i));
            } else {
                board.resetScores(e);
            }
        }
    }

    /** アクションバー：矢の本数・スキル1/2のクールダウン・ウルトのゲージ。 */
    void actionbars() {
        int now = game.tick();
        for (GamePlayer gp : game.players()) {
            Player p = gp.player();
            if (p == null || !gp.alive() || gp.arcana == null) continue;
            if (glyphs()) {
                plugin.items().refreshSlots(gp, p, now);
                p.sendActionBar(plugin.glyphHud().actionbar(gp, game.arrows(p), now));
                continue;
            }
            TextComponent.Builder b = Component.text();
            b.append(Component.text("➶ " + game.arrows(p), NamedTextColor.WHITE));
            b.append(Component.text("   ", NamedTextColor.DARK_GRAY));
            b.append(slot(gp, 0, "左", plugin.skills().get(gp.arcana.skill1), now));
            b.append(Component.text("  "));
            b.append(slot(gp, 1, "Q", plugin.skills().get(gp.arcana.skill2), now));
            b.append(Component.text("   "));
            double ratio = gp.ult / plugin.settings().ultNeeded;
            Skill u = plugin.skills().get(gp.arcana.ult);
            if (gp.armed != null && gp.armedIsUlt) {
                b.append(Component.text("[F] " + u.name + " 装填中", NamedTextColor.GOLD));
            } else if (gp.ultActiveUntil > now) {
                b.append(Component.text("[F] " + u.name + " 発動中", NamedTextColor.GOLD));
            } else if (ratio >= 1) {
                b.append(Component.text("[F] " + u.name + " 準備完了", NamedTextColor.GOLD));
            } else {
                b.append(Component.text("[F] " + Text.bar(ratio, 8) + " " + (int) (ratio * 100) + "%", NamedTextColor.YELLOW));
            }
            if (gp.lockUntil > now) b.append(Component.text("  ✖弓", NamedTextColor.RED));
            p.sendActionBar(b.build());
        }
    }

    private Component slot(GamePlayer gp, int i, String key, Skill s, int now) {
        if (s == null) return Component.empty();
        if (gp.armed == s && !gp.armedIsUlt) return Component.text("[" + key + "] " + s.name + " 装填中", NamedTextColor.AQUA);
        int left = plugin.skillService().cooldownLeft(gp, i, now);
        if (left > 0) return Component.text("[" + key + "] " + s.name + " " + String.format("%.1f", left / 20.0), NamedTextColor.GRAY);
        return Component.text("[" + key + "] " + s.name + " ✔", NamedTextColor.GREEN);
    }
}

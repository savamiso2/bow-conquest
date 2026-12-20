package io.github.savamiso2.bowconquest.game;

import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.Settings;
import io.github.savamiso2.bowconquest.arcana.Arcana;
import io.github.savamiso2.bowconquest.gadget.Gadget;
import io.github.savamiso2.bowconquest.map.Arena;
import io.github.savamiso2.bowconquest.skill.Skill;
import io.github.savamiso2.bowconquest.util.Fx;
import io.github.savamiso2.bowconquest.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.data.BlockData;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/** 試合の進行（拠点占領戦）。 */
public final class GameManager {
    public enum Phase { IDLE, GENERATING, PICKING, COUNTDOWN, RUNNING, ENDING }

    private final BowConquestPlugin plugin;
    private Phase phase = Phase.IDLE;
    private int tick;
    private int phaseEndsAt;
    private int timeLeft;
    private int targetScore;
    private int respawnSeconds;
    private Arena arena;
    private final List<CapturePoint> points = new ArrayList<>();
    private final Map<UUID, GamePlayer> players = new LinkedHashMap<>();
    private final Set<UUID> spectators = new HashSet<>();
    private final Map<UUID, Team> manualTeams = new HashMap<>();
    private final Map<Team, Integer> scores = new EnumMap<>(Team.class);
    private final Map<Team, Integer> tailwindUntil = new EnumMap<>(Team.class);
    private BukkitTask loop;
    private final Random random = new Random();
    private final HudManager hud;

    public GameManager(BowConquestPlugin plugin) {
        this.plugin = plugin;
        this.hud = new HudManager(plugin, this);
    }

    private Settings cfg() {
        return plugin.settings();
    }

    // ------------------------------------------------------------------ 参照

    public int tick() { return tick; }
    public Phase phase() { return phase; }
    public boolean running() { return phase == Phase.RUNNING; }
    public boolean inMatch() { return phase == Phase.PICKING || phase == Phase.COUNTDOWN || phase == Phase.RUNNING || phase == Phase.ENDING; }
    public Arena arena() { return arena; }
    public List<CapturePoint> points() { return points; }
    public int score(Team t) { return scores.getOrDefault(t, 0); }
    public int targetScore() { return targetScore; }
    public int timeLeft() { return timeLeft; }
    public int phaseSecondsLeft() { return Math.max(0, (phaseEndsAt - tick + 19) / 20); }
    public Collection<GamePlayer> players() { return players.values(); }
    public Set<UUID> spectators() { return spectators; }
    public Map<UUID, Team> manualTeams() { return manualTeams; }
    public HudManager hud() { return hud; }

    public GamePlayer get(Player p) { return p == null ? null : players.get(p.getUniqueId()); }
    public GamePlayer get(UUID id) { return id == null ? null : players.get(id); }

    public boolean tailwind(Team t) { return tailwindUntil.getOrDefault(t, 0) > tick; }
    public void setTailwind(Team t, int ticks) { tailwindUntil.put(t, tick + ticks); }

    public List<GamePlayer> team(Team t) {
        List<GamePlayer> l = new ArrayList<>();
        for (GamePlayer gp : players.values()) if (gp.team == t) l.add(gp);
        return l;
    }

    public List<GamePlayer> aliveNear(Location at, double r, Team team) {
        List<GamePlayer> out = new ArrayList<>();
        for (GamePlayer gp : players.values()) {
            if (!gp.alive() || (team != null && gp.team != team)) continue;
            Player p = gp.player();
            if (p == null || p.getWorld() != at.getWorld()) continue;
            if (p.getLocation().add(0, 0.9, 0).distanceSquared(at) <= r * r) out.add(gp);
        }
        return out;
    }

    public CapturePoint pointAt(Location l) {
        for (CapturePoint cp : points) if (cp.contains(l)) return cp;
        return null;
    }

    public CapturePoint nearestPoint(Location l, double maxDist) {
        CapturePoint best = null;
        double bd = maxDist;
        for (CapturePoint cp : points) {
            if (cp.center.getWorld() != l.getWorld()) continue;
            double d = cp.horizontalDistance(l);
            if (d <= bd && Math.abs(l.getY() - cp.center.getY()) < 8) { bd = d; best = cp; }
        }
        return best;
    }

    // ------------------------------------------------------------------ 開始

    public void start(CommandSender sender, boolean force, Long seed) {
        if (phase != Phase.IDLE) {
            sender.sendMessage(Text.err("試合中です。/bp stop で止められます。"));
            return;
        }
        List<Player> joiners = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) if (!spectators.contains(p.getUniqueId())) joiners.add(p);
        if (joiners.isEmpty() || (!force && joiners.size() < cfg().minPlayers)) {
            sender.sendMessage(Text.err("人数が足りません（" + joiners.size() + "/" + cfg().minPlayers + "）。/bp start force で強制開始できます。"));
            return;
        }
        Settings.ScaleRow row = cfg().scaleFor(joiners.size());
        targetScore = row.targetScore();
        respawnSeconds = row.respawnSeconds();
        timeLeft = cfg().durationSeconds;
        scores.put(Team.RED, 0);
        scores.put(Team.BLUE, 0);
        tailwindUntil.clear();
        assignTeams(joiners);
        phase = Phase.GENERATING;
        Bukkit.broadcast(Text.info(joiners.size() + "人で拠点占領戦を始めます。マップを生成中…（拠点" + row.points() + "つ・" + row.mapSize() + "）"));
        long s = seed != null ? seed : random.nextLong();
        if (arena != null && !cfg().regenerateEachMatch && seed == null && arena.pointCount == row.points() && arena.sizeName.equals(row.mapSize())) {
            setupMatch(arena);
            return;
        }
        plugin.mapGenerator().generate(row.mapSize(), row.points(), s, a -> {
            if (phase != Phase.GENERATING) return;
            if (a == null) {
                Bukkit.broadcast(Text.err("マップの生成に失敗しました。"));
                phase = Phase.IDLE;
                players.clear();
                return;
            }
            setupMatch(a);
        });
    }

    private void assignTeams(List<Player> joiners) {
        players.clear();
        List<Player> rest = new ArrayList<>();
        int red = 0, blue = 0;
        for (Player p : joiners) {
            Team t = manualTeams.get(p.getUniqueId());
            if (t == null) { rest.add(p); continue; }
            players.put(p.getUniqueId(), new GamePlayer(p, t));
            if (t == Team.RED) red++; else blue++;
        }
        Collections.shuffle(rest, random);
        for (Player p : rest) {
            Team t = red <= blue ? Team.RED : Team.BLUE;
            if (red == blue) t = random.nextBoolean() ? Team.RED : Team.BLUE;
            players.put(p.getUniqueId(), new GamePlayer(p, t));
            if (t == Team.RED) red++; else blue++;
        }
    }

    private void setupMatch(Arena a) {
        this.arena = a;
        points.clear();
        for (Arena.PointSpec ps : a.points) {
            CapturePoint cp = new CapturePoint(ps.name(), ps.center(), cfg().captureRadius);
            cp.ring.addAll(ps.ring());
            points.add(cp);
            paintPoint(cp);
        }
        tick = 0;
        hud.setup();
        for (GamePlayer gp : players.values()) {
            Player p = gp.player();
            if (p == null) continue;
            prepareBody(p);
            p.teleport(spawnLocation(gp.team, "base"));
            p.setGameMode(GameMode.ADVENTURE);
            hud.attach(p, gp.team);
            p.showTitle(Title.title(Component.text(gp.team.label + "チーム", gp.team.text),
                    Component.text("キャラを選んでください", NamedTextColor.GRAY), times(5, 50, 10)));
        }
        for (UUID id : spectators) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) attachSpectator(p);
        }
        phase = Phase.PICKING;
        phaseEndsAt = tick + cfg().pickSeconds * 20;
        for (GamePlayer gp : players.values()) {
            Player p = gp.player();
            if (p != null) plugin.characterMenu().open(p);
        }
        if (loop == null) loop = Bukkit.getScheduler().runTaskTimer(plugin, this::loop, 1L, 1L);
    }

    public void attachSpectator(Player p) {
        if (arena == null) return;
        p.setGameMode(GameMode.SPECTATOR);
        p.teleport(arena.spectatorSpot);
        hud.attach(p, null);
    }

    // ------------------------------------------------------------------ キャラ選択

    public boolean taken(Team team, Arcana a, GamePlayer except) {
        for (GamePlayer o : players.values()) if (o != except && o.team == team && o.arcana == a) return true;
        return false;
    }

    public void pick(Player p, Arcana a) {
        GamePlayer gp = get(p);
        if (gp == null) { p.sendMessage(Text.err("試合に参加していません。")); return; }
        boolean swapInBase = gp.state == GamePlayer.State.ALIVE && phase == Phase.RUNNING;
        if (swapInBase && !inOwnBase(gp)) {
            p.sendMessage(Text.err("試合中にキャラを変えられるのは、自陣にいる間か復活待ちの間だけです。"));
            return;
        }
        if (taken(gp.team, a, gp)) {
            p.sendMessage(Text.err(a.displayName + "は味方がもう選んでいます。"));
            Fx.sound(p, Sound.BLOCK_NOTE_BLOCK_BASS, 1, 0.6f);
            return;
        }
        boolean changed = gp.arcana != a;
        gp.arcana = a;
        if (changed) gp.ult = Math.min(gp.ult, cfg().ultNeeded * 0.5); // キャラを変えたらウルトは半分まで
        p.sendMessage(Text.info(a.title() + "（" + a.role.label + "）を選びました。"));
        Fx.sound(p, Sound.ITEM_BOOK_PAGE_TURN, 1, 1.2f);
        for (GamePlayer mate : team(gp.team)) {
            Player m = mate.player();
            if (m != null && m != p) m.sendMessage(Text.c("  " + p.getName() + " → " + a.title(), a.role.color));
        }
        if (phase == Phase.RUNNING && gp.state == GamePlayer.State.PICKING) respawn(gp);
        if (swapInBase && changed) {
            // その場で持ち替え。スキルのクールダウンは新しいキャラなので空にする
            gp.resetLife();
            gp.cooldownUntil[0] = gp.cooldownUntil[1] = 0;
            p.removePotionEffect(PotionEffectType.SLOWNESS);
            int arrows = arrows(p);
            equip(gp);
            int now = arrows(p);
            if (now < arrows) giveArrows(p, arrows - now);
            Fx.cast(p.getLocation(), org.bukkit.Color.fromRGB(a.role.color.value()), Sound.ITEM_ARMOR_EQUIP_CHAIN);
        }
        if (phase == Phase.PICKING) equipLobby(gp);
    }

    // ------------------------------------------------------------------ ループ

    private void loop() {
        if (phase == Phase.IDLE || phase == Phase.GENERATING) return;
        tick++;
        switch (phase) {
            case PICKING -> {
                keepInBase();
                if (tick % 20 == 0) hud.update();
                boolean all = players.values().stream().allMatch(g -> g.arcana != null);
                // 全員選び終わったら3秒で締め切る
                if (all && phaseEndsAt - tick > 60) phaseEndsAt = tick + 60;
                if (tick >= phaseEndsAt) beginCountdown();
            }
            case COUNTDOWN -> {
                keepInBase();
                if ((phaseEndsAt - tick) % 20 == 0) {
                    int s = (phaseEndsAt - tick) / 20;
                    for (Player p : audience()) {
                        if (s > 0) {
                            p.showTitle(Title.title(Component.text(s, NamedTextColor.GOLD), Component.empty(), times(0, 22, 0)));
                            Fx.sound(p, Sound.BLOCK_NOTE_BLOCK_HAT, 1, 1.4f);
                        }
                    }
                }
                if (tick >= phaseEndsAt) beginRunning();
            }
            case RUNNING -> runTick();
            case ENDING -> {
                if (tick >= phaseEndsAt) stop(null);
            }
            default -> {}
        }
        if (phase != Phase.IDLE) plugin.postFx().tick(players.values());
    }

    /** 生きていて自陣の中にいるか（自陣ならキャラを変えられる）。 */
    public boolean inOwnBase(GamePlayer gp) {
        Player p = gp.player();
        return p != null && arena != null && gp.alive() && arena.baseZones.get(gp.team).contains(p.getLocation().toVector());
    }

    private void keepInBase() {
        for (GamePlayer gp : players.values()) {
            Player p = gp.player();
            if (p == null || arena == null) continue;
            if (!arena.baseZones.get(gp.team).contains(p.getLocation().toVector())) {
                p.teleport(spawnLocation(gp.team, "base"));
            }
        }
    }

    private void beginCountdown() {
        for (GamePlayer gp : players.values()) {
            if (gp.arcana == null) gp.arcana = randomFree(gp.team);
            Player p = gp.player();
            if (p != null) {
                p.closeInventory();
                plugin.characterMenu().close(p);
                equip(gp);
            }
        }
        phase = Phase.COUNTDOWN;
        phaseEndsAt = tick + cfg().countdownSeconds * 20;
        Bukkit.broadcast(Text.info("まもなく開始。" + targetScore + "点先取か、" + (cfg().durationSeconds / 60) + "分で点が多い方の勝ち。"));
    }

    public Arcana randomFree(Team t) {
        List<Arcana> free = new ArrayList<>();
        for (Arcana a : Arcana.values()) if (!taken(t, a, null)) free.add(a);
        if (free.isEmpty()) return Arcana.values()[random.nextInt(Arcana.values().length)];
        return free.get(random.nextInt(free.size()));
    }

    private void beginRunning() {
        phase = Phase.RUNNING;
        for (GamePlayer gp : players.values()) {
            Player p = gp.player();
            if (p == null) continue;
            gp.state = GamePlayer.State.ALIVE;
            gp.invulnUntil = tick + cfg().spawnInvulnTicks;
            p.showTitle(Title.title(Component.text("開始！", NamedTextColor.GOLD),
                    Component.text("拠点を取って点を稼げ", NamedTextColor.YELLOW), times(0, 30, 10)));
            Fx.sound(p, Sound.EVENT_RAID_HORN, 0.6f, 1.2f);
        }
    }

    private void runTick() {
        Settings c = cfg();
        updatePoints();
        boolean second = tick % 20 == 0;
        for (GamePlayer gp : players.values()) {
            Player p = gp.player();
            if (p == null) continue;
            if (gp.state == GamePlayer.State.DEAD) {
                if (tick >= gp.respawnAt) respawn(gp);
                continue;
            }
            if (!gp.alive()) continue;
            Location loc = p.getLocation();
            if (loc.getY() < c.baseY - 12) { kill(gp, null, "奈落に落ちた"); continue; }
            CapturePoint at = pointAt(loc);
            if (at != null && at.owner == gp.team) {
                if (++gp.refillCounter >= c.ammoRefillTicks) {
                    gp.refillCounter = 0;
                    if (arrows(p) < c.arrowsOnSpawn) giveArrows(p, 1);
                }
                if (second && p.getHealth() < maxHealth(p)) heal(gp, c.healPerSecond);
            }
            boolean inBase = arena.baseZones.get(gp.team).contains(loc.toVector());
            if (inBase && !gp.wasInBase) {
                p.sendMessage(Text.info("自陣ではキャラを変えられます: ").append(
                        Component.text("[キャラ変更]", NamedTextColor.LIGHT_PURPLE)
                                .clickEvent(ClickEvent.callback(x -> plugin.characterMenu().open(p)))
                                .hoverEvent(HoverEvent.showText(Component.text("9キー（キャラカード）でも開けます")))));
            }
            gp.wasInBase = inBase;
            if (second) {
                BoundingBox enemyBase = arena.baseZones.get(gp.team.other());
                if (enemyBase.contains(loc.toVector())) {
                    damage(gp, null, c.baseIntruderDamage, "敵陣");
                    plugin.glyphHud().notice(p, Component.text("敵陣の中にいる！", NamedTextColor.RED));
                }
            }
            if (gp.sniperUntil > 0 && tick >= gp.sniperUntil) gp.sniperUntil = 0;
            plugin.passives().tickPlayer(gp, p, tick);
        }
        plugin.gadgets().tick();
        plugin.tempBlocks().tick();
        plugin.skillTicker().tick();
        plugin.vfx().tick();
        plugin.feed().tick();
        if (second) {
            timeLeft--;
            for (CapturePoint cp : points) {
                if (cp.owner != null) scores.merge(cp.owner, c.pointsPerSecond, Integer::sum);
            }
            if (tick % 200 == 0) arena.world.setTime(6000);
        }
        if (tick % c.actionbarInterval == 0) hud.actionbars();
        if (second || tick % 10 == 0) hud.update();
        int red = score(Team.RED), blue = score(Team.BLUE);
        if (red >= targetScore || blue >= targetScore) end(red >= blue ? Team.RED : Team.BLUE);
        else if (timeLeft <= 0) end(red == blue ? null : (red > blue ? Team.RED : Team.BLUE));
    }

    // ------------------------------------------------------------------ 拠点

    private void updatePoints() {
        Settings c = cfg();
        double baseRate = 1.0 / (c.captureSeconds * 20.0);
        for (CapturePoint cp : points) {
            int red = 0, blue = 0;
            double redPower = 0, bluePower = 0;
            List<GamePlayer> inside = new ArrayList<>();
            for (GamePlayer gp : players.values()) {
                if (!gp.alive()) continue;
                Player p = gp.player();
                if (p == null || !cp.contains(p.getLocation())) continue;
                inside.add(gp);
                double power = 1;
                if (plugin.gadgets().bannerBoost(gp)) power *= 2;
                if (gp.team == Team.RED) { red++; redPower += power; } else { blue++; bluePower += power; }
            }
            cp.redInside = red;
            cp.blueInside = blue;
            cp.contested = red > 0 && blue > 0;
            if (cp.lockdownUntil > tick) continue;
            if (cp.contested) continue;
            Team t = red > 0 ? Team.RED : blue > 0 ? Team.BLUE : null;
            if (t == null) {
                // 誰もいなければゆっくり戻る
                if (cp.progress > 0) cp.progress = Math.max(0, cp.progress - baseRate * 0.25);
                continue;
            }
            if (cp.jammedUntil > tick && cp.jammedTeam == t) continue;
            double power = Math.min(c.captureMaxCounted, t == Team.RED ? redPower : bluePower);
            double rate = baseRate * power;
            if (cp.owner == t) {
                if (cp.progress > 0) cp.progress = Math.max(0, cp.progress - rate);
                continue;
            }
            if (cp.progress > 0 && cp.progressTeam != t) {
                cp.progress = Math.max(0, cp.progress - rate);
                continue;
            }
            cp.progressTeam = t;
            cp.progress += rate;
            for (GamePlayer gp : inside) {
                if (gp.team != t) continue;
                addUlt(gp, c.ultPerCaptureSecond / 20.0);
            }
            if (cp.progress >= 1) {
                Team prev = cp.owner;
                cp.owner = t;
                cp.progress = 0;
                cp.progressTeam = null;
                paintPoint(cp);
                for (GamePlayer gp : inside) if (gp.team == t) { gp.captures++; addUlt(gp, c.ultPerCaptureComplete); }
                announceCapture(cp, t, prev);
            }
        }
    }

    private void paintPoint(CapturePoint cp) {
        BlockData data = cp.owner == null ? cfg().block("point-neutral", Material.WHITE_CONCRETE)
                : cp.owner == Team.RED ? cfg().block("point-red", Material.RED_CONCRETE)
                : cfg().block("point-blue", Material.BLUE_CONCRETE);
        for (var b : cp.ring) b.setBlockData(data, false);
    }

    private void announceCapture(CapturePoint cp, Team t, Team prev) {
        Fx.dust(cp.center.clone().add(0, 2, 0), t.color, 2.5f, 60, 2.5);
        for (Player p : audience()) {
            GamePlayer gp = get(p);
            boolean ours = gp != null && gp.team == t;
            boolean lost = gp != null && gp.team == prev;
            Component sub = Component.text("拠点" + cp.name + "を" + t.label + "チームが占領", t.text);
            Component main = gp == null ? Component.text("拠点" + cp.name, t.text)
                    : ours ? Component.text("拠点" + cp.name + " 確保", NamedTextColor.GREEN)
                    : lost ? Component.text("拠点" + cp.name + " を奪われた", NamedTextColor.RED)
                    : Component.text("拠点" + cp.name + " 敵が確保", NamedTextColor.RED);
            p.showTitle(Title.title(Component.empty(), main, times(0, 30, 10)));
            p.sendMessage(Text.PREFIX.append(sub));
            Fx.sound(p, ours ? Sound.BLOCK_BEACON_ACTIVATE : Sound.BLOCK_BEACON_DEACTIVATE, 0.8f, 1.2f);
        }
    }

    // ------------------------------------------------------------------ ダメージと死亡

    public double maxHealth(Player p) {
        AttributeInstance a = p.getAttribute(Attribute.MAX_HEALTH);
        return a == null ? 20 : a.getValue();
    }

    public void heal(GamePlayer gp, double amount) {
        Player p = gp.player();
        if (p == null || !gp.alive() || amount <= 0) return;
        if (gp.antiHealUntil > tick) return;
        p.setHealth(Math.min(maxHealth(p), p.getHealth() + amount));
    }

    /**
     * ダメージの入口。バニラ計算は使わず固定値で減らす。
     * @return 実際に入ったか
     */
    public boolean damage(GamePlayer victim, GamePlayer attacker, double amount, String cause) {
        return damage(victim, attacker, amount, cause, null);
    }

    public boolean damage(GamePlayer victim, GamePlayer attacker, double amount, String cause, Vector knock) {
        if (!running() || victim == null || !victim.alive() || amount <= 0) return false;
        if (attacker != null && attacker != victim && attacker.team == victim.team) return false;
        if (tick < victim.invulnUntil) return false;
        Player p = victim.player();
        if (p == null) return false;
        if (victim.damageReductionUntil > tick) amount *= (1 - victim.damageReduction);
        amount = plugin.passives().incoming(victim, attacker, amount);
        if (amount <= 0) return false;
        if (victim.shield > 0 && victim.shieldUntil > tick) {
            double absorbed = Math.min(victim.shield, amount);
            victim.shield -= absorbed;
            amount -= absorbed;
            Fx.sound(p.getLocation(), Sound.ITEM_SHIELD_BLOCK, 0.8f, 1.4f);
            if (amount <= 0.001) {
                if (attacker != null && attacker != victim) {
                    victim.lastAttacker = attacker.id;
                    victim.lastAttackedTick = tick;
                    addUlt(attacker, absorbed * cfg().ultPerDamage);
                }
                marker(attacker, victim, 0);
                return true;
            }
        }
        if (attacker != null && attacker != victim) {
            victim.lastAttacker = attacker.id;
            victim.lastAttackedTick = tick;
            attacker.damageDealt += amount;
            victim.hitBy.put(attacker.id, tick);
            addUlt(attacker, amount * cfg().ultPerDamage);
        }
        double hp = p.getHealth() - amount;
        if (hp <= 0.001) {
            GamePlayer killer = attacker;
            if (killer == null && victim.lastAttacker != null && tick - victim.lastAttackedTick < 200) killer = get(victim.lastAttacker);
            kill(victim, killer == victim ? null : killer, cause);
            marker(attacker, victim, 2);
            return true;
        }
        marker(attacker, victim, "ヘッドショット".equals(cause) ? 1 : 0);
        p.setHealth(hp);
        p.playHurtAnimation(0);
        Fx.sound(p.getLocation(), Sound.ENTITY_PLAYER_HURT, 0.8f, 1f);
        if (knock != null) p.setVelocity(p.getVelocity().add(knock));
        return true;
    }

    /** 撃った人の照準に出すヒットマーカー（リソースパックがあるとき）。 */
    private void marker(GamePlayer attacker, GamePlayer victim, int kind) {
        if (!cfg().modelsEnabled || attacker == null || attacker == victim) return;
        Player ap = attacker.player();
        if (ap == null) return;
        ap.showTitle(Title.title(Component.empty(), plugin.glyphHud().marker(kind), times(0, kind == 2 ? 8 : 4, 4)));
    }

    public void kill(GamePlayer victim, GamePlayer killer, String cause) {
        Player p = victim.player();
        if (p == null || !victim.alive()) return;
        victim.state = GamePlayer.State.DEAD;
        victim.deaths++;
        victim.deathLoc = p.getLocation();
        victim.deathTick = tick;
        victim.resetLife();
        int wait = respawnSeconds;
        int mine = team(victim.team).size(), theirs = team(victim.team.other()).size();
        if (mine < theirs) wait = Math.max(1, wait - cfg().underdogBonusSeconds);
        victim.respawnAt = tick + wait * 20;
        victim.spawnChoice = null;
        Location at = p.getLocation();
        Fx.burst(at.clone().add(0, 1, 0), org.bukkit.Particle.CLOUD, 20, 0.3, 0.05);
        Fx.dust(at.clone().add(0, 1, 0), victim.team.color, 1.5f, 25, 0.4);
        for (PotionEffect e : p.getActivePotionEffects()) p.removePotionEffect(e.getType());
        p.setGameMode(GameMode.SPECTATOR);
        p.teleport(at.clone().add(0, 3, 0));
        p.getInventory().clear();
        Component feed;
        for (var en : victim.hitBy.entrySet()) {
            if (tick - en.getValue() > 200 || (killer != null && en.getKey().equals(killer.id))) continue;
            GamePlayer helper = get(en.getKey());
            if (helper != null && helper.team != victim.team) helper.assists++;
        }
        victim.hitBy.clear();
        if (killer != null) {
            killer.kills++;
            plugin.passives().onKill(killer);
            Player kp = killer.player();
            if (kp != null) {
                Fx.sound(kp, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1, 0.8f);
                plugin.glyphHud().notice(kp, Component.text("撃破 " + p.getName(), NamedTextColor.GOLD));
            }
            feed = Component.text(killer.name, killer.team.text).append(Component.text(" ➶ ", NamedTextColor.GRAY))
                    .append(Component.text(p.getName(), victim.team.text)).append(Component.text("（" + cause + "）", NamedTextColor.DARK_GRAY));
        } else {
            feed = Component.text(p.getName(), victim.team.text).append(Component.text(" が倒れた（" + cause + "）", NamedTextColor.GRAY));
        }
        if (!cfg().modelsEnabled) for (Player a : audience()) a.sendMessage(feed); // パックがあれば右上のキルログに出る
        plugin.feed().kill(killer, victim, cause);
        p.showTitle(Title.title(Component.text("倒された", NamedTextColor.RED),
                Component.text(wait + "秒後に復活", NamedTextColor.GRAY), times(0, 40, 10)));
        sendRespawnOptions(victim);
    }

    /** 復活待ちの間に、復活場所とキャラ変更をチャットのボタンで選ばせる。 */
    public void sendRespawnOptions(GamePlayer gp) {
        Player p = gp.player();
        if (p == null) return;
        Component line = Text.PREFIX.append(Component.text("復活場所: ", NamedTextColor.GRAY));
        line = line.append(choice(gp, "base", "自陣"));
        for (CapturePoint cp : points) {
            if (cp.owner == gp.team) line = line.append(Component.space()).append(choice(gp, cp.name, "拠点" + cp.name));
        }
        if (plugin.gadgets().flagOf(gp.team) != null) line = line.append(Component.space()).append(choice(gp, "flag", "前線の旗"));
        line = line.append(Component.text("   "))
                .append(Component.text("[キャラ変更]", NamedTextColor.LIGHT_PURPLE).decorate(TextDecoration.BOLD)
                        .clickEvent(ClickEvent.callback(a -> plugin.characterMenu().open(p)))
                        .hoverEvent(HoverEvent.showText(Component.text("復活までにキャラを選び直す"))));
        p.sendMessage(line);
    }

    private Component choice(GamePlayer gp, String key, String label) {
        return Component.text("[" + label + "]", NamedTextColor.AQUA)
                .clickEvent(ClickEvent.callback(a -> {
                    gp.spawnChoice = key;
                    if (a instanceof Player pl) pl.sendMessage(Text.info(label + "から復活します。"));
                }))
                .hoverEvent(HoverEvent.showText(Component.text(label + "から復活")));
    }

    public void respawnNow(GamePlayer gp) {
        if (gp.state == GamePlayer.State.DEAD) gp.respawnAt = tick;
    }

    public void respawn(GamePlayer gp) {
        respawn(gp, null);
    }

    /** at を渡すとその場所で復活（節制の蘇生）。 */
    public void respawn(GamePlayer gp, Location at) {
        Player p = gp.player();
        if (p == null) return;
        if (gp.arcana == null) gp.arcana = randomFree(gp.team);
        Location loc = at != null ? at : spawnLocation(gp.team, gp.spawnChoice);
        gp.state = GamePlayer.State.ALIVE;
        gp.resetLife();
        gp.invulnUntil = tick + cfg().spawnInvulnTicks;
        prepareBody(p);
        p.teleport(loc);
        p.setGameMode(GameMode.ADVENTURE);
        equip(gp);
        Fx.sound(p, Sound.ITEM_ARMOR_EQUIP_GENERIC, 1, 1.3f);
    }

    public Location spawnLocation(Team team, String choice) {
        if ("flag".equals(choice)) {
            Gadget flag = plugin.gadgets().flagOf(team);
            if (flag != null && aliveNear(flag.location, cfg().safeSpawnRadius * 0.6, team.other()).isEmpty()) {
                Location l = flag.location.clone().add(0, 0.1, 0);
                plugin.gadgets().remove(flag, false);
                return l;
            }
        }
        if (choice != null && !"base".equals(choice)) {
            for (CapturePoint cp : points) {
                if (!cp.name.equals(choice) || cp.owner != team) continue;
                if (!aliveNear(cp.center, cfg().safeSpawnRadius, team.other()).isEmpty()) break;
                double a = random.nextDouble() * Math.PI * 2;
                Location l = cp.center.clone().add(Math.cos(a) * 2, 0.1, Math.sin(a) * 2);
                l.setYaw(team == Team.RED ? -90 : 90);
                return l;
            }
        }
        Location base = arena.spawns.get(team).clone();
        base.add(random.nextDouble() * 4 - 2, 0, random.nextDouble() * 4 - 2);
        return base;
    }

    private void prepareBody(Player p) {
        AttributeInstance a = p.getAttribute(Attribute.MAX_HEALTH);
        if (a != null) a.setBaseValue(cfg().maxHealth);
        p.setHealth(cfg().maxHealth);
        p.setFoodLevel(20);
        p.setSaturation(20);
        p.setFireTicks(0);
        p.setFallDistance(0);
        p.setMaximumNoDamageTicks(0);
        p.setNoDamageTicks(0);
        for (PotionEffect e : p.getActivePotionEffects()) p.removePotionEffect(e.getType());
        p.getInventory().clear();
    }

    // ------------------------------------------------------------------ 装備

    public void equip(GamePlayer gp) {
        Player p = gp.player();
        if (p == null || gp.arcana == null) return;
        var inv = p.getInventory();
        inv.clear();
        inv.setItem(0, plugin.items().bow());
        Skill s1 = plugin.skills().get(gp.arcana.skill1), s2 = plugin.skills().get(gp.arcana.skill2), u = plugin.skills().get(gp.arcana.ult);
        inv.setItem(1, plugin.items().skillIcon(s1, "左クリック"));
        inv.setItem(2, plugin.items().skillIcon(s2, "Q"));
        inv.setItem(3, plugin.items().skillIcon(u, "F（ウルト）"));
        for (int i = 4; i < 8; i++) inv.setItem(i, plugin.items().filler());
        inv.setItem(8, plugin.items().characterCard(gp.arcana));
        giveArrows(p, cfg().arrowsOnSpawn);
        inv.setHeldItemSlot(0);
    }

    private void equipLobby(GamePlayer gp) {
        Player p = gp.player();
        if (p == null) return;
        p.getInventory().clear();
        p.getInventory().setItem(4, plugin.items().characterCard(gp.arcana));
    }

    public int arrows(Player p) {
        int n = 0;
        for (var it : p.getInventory().getStorageContents()) if (it != null && it.getType() == Material.ARROW) n += it.getAmount();
        return n;
    }

    public void giveArrows(Player p, int n) {
        int room = cfg().maxArrows - arrows(p);
        n = Math.min(n, room);
        if (n <= 0) return;
        var it = new org.bukkit.inventory.ItemStack(Material.ARROW, n);
        var left = p.getInventory().addItem(it);
        if (left.isEmpty()) return;
        // 空きがなければ詰め直す
        p.getInventory().setItem(9, new org.bukkit.inventory.ItemStack(Material.ARROW, Math.min(64, arrows(p) + n)));
    }

    public void fillArrows(Player p) {
        giveArrows(p, cfg().maxArrows);
    }

    // ------------------------------------------------------------------ ウルト

    public void addUlt(GamePlayer gp, double v) {
        double before = gp.ult;
        gp.ult = Math.min(cfg().ultNeeded, gp.ult + v);
        if (before < cfg().ultNeeded && gp.ult >= cfg().ultNeeded) {
            Player p = gp.player();
            if (p != null) {
                p.showTitle(Title.title(Component.empty(), Component.text("ウルト準備完了  [F]", NamedTextColor.GOLD), times(0, 20, 10)));
                Fx.sound(p, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1, 1.5f);
            }
        }
    }

    public boolean ultReady(GamePlayer gp) {
        return gp.ult >= cfg().ultNeeded;
    }

    // ------------------------------------------------------------------ 位置バレ

    /** 敵を光らせる（バレた側にも通知する）。 */
    public void reveal(GamePlayer target, int ticks, String by) {
        Player p = target.player();
        if (p == null || !target.alive()) return;
        if (plugin.passives().hidden(target)) return;
        p.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, ticks, 0, false, false, true));
        plugin.glyphHud().notice(p, Component.text("⚠ 位置がバレた（" + by + "）", NamedTextColor.RED));
        Fx.sound(p, Sound.BLOCK_NOTE_BLOCK_PLING, 0.7f, 0.5f);
    }

    public void alertTeam(Team team, Component msg, Location at) {
        for (GamePlayer gp : team(team)) {
            Player p = gp.player();
            if (p == null) continue;
            plugin.glyphHud().notice(p, msg);
            Fx.sound(p, Sound.BLOCK_NOTE_BLOCK_BELL, 0.8f, 1.6f);
        }
    }

    // ------------------------------------------------------------------ 終了

    private void end(Team winner) {
        phase = Phase.ENDING;
        phaseEndsAt = tick + cfg().endSeconds * 20;
        Component result = winner == null ? Component.text("引き分け", NamedTextColor.WHITE)
                : Component.text(winner.label + "チームの勝利", winner.text);
        Component score = Component.text(score(Team.RED) + " - " + score(Team.BLUE), NamedTextColor.GRAY);
        for (Player p : audience()) {
            p.showTitle(Title.title(result, score, times(10, 100, 20)));
            GamePlayer gp = get(p);
            Fx.sound(p, gp != null && gp.team == winner ? Sound.UI_TOAST_CHALLENGE_COMPLETE : Sound.ENTITY_WITHER_DEATH, 0.6f, 1f);
        }
        Bukkit.broadcast(Text.PREFIX.append(result).append(Component.text("  " , NamedTextColor.GRAY)).append(score));
        List<GamePlayer> ranking = new ArrayList<>(players.values());
        ranking.sort((a, b) -> Double.compare(b.kills * 100 + b.damageDealt, a.kills * 100 + a.damageDealt));
        for (GamePlayer gp : ranking) {
            Bukkit.broadcast(Component.text(String.format("  %s %s  %dキル %dデス 占領%d 与ダメ%.0f",
                    gp.arcana == null ? "-" : gp.arcana.displayName, gp.name, gp.kills, gp.deaths, gp.captures, gp.damageDealt), gp.team.text));
        }
        for (GamePlayer gp : players.values()) {
            Player p = gp.player();
            if (p != null && gp.alive()) {
                p.getInventory().clear();
                gp.invulnUntil = Integer.MAX_VALUE;
            }
        }
        plugin.gadgets().clear();
        plugin.tempBlocks().restoreAll();
        plugin.skillTicker().clear();
        plugin.vfx().clear();
        plugin.feed().clear();
    }

    public void stop(CommandSender by) {
        if (phase == Phase.IDLE) {
            if (by != null) by.sendMessage(Text.err("試合はありません。"));
            return;
        }
        phase = Phase.IDLE;
        plugin.gadgets().clear();
        plugin.tempBlocks().restoreAll();
        plugin.skillTicker().clear();
        plugin.vfx().clear();
        plugin.feed().clear();
        removeStrayArrows();
        Location lobby = plugin.lobby();
        for (Player p : audience()) {
            hud.detach(p);
            plugin.postFx().clear(p);
            for (PotionEffect e : p.getActivePotionEffects()) p.removePotionEffect(e.getType());
            p.getInventory().clear();
            AttributeInstance a = p.getAttribute(Attribute.MAX_HEALTH);
            if (a != null) a.setBaseValue(20);
            p.setHealth(20);
            p.setMaximumNoDamageTicks(20);
            p.setGameMode(GameMode.ADVENTURE);
            if (lobby != null) p.teleport(lobby);
        }
        hud.teardown();
        players.clear();
        for (CapturePoint cp : points) { cp.owner = null; cp.progress = 0; paintPoint(cp); }
        points.clear();
        if (by != null) Bukkit.broadcast(Text.info("試合を終了しました。"));
    }

    private void removeStrayArrows() {
        if (arena == null) return;
        for (AbstractArrow a : arena.world.getEntitiesByClass(AbstractArrow.class)) a.remove();
    }

    // ------------------------------------------------------------------ 参加・退出

    public void onJoin(Player p) {
        if (!inMatch()) return;
        if (spectators.contains(p.getUniqueId())) { attachSpectator(p); return; }
        GamePlayer gp = players.get(p.getUniqueId());
        if (gp == null) {
            int red = team(Team.RED).size(), blue = team(Team.BLUE).size();
            Team t = manualTeams.getOrDefault(p.getUniqueId(), red <= blue ? Team.RED : Team.BLUE);
            gp = new GamePlayer(p, t);
            players.put(p.getUniqueId(), gp);
        }
        hud.attach(p, gp.team);
        if (phase == Phase.RUNNING) {
            gp.state = GamePlayer.State.PICKING;
            p.setGameMode(GameMode.SPECTATOR);
            p.teleport(arena.spawns.get(gp.team).clone().add(0, 4, 0));
            p.sendMessage(Text.info(gp.team.label + "チームで途中参加します。キャラを選ぶと出撃します。"));
            plugin.characterMenu().open(p);
        } else if (phase == Phase.PICKING || phase == Phase.COUNTDOWN) {
            prepareBody(p);
            p.setGameMode(GameMode.ADVENTURE);
            p.teleport(spawnLocation(gp.team, "base"));
            if (phase == Phase.PICKING) plugin.characterMenu().open(p);
            else { if (gp.arcana == null) gp.arcana = randomFree(gp.team); equip(gp); }
        }
    }

    public void onQuit(Player p) {
        GamePlayer gp = players.get(p.getUniqueId());
        if (gp != null && inMatch()) {
            players.remove(p.getUniqueId());
            plugin.gadgets().removeOwnedBy(gp.id);
        }
        hud.detach(p);
    }

    public List<Player> audience() {
        List<Player> out = new ArrayList<>();
        for (GamePlayer gp : players.values()) { Player p = gp.player(); if (p != null) out.add(p); }
        for (UUID id : spectators) { Player p = Bukkit.getPlayer(id); if (p != null) out.add(p); }
        return out;
    }

    public void shutdown() {
        if (phase != Phase.IDLE) stop(null);
        if (loop != null) loop.cancel();
        loop = null;
    }

    public static Title.Times times(int inTicks, int stayTicks, int outTicks) {
        return Title.Times.times(Duration.ofMillis(inTicks * 50L), Duration.ofMillis(stayTicks * 50L), Duration.ofMillis(outTicks * 50L));
    }

    public World world() {
        return arena == null ? null : arena.world;
    }
}

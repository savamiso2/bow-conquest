package io.github.savamiso2.bowheist.game;

import io.github.savamiso2.bowheist.BowHeistPlugin;
import io.github.savamiso2.bowheist.K;
import io.github.savamiso2.bowheist.Settings;
import io.github.savamiso2.bowheist.hud.Feed;
import io.github.savamiso2.bowheist.hud.Glyph;
import io.github.savamiso2.bowheist.hud.Hud;
import io.github.savamiso2.bowheist.hud.ResultHud;
import io.github.savamiso2.bowheist.hud.PostFx;
import io.github.savamiso2.bowheist.hud.Sfx;
import io.github.savamiso2.bowheist.hud.Titles;
import io.github.savamiso2.bowheist.loot.BigLoot;
import io.github.savamiso2.bowheist.loot.Items;
import io.github.savamiso2.bowheist.loot.LootManager;
import io.github.savamiso2.bowheist.world.Dungeon;
import io.github.savamiso2.bowheist.world.Floor;
import io.github.savamiso2.bowheist.world.HandMap;
import io.github.savamiso2.bowheist.world.VoidGenerator;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * 試合の進行。装備選択 → ラウンド（×3）→ 結果。
 * 戦利品を物理で運び、自分のチームの搬入口に置くと得点。搬入口はチームごとに1つで、時間で自陣の別の場所へ移る。
 * 倒れると頭になり、味方が頭を搬入口へ運ぶか、搬入口が移ったときに復活する。
 * ボイスは Simple Voice Chat の近接ボイスだけを前提にしている（倒れている間は頭の位置から話せる）。
 */
public final class Match {
    public enum Phase { IDLE, LOADOUT, ROUND, RESULT }

    public static final int ROUNDS = 3;
    public static final int SLOT_ARROWS = 9;
    private static final NamespacedKey CARRY_SPEED = new NamespacedKey(K.NS, "carry_speed");
    private static final NamespacedKey CARRY_JUMP = new NamespacedKey(K.NS, "carry_jump");
    public static final int MAX_PER_TEAM = 3;
    public static final int RELOAD_TICKS = 50;

    private final BowHeistPlugin plugin;
    private final Map<UUID, Raider> raiders = new LinkedHashMap<>();
    /** /heist leave した人（自動振り分けに入れない。観戦・進行役用）。 */
    private final Set<UUID> optedOut = new HashSet<>();
    private final Map<Side, Integer> vault = new EnumMap<>(Side.class);
    private final Map<Side, Integer> active = new EnumMap<>(Side.class);
    private final Map<Side, Integer> next = new EnumMap<>(Side.class);
    private final LootManager loot = new LootManager(this);
    private final PostFx fx = new PostFx();
    private final List<Smoke> smokes = new ArrayList<>();
    private final Feed feed = new Feed();
    private final Random rnd = new Random();
    private final PadBeams beams;
    /** この試合で運び込んだ物（結果画面で積む）。 */
    private final Map<Side, List<LootPile.Take>> takes = new java.util.EnumMap<>(Side.class);
    /** 各ラウンドを多く運んだ側（1 赤 / -1 青 / 0 同じか記録なし）と、今のラウンドが始まった時の金庫。 */
    private final int[] roundWins = new int[ROUNDS], roundFrom = new int[2];
    /** 結果画面の順位と、順位の板を出す tick。 */
    private final List<Raider> ranking = new ArrayList<>();
    private int boardAt;
    private Phase phase = Phase.IDLE;
    private int tick, phaseStart, phaseEnd, round;
    private int moveAt;
    private int reinforced;
    private Floor[] floors;
    private World world;

    /** ロビーの練習場（game/Practice.java）。得点も倒れることもない、終わらないラウンドとして動かす。 */
    final boolean practice;

    public Match(BowHeistPlugin plugin) {
        this(plugin, false);
    }

    Match(BowHeistPlugin plugin, boolean practice) {
        this.plugin = plugin;
        this.practice = practice;
        this.beams = new PadBeams(plugin);
    }

    // ------------------------------------------------------------------ 練習場

    /** 練習場を開く。搬入口は f の先頭の1つで、いつも開いている。 */
    void openPractice(Floor f) {
        world = f.world;
        floors = new Floor[]{f};
        round = 0;
        phase = Phase.ROUND;
        phaseEnd = moveAt = Integer.MAX_VALUE;
        for (Side s : Side.values()) active.put(s, 0);
        showPad(f.exits.getFirst(), Dungeon.PadState.OPEN);
    }

    /** チュートリアルで物や頭が運び込まれた時に呼ぶ。 */
    java.util.function.Consumer<BigLoot> onDeposit = b -> {};

    /** 開いている搬入口を i 番目だけにする。-1 なら全部閉じる。 */
    void practicePad(int i) {
        Floor f = floor();
        Integer old = active.get(Side.RED);
        if (old != null) showPad(f.exits.get(old), Dungeon.PadState.CLOSED);
        active.clear();
        if (i < 0) return;
        for (Side s : Side.values()) active.put(s, i);
        showPad(f.exits.get(i), Dungeon.PadState.OPEN);
    }

    /** 練習場を閉じる。中の人は体に戻し、持っている物を離させる。 */
    void closePractice() {
        if (phase == Phase.IDLE) return;
        for (UUID id : new ArrayList<>(raiders.keySet())) exitPractice(id);
        loot.clear();
        clearSmoke();
        endEvent(true);
        beams.clear();
        phase = Phase.IDLE;
    }

    void enterPractice(Player p, Side side) {
        Raider r = new Raider(p.getUniqueId(), side);
        r.state = Raider.State.ALIVE;
        r.loadout.clear();
        r.loadout.addAll(List.of(Arrow.SPECIAL)); // 練習場では特殊矢を全部試せる
        r.refill(true);
        r.sneaking = true; // しゃがんだまま入った人が、すぐ頭にならないように
        r.lastHealth = p.getHealth();
        raiders.put(r.id, r);
        kit(p, r);
        showFeed(p);
    }

    /** 練習場にいる全員の右上に、チームに入った知らせを出す。 */
    void joined(Player p, Side side) {
        feed.joined(tick, p.getUniqueId(), p.getName(), side);
    }

    /** ランダムチームで決まったチームを、本人の右上に出す。 */
    void assigned(Player p, Side side) {
        feed.assigned(tick, p.getUniqueId(), p.getName(), side);
    }

    void exitPractice(UUID id) {
        Raider r = raiders.remove(id);
        if (r == null) return;
        Player p = r.player();
        BossBar bar = feedBars.remove(id);
        if (bar != null && p != null) p.hideBossBar(bar);
        if (r.carrying != null) dropCarry(p, r);
        BigLoot h = r.head;
        if (h != null) loot.remove(h);
        cam.free(id);
        lowSent.remove(id);
        if (p == null) return;
        if (h != null) {
            p.teleport(floor().spawn.get(r.side));
            p.setGameMode(GameMode.ADVENTURE);
        }
        fx.clear(p);
        carrySlow(p, null);
        p.getInventory().clear();
    }

    private void practiceTick() {
        Floor f = floor();
        playersTick(f);
        smokeTick();
        loot.tick(tick);
        loot.mark(raiders.values(), this::aiming, tick);
        padDeposits(f);
        feedHud();
    }

    // ------------------------------------------------------------------ accessors

    public Phase phase() { return phase; }
    public int tick() { return tick; }
    public LootManager loot() { return loot; }
    public PostFx fx() { return fx; }
    public boolean running() { return phase != Phase.IDLE; }
    public int vault(Side s) { return vault.getOrDefault(s, 0); }
    public Collection<Raider> raiders() { return raiders.values(); }
    public Settings settings() { return plugin.settings(); }
    public BowHeistPlugin plugin() { return plugin; }

    public Raider raider(Player p) {
        return p == null ? null : raiders.get(p.getUniqueId());
    }

    private Settings s() {
        return plugin.settings();
    }

    private Floor floor() {
        return floors[round];
    }

    /** 今のラウンド（0〜2）。戦利品の値段の倍率に使う。 */
    public int round() {
        return round;
    }

    // ------------------------------------------------------------------ teams

    public void join(Player p, Side side) {
        optedOut.remove(p.getUniqueId());
        Raider r = raiders.get(p.getUniqueId());
        if (r == null) {
            r = new Raider(p.getUniqueId(), side);
            raiders.put(p.getUniqueId(), r);
        } else r.side = side;
        team(side).addEntry(p.getName());
    }

    public void leave(Player p) {
        optedOut.add(p.getUniqueId());
        p.sendMessage(Component.text("参加をやめました（自動のチーム分けにも入りません）", NamedTextColor.GRAY));
        Raider r = raiders.remove(p.getUniqueId());
        if (r != null) {
            if (r.carrying != null) loot.release(r.carrying, p.getUniqueId());
            if (r.head != null) loot.remove(r.head);
            for (Side s : Side.values()) team(s).removeEntry(p.getName());
            if (plugin.lobby() == null || !plugin.lobby().in(p)) reset(p);
        }
    }

    /** チームに入っていないオンラインの人を、人数が少ない方へ入れる。 */
    public void autoTeams() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (raiders.containsKey(p.getUniqueId()) || optedOut.contains(p.getUniqueId())) continue;
            long red = raiders.values().stream().filter(r -> r.side == Side.RED).count();
            long blue = raiders.size() - red;
            join(p, red <= blue ? Side.RED : Side.BLUE);
        }
    }

    /** オンラインの全員（参加をやめた人は除く）を、くじ引きで同じ人数の2チームに分け直す。奇数なら、多くなる側もくじ引き。 */
    public List<Player> shuffleTeams() {
        List<Player> all = new ArrayList<>(Bukkit.getOnlinePlayers());
        all.removeIf(p -> optedOut.contains(p.getUniqueId()));
        java.util.Collections.shuffle(all);
        Side first = java.util.concurrent.ThreadLocalRandom.current().nextBoolean() ? Side.RED : Side.BLUE;
        for (int i = 0; i < all.size(); i++) join(all.get(i), i % 2 == 0 ? first : first.other());
        return all;
    }

    private Team team(Side side) {
        Scoreboard sb = Bukkit.getScoreboardManager().getMainScoreboard();
        String name = "bh_" + side.name().toLowerCase();
        Team t = sb.getTeam(name);
        if (t == null) {
            t = sb.registerNewTeam(name);
            t.color(side.named);
            t.setAllowFriendlyFire(false);
            t.setCanSeeFriendlyInvisibles(true);
        }
        // 敵の名札は壁や煙ごしにも見えてしまうので、味方の分だけ出す
        if (t.getOption(Team.Option.NAME_TAG_VISIBILITY) != Team.OptionStatus.FOR_OTHER_TEAMS) t.setOption(Team.Option.NAME_TAG_VISIBILITY, Team.OptionStatus.FOR_OTHER_TEAMS);
        return t;
    }

    // ------------------------------------------------------------------ flow

    public String start() {
        if (running()) return "もう試合中です";
        autoTeams();
        if (raiders.isEmpty()) return "参加者がいません";
        world = Bukkit.getWorld(s().worldName);
        if (world == null) {
            world = new WorldCreator(s().worldName).generator(new VoidGenerator()).generateStructures(false).createWorld();
        }
        world.setGameRule(GameRules.ADVANCE_TIME, false);
        world.setGameRule(GameRules.ADVANCE_WEATHER, false);
        world.setGameRule(GameRules.SPAWN_MOBS, false);
        world.setGameRule(GameRules.SPAWN_MONSTERS, false);
        world.setGameRule(GameRules.NATURAL_HEALTH_REGENERATION, false);
        world.setGameRule(GameRules.SHOW_ADVANCEMENT_MESSAGES, false);
        world.setGameRule(GameRules.SHOW_DEATH_MESSAGES, false);
        world.setGameRule(GameRules.KEEP_INVENTORY, true);
        world.setGameRule(GameRules.IMMEDIATE_RESPAWN, true);
        world.setGameRule(GameRules.MOB_GRIEFING, false);
        world.setGameRule(GameRules.LOCATOR_BAR, false);
        world.setGameRule(GameRules.RANDOM_TICK_SPEED, 0); // つたや花が育って形が変わらないように
        world.setTime(6000); // 天井の穴から昼の光が落ちる。穴のない層には影響しない
        if (plugin.lobby() != null) plugin.lobby().closePractice();
        // 1層・2層・3層はそれぞれ決まったマップ（シード固定）。戦利品の場所と種類は毎回ランダム
        floors = new Floor[ROUNDS];
        for (int i = 0; i < ROUNDS; i++) {
            long seed = s().mapSeeds[i] != 0 ? s().mapSeeds[i] : System.nanoTime() + i;
            floors[i] = s().handMap ? HandMap.build(world, i, "layer" + (i + 1)) : null; // 手作りがある層だけ
            if (floors[i] == null) floors[i] = new Dungeon(world, seed).build(i);
        }
        // 広いマップでは、誰からも遠い所のチャンクが外れて戦利品の見た目が消えるので、試合中は読み込んだままにする
        for (Floor f : floors)
            for (int x = f.ox >> 4; x <= f.ox + f.w - 1 >> 4; x++)
                for (int z = f.oz >> 4; z <= f.oz + f.d - 1 >> 4; z++) world.addPluginChunkTicket(x, z, plugin);
        for (Side s : Side.values()) {
            vault.put(s, 0);
            takes.put(s, new ArrayList<>());
        }
        Arrays.fill(roundWins, 0);
        Arrays.fill(roundFrom, 0);
        behind = null;
        seen.clear();
        if (plugin.lobby() != null) plugin.lobby().clearResult();
        for (Raider r : raiders.values()) {
            r.banked = 0;
            r.kills = 0;
            r.deaths = 0;
            r.carrying = null;
            r.head = null;
            r.emptyBag();
        }
        for (Player p : Bukkit.getOnlinePlayers()) showBar(p);
        loadout(0);
        return null;
    }

    private void loadout(int idx) {
        phase = Phase.LOADOUT;
        round = idx;
        phaseStart = tick;
        phaseEnd = tick + s().loadoutSeconds * 20;
        Floor f = floor();
        Dungeon.gates(f, true);
        for (Floor.Exit e : f.exits) showPad(e, Dungeon.PadState.CLOSED);
        active.clear();
        next.clear();
        for (Raider r : raiders.values()) {
            Player p = r.player();
            r.state = Raider.State.WAITING;
            r.head = null;
            r.emptyBag();
            if (p == null) continue;
            Titles.clear(p);
            p.teleport(f.spawn.get(r.side));
            p.setGameMode(GameMode.ADVENTURE);
            heal(p);
            r.refill(true);
            kit(p, r);
            fx.clear(p);
            LoadoutMenu.open(p, r);
        }
    }

    private void beginRound() {
        Floor f = floor();
        phase = Phase.ROUND;
        phaseStart = tick;
        phaseEnd = tick + s().roundSeconds * 20;
        reinforced = 0;
        wanted = null;
        wantedAt = Integer.MAX_VALUE;
        eventAt = tick + (int) (s().roundSeconds * 20 * (0.31 + rnd.nextDouble() * 0.13));
        Dungeon.gates(f, false);
        loot.populate(f);
        if (trailing() != null) loot.extra(f, trailing(), 2, false);
        // 最初の搬入口を予告しておく
        for (Side s : Side.values()) {
            int n = pick(f, s, -1);
            next.put(s, n);
            showPad(f.exits.get(n), Dungeon.PadState.NEXT);
        }
        moveAt = tick + s().firstPadSeconds * 20;
        for (Raider r : raiders.values()) {
            Player p = r.player();
            if (p == null) continue;
            p.closeInventory();
            r.state = Raider.State.ALIVE;
            r.refill(true);
            kit(p, r);
            Titles.round(p, round);
            Sfx.to(p, "round_start", 1, 1);
        }
    }

    private void endRound() {
        Floor f = floor();
        for (Raider r : raiders.values()) {
            Player p = r.player();
            if (r.carrying != null) dropCarry(p, r);
            r.emptyBag();
            r.head = null;
            r.state = Raider.State.WAITING;
        }
        loot.clear();
        clearSmoke();
        endEvent(true);
        for (Floor.Exit e : f.exits) showPad(e, Dungeon.PadState.CLOSED);
        roundWins[round] = Integer.compare(vault(Side.RED) - roundFrom[0], vault(Side.BLUE) - roundFrom[1]);
        behind = roundWins[round] == 0 ? null : roundWins[round] > 0 ? Side.BLUE : Side.RED;
        roundFrom[0] = vault(Side.RED);
        roundFrom[1] = vault(Side.BLUE);
        if (round < ROUNDS - 1) loadout(round + 1);
        else result();
    }

    private void result() {
        phase = Phase.RESULT;
        phaseStart = tick;
        phaseEnd = tick + s().resultSeconds * 20;
        int red = vault(Side.RED), blue = vault(Side.BLUE);
        Side win = red == blue ? null : red > blue ? Side.RED : Side.BLUE;
        Lobby lobby = plugin.lobby();
        int seat = 0;
        for (Player p : Bukkit.getOnlinePlayers()) {
            Raider r = raider(p);
            if (r == null && p.getWorld() != world) continue;
            if (p.getSpectatorTarget() != null) p.setSpectatorTarget(null);
            if (lobby != null) {
                reset(p);
                lobby.view(p, seat++);
            } else p.setGameMode(GameMode.SPECTATOR);
        }
        if (lobby != null) {
            // 勝ったチームが運んだ物を積む。引き分けなら両方
            List<LootPile.Take> show = new ArrayList<>();
            for (Side s : Side.values()) if (win == null || win == s) show.addAll(takes.get(s));
            boardAt = tick + lobby.showResult(show, win == null ? red + blue : vault(win));
        } else boardAt = tick + ResultHud.REVEAL + 20;
        ranking.clear();
        ranking.addAll(raiders.values().stream().sorted((a, b) -> a.banked != b.banked ? b.banked - a.banked : b.kills - a.kills).toList());
        hud();
    }

    /** 結果画面の順位の1行。同じ額と倒した数なら同じ順位。 */
    private ResultHud.Row row(Raider r, Raider viewer) {
        int place = 1;
        for (Raider o : ranking) if (o.banked > r.banked || o.banked == r.banked && o.kills > r.kills) place++;
        return new ResultHud.Row(place, name(r.id), r.side == Side.RED, r.banked, r.kills, r.deaths, r == viewer);
    }

    private static String name(UUID id) {
        String name = Bukkit.getOfflinePlayer(id).getName();
        return name == null ? "?" : name;
    }

    private Component resultTop(Raider viewer) {
        List<ResultHud.Row> rows = new ArrayList<>();
        for (Raider r : ranking.subList(0, Math.min(5, ranking.size()))) rows.add(row(r, viewer));
        List<Integer> wins = new ArrayList<>();
        for (int w : roundWins) wins.add(w);
        return ResultHud.top(new ResultHud.Result(vault(Side.RED), vault(Side.BLUE), wins, tick - phaseStart, tick - boardAt, rows));
    }

    public void stop(boolean announce) {
        if (phase == Phase.IDLE) return;
        loot.clear();
        clearSmoke();
        endEvent(true);
        phase = Phase.IDLE;
        beams.clear();
        if (world != null) world.removePluginChunkTickets(plugin);
        World main = Bukkit.getWorlds().getFirst();
        hideBars();
        for (Raider r : raiders.values()) {
            Player p = r.player();
            r.state = Raider.State.WAITING;
            r.head = null;
            r.carrying = null;
            if (p == null) continue;
            reset(p);
            if (plugin.lobby() != null) plugin.lobby().send(p);
            else p.teleport(main.getSpawnLocation());
        }
        if (announce) broadcast(Component.text("ヨコドリを終了しました", NamedTextColor.GRAY));
    }

    // ------------------------------------------------------------------ test hooks（/heist test）

    /** そのラウンドの準備からやり直す（1〜3）。 */
    public boolean gotoRound(int idx) {
        if (!running() || idx < 0 || idx >= ROUNDS) return false;
        loot.clear();
        clearSmoke();
        endEvent(true);
        loadout(idx);
        return true;
    }

    /** 今の段階の残り時間を変える。 */
    public void setTimeLeft(int seconds) {
        if (running()) phaseEnd = tick + seconds * 20;
    }

    /** 結果画面を今すぐ見る。何も運んでいなければ見本を入れる。 */
    public boolean showResultNow() {
        if (!running() || phase == Phase.RESULT) return false;
        if (takes.values().stream().allMatch(List::isEmpty)) {
            var rnd = java.util.concurrent.ThreadLocalRandom.current();
            var types = io.github.savamiso2.bowheist.loot.BigType.values();
            for (int i = 0; i < 24; i++) {
                var t = types[rnd.nextInt(types.length - 1)]; // 最後は頭なので除く
                Side s = i % 3 == 0 ? Side.BLUE : Side.RED;
                takes.get(s).add(new LootPile.Take(t, rnd.nextInt(3), t.minValue));
                vault.merge(s, t.minValue, Integer::sum);
            }
        }
        round = ROUNDS - 1;
        endRound();
        return true;
    }

    /** 搬入口を今すぐ次へ移す。 */
    public boolean movePadsNow() {
        if (phase != Phase.ROUND) return false;
        movePads(floor());
        return true;
    }

    private final java.util.Set<UUID> god = new java.util.HashSet<>();

    public boolean toggleGod(Player p) {
        if (!god.remove(p.getUniqueId())) {
            god.add(p.getUniqueId());
            return true;
        }
        return false;
    }

    public boolean god(Player p) {
        return god.contains(p.getUniqueId());
    }

    public void addVault(Side s, int amount) {
        vault.merge(s, amount, Integer::sum);
    }

    public boolean down(Player p) {
        Raider r = raider(p);
        if (r == null || phase != Phase.ROUND || !r.alive()) return false;
        die(p, r, null);
        return true;
    }

    public boolean reviveNow(Player p) {
        Raider r = raider(p);
        if (r == null || phase != Phase.ROUND || r.alive()) return false;
        revive(p, r, floor().spawn.get(r.side).clone());
        return true;
    }

    public boolean refillArrows(Player p) {
        Raider r = raider(p);
        if (r == null || !running()) return false;
        r.refill(true);
        kit(p, r);
        return true;
    }

    /** 戦利品を目の前に出す。 */
    public io.github.savamiso2.bowheist.loot.BigLoot spawnLoot(Player p, io.github.savamiso2.bowheist.loot.BigType t, int value) {
        if (phase != Phase.ROUND || p.getWorld() != world) return null;
        Location at = p.getEyeLocation().add(p.getLocation().getDirection().setY(0).normalize().multiply(2.5));
        at.setY(p.getLocation().getY() + t.hy + 0.3);
        return loot.spawnBig(t, value, at, null);
    }

    public World gameWorld() {
        return world;
    }

    /** 次の段階へ飛ばす（テスト用）。 */
    public void skip() {
        if (phase != Phase.IDLE) phaseEnd = tick;
    }

    // ------------------------------------------------------------------ tick

    public void update() {
        tick++;
        if (phase == Phase.IDLE) return;
        switch (phase) {
            case LOADOUT -> {
                if (tick >= phaseEnd) beginRound();
            }
            case ROUND -> {
                if (practice) practiceTick();
                else roundTick();
            }
            case RESULT -> {
                if (tick == phaseStart + ResultHud.COUNT) for (UUID u : bars.keySet()) {
                    Player p = Bukkit.getPlayer(u);
                    if (p != null) Sfx.to(p, "round_end", 1, 1);
                }
                if (tick >= phaseEnd) stop(false);
            }
            default -> {}
        }
        if (phase == Phase.IDLE) return;
        if (tick % 2 == 0) hud();
        for (Raider r : raiders.values()) {
            Player p = r.player();
            if (p == null) continue;
            p.setFoodLevel(20);
            p.setSaturation(5);
            Set<Key> want = new HashSet<>();
            if (r.state == Raider.State.DOWN) want.add(PostFx.DOWNED);
            if (dark()) want.add(PostFx.BLACKOUT);
            if (r.alive()) {
                if (r.carrying != null) want.add(PostFx.CARRY);
                if (p.getHealth() <= 6) want.add(PostFx.LOW_HEALTH);
            }
            fx.apply(p, want, tick);
        }
    }

    private void roundTick() {
        Floor f = floor();
        int elapsed = tick - phaseStart;

        // 搬入口の予告と移動（両チーム同時）
        if (!lastPads() && next.isEmpty() && tick >= moveAt - s().padWarning * 20) {
            for (Side s : Side.values()) {
                int n = pick(f, s, active.getOrDefault(s, -1));
                next.put(s, n);
                showPad(f.exits.get(n), Dungeon.PadState.NEXT);
            }
            for (Raider r : raiders.values()) {
                Player p = r.player();
                if (p != null) Sfx.to(p, "gate_soon", 0.8, 1);
            }
        }
        if (!lastPads() && tick >= moveAt) movePads(f);

        eventTick(f);
        wantedTick(f);

        // 追加の戦利品
        if (reinforced < s().reinforceAt.length && elapsed >= s().reinforceAt[reinforced] * 20) {
            reinforced++;
            Side poor = trailing();
            List<BigLoot> more = poor == null ? List.of() : loot.extra(f, poor, 1, true);
            for (BigLoot b : more) {
                Sfx.at(b.location(), "gate_soon", 1.6, 1.3);
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (!dark()) b.glow(false);
                }, 100);
            }
            if (loot.reinforce() != null || !more.isEmpty()) {
                for (Raider r : raiders.values()) {
                    Player p = r.player();
                    if (p != null) Sfx.to(p, "gate_soon", 0.8, 0.85);
                }
            }
        }

        playersTick(f);
        smokeTick();

        loot.tick(tick);
        loot.mark(raiders.values(), this::aiming, tick);
        padDeposits(f);

        int left = phaseEnd - tick;
        if (left > 0 && left <= 100 && left % 20 == 0) {
            for (Raider r : raiders.values()) {
                Player p = r.player();
                if (p == null) continue;
                Titles.lastCount(p, left / 20);
                Sfx.to(p, "count", 0.8, left == 20 ? 1.15 : 1);
            }
        }
        if (tick >= phaseEnd) endRound();
    }

    /** 賞金首の宝: ラウンドの途中で1つ決まり、運び込むと相手の得点のこの割合を奪う。負けているほど、奪える額が大きい。 */
    private static final double BOUNTY = 0.2;
    private BigLoot wanted;
    /** 次に賞金首を決める時刻（このラウンドの分が済んだら最大値）。 */
    private int wantedAt = Integer.MAX_VALUE;

    private void wantedTick(Floor f) {
        if (practice) return;
        if (!s().wanted) { // 試合中に OFF にされた
            if (wanted != null) wanted.unmarkWanted();
            wanted = null;
            return;
        }
        if (wanted != null && !loot.bigs.contains(wanted)) { // 壊された: 少しして、別の宝が賞金首になる
            wanted = null;
            wantedAt = tick + 100;
        }
        if (wanted == null && tick >= wantedAt && phaseEnd - tick > 400) markWanted(f);
    }

    /** 両チームの出発地点から同じくらい遠く、1人でも持てる宝を賞金首にする。 */
    private void markWanted(Floor f) {
        BigLoot best = null;
        double least = Double.MAX_VALUE;
        Vector red = f.spawn.get(Side.RED).toVector(), blue = f.spawn.get(Side.BLUE).toVector();
        for (BigLoot b : loot.bigs) {
            if (b.isHead() || b.held() || b.type == io.github.savamiso2.bowheist.loot.BigType.IDOL || onOpenPad(b)) continue;
            Vector at = b.location().toVector();
            double score = Math.abs(at.distance(red) - at.distance(blue)) + rnd.nextDouble() * 6;
            if (b.mass * BigLoot.G > LootManager.STRENGTH) score += 1000; // 1人では持ち上がらない物は、ほかにない時だけ
            if (score < least) {
                least = score;
                best = b;
            }
        }
        if (best == null) return;
        wanted = best;
        wantedAt = Integer.MAX_VALUE;
        best.markWanted();
        feed.wanted(tick);
    }

    // ------------------------------------------------------------------ 特殊イベント

    /** 今続いているイベントと、終わる時刻。 */
    private GameEvent event;
    private int eventStart, eventEnd;
    /** 次にイベントが起きる時刻（このラウンドの分が済んだら最大値）。 */
    private int eventAt = Integer.MAX_VALUE;
    /** この試合でもう起きたイベント（同じ物が続かないように）。 */
    private final Set<GameEvent> seen = java.util.EnumSet.noneOf(GameEvent.class);
    private final List<BigLoot> fallen = new ArrayList<>();
    private static final NamespacedKey FLOAT = new NamespacedKey("bowheist", "float"), SOFT = new NamespacedKey("bowheist", "soft_landing");
    /** 無重力の間の、物の重さの倍率。いちばん重い物も1人で持てる。 */
    private static final double LIGHT = 0.15;
    /** 無重力で落ちた時に痛くない期限。 */
    private int softUntil = -1;

    /** 宝の雨で大きな宝が落ちる回数（1回に2つ）と、その間隔。 */
    private static final int RAIN_WAVES = 9, RAIN_GAP = 22;
    /** 金貨が降り始めてから止むまでと、床に残る長さ。 */
    private static final int SHOWER_FROM = 20, SHOWER_TO = 240, COIN_LIFE = 500;
    private double drops;

    /** 金貨の雨。1人のまわりに1秒10枚ほど、全体で1秒50枚まで。その間を、見た目だけの金の粒で埋める。 */
    private void shower(Floor f, int t) {
        if (t < SHOWER_FROM || t > SHOWER_TO) {
            drops = 0;
            return;
        }
        List<Player> under = new ArrayList<>();
        for (Raider r : raiders.values()) {
            Player p = r.player();
            if (p != null && p.getWorld() == f.world && r.state != Raider.State.WAITING) under.add(p);
        }
        if (under.isEmpty()) return;
        if (t % 2 == 0) for (Player p : under) loot.glitter(p);
        for (drops += Math.min(2.5, under.size() * 0.5); drops >= 1; drops--) {
            org.bukkit.entity.Item it = loot.coin(f, under.get(rnd.nextInt(under.size())), COIN_LIFE);
            if (t % 5 == 0) Sfx.at(it.getLocation(), "coins", 0.35, 0.9 + rnd.nextDouble() * 0.3);
        }
    }

    private void eventTick(Floor f) {
        if (practice) return;
        if (event == null && tick >= eventAt) {
            eventAt = Integer.MAX_VALUE;
            List<GameEvent> from = new ArrayList<>(s().events);
            from.removeIf(seen::contains);
            if (from.isEmpty()) from.addAll(s().events);
            if (!from.isEmpty()) startEvent(from.get(rnd.nextInt(from.size())));
        }
        if (softUntil >= 0 && tick >= softUntil) {
            softUntil = -1;
            for (Player p : world.getPlayers()) floating(p, false, false);
        }
        if (event == null) return;
        if (tick >= eventEnd || !s().events.contains(event)) {
            endEvent(false);
            return;
        }
        int t = tick - eventStart;
        switch (event) {
            case BLACKOUT -> {
                // 誰かが持っている間は光らない。こっそり運べる
                if (t % 2 == 0) beams.glow(dark());
                if (t % 2 == 0) for (BigLoot b : loot.bigs) if (!b.isHead()) b.glow(dark() && !b.held());
            }
            case RAIN -> {
                shower(f, t);
                if (t >= 30 && t < 30 + RAIN_WAVES * RAIN_GAP && (t - 30) % RAIN_GAP == 0) {
                    int n = (t - 30) / RAIN_GAP;
                    Side poor = trailing(); // 3回に1回は、負けている側だけに2つ（合計は負けている側12・勝っている側6。同点なら9ずつ）
                    List<BigLoot> l = n % 3 == 1 && poor != null ? loot.extra(f, poor, 2, true) : loot.rain(f, n % 4 == 0);
                    fallen.addAll(l);
                    if (n % 4 == 0) for (BigLoot b : l) Sfx.at(b.location(), "gate_soon", 1.6, 1.3); // 大物の時だけ
                }
            }
            case GRAVITY -> {
                if (t > 0 && t % 80 == 0) loot.gravity(LIGHT, 0.15, eventEnd + 60); // 下りてきたら、また浮かせる
                if (t % 5 == 0) for (Raider r : raiders.values()) {
                    Player p = r.player();
                    if (p != null) floating(p, r.alive(), true);
                }
            }
            default -> {}
        }
    }

    /** 停電の暗さ。始めと終わりは、ちらつく。 */
    private boolean dark() {
        if (event != GameEvent.BLACKOUT) return false;
        int t = tick - eventStart, left = eventEnd - tick;
        return !(t >= 3 && t < 6 || t >= 10 && t < 12 || left >= 8 && left < 11 || left >= 2 && left < 5);
    }

    /** 無重力の体: 高く跳べて、ゆっくり落ちる。soft は落ちても痛くない。 */
    private static void floating(Player p, boolean on, boolean soft) {
        modify(p.getAttribute(Attribute.GRAVITY), FLOAT, on, -0.7);
        modify(p.getAttribute(Attribute.FALL_DAMAGE_MULTIPLIER), SOFT, soft, -1);
    }

    private static void modify(AttributeInstance a, NamespacedKey key, boolean on, double by) {
        if (a == null || on == (a.getModifier(key) != null)) return;
        if (on) a.addTransientModifier(new AttributeModifier(key, by, AttributeModifier.Operation.MULTIPLY_SCALAR_1, EquipmentSlotGroup.ANY));
        else a.removeModifier(key);
    }

    private void startEvent(GameEvent e) {
        if (e == GameEvent.WANTED) {
            markWanted(floor());
            if (wanted == null) return;
        } else {
            event = e;
            eventStart = tick;
            eventEnd = tick + e.ticks;
        }
        seen.add(e);
        if (e == GameEvent.GRAVITY) {
            softUntil = -1;
            loot.gravity(LIGHT, 0.2, eventEnd + 60);
        }
        for (Raider r : raiders.values()) {
            Player p = r.player();
            if (p == null) continue;
            Titles.event(p, e);
            Sfx.to(p, "round_start", 0.7, 1.1);
            switch (e) {
                case BLACKOUT -> p.playSound(p, Sound.BLOCK_BEACON_DEACTIVATE, 1f, 0.6f);
                case GRAVITY -> {
                    Sfx.to(p, "lift", 1, 0.8);
                    floating(p, r.alive(), true);
                    if (r.alive()) p.setVelocity(p.getVelocity().setY(0.35));
                }
                case RAIN -> Sfx.to(p, "coins", 1, 0.9);
                default -> {}
            }
        }
    }

    /** over はラウンドや試合ごと終わる時。体もすぐ元に戻す。 */
    private void endEvent(boolean over) {
        GameEvent e = event;
        event = null;
        if (e == GameEvent.GRAVITY) {
            loot.gravity(1, 0, tick + 60);
            softUntil = tick + 80; // 浮いていた人が降りるまで
            for (Player p : world.getPlayers()) {
                modify(p.getAttribute(Attribute.GRAVITY), FLOAT, false, 0);
                Sfx.to(p, "release", 0.8, 0.7);
            }
        }
        if (e == GameEvent.BLACKOUT) beams.glow(false);
        if (e == GameEvent.BLACKOUT) for (BigLoot b : loot.bigs) b.glow(false);
        for (BigLoot b : fallen) b.glow(false);
        fallen.clear();
        if (over && softUntil >= 0) {
            softUntil = -1;
            for (Player p : world.getPlayers()) floating(p, false, false);
        }
    }

    public GameEvent event() { return event; }

    /** テスト用: 今すぐイベントを起こす。 */
    public boolean eventNow(GameEvent e) {
        if (phase != Phase.ROUND || practice || !s().events.contains(e) || e == GameEvent.WANTED && wanted != null) return false;
        endEvent(false);
        startEvent(e);
        return true;
    }

    /** 賞金首が運び込まれた: 相手の得点の一部を奪う。 */
    private void bounty(Side owner, BigLoot b, Location pad) {
        wanted = null;
        int take = (int) Math.round(vault(owner.other()) * BOUNTY);
        if (take <= 0) return;
        vault.put(owner.other(), vault(owner.other()) - take);
        credit(owner, take, b.lastToucher);
        feed.stolen(tick, b.lastToucher, b.lastToucher == null ? "" : name(b.lastToucher), take, owner);
        loot.money(pad.clone().add(0, 3.4, 0), take, 3f);
        for (Raider r : raiders.values()) {
            Player p = r.player();
            if (p != null) Sfx.to(p, r.side == owner ? "coins" : "break_metal", 0.8, 1);
        }
    }

    private void playersTick(Floor f) {
        for (Raider r : raiders.values()) {
            Player p = r.player();
            if (p == null) continue;
            if (r.alive() || r.state == Raider.State.HEAD) heal(p, r);
            if (r.alive()) {
                if (tick % 10 == 0) syncArrows(p, r);
                if (r.reloadUntil > 0 && tick >= r.reloadUntil) {
                    r.reloadUntil = -1;
                    r.normal = Raider.MAG;
                    syncArrows(p, r);
                    Sfx.to(p, "reload_done", 0.8, 1);
                }
                // 欠片は自分の搬入口に入れば預けられる
                if (r.shardValue() > 0) {
                    Floor.Exit e = pad(r.side);
                    if (e != null && e.pad().contains(p.getLocation().toVector())) depositShards(p, r);
                }
                sneak(p, r);
            } else if (r.state == Raider.State.HEAD) {
                tucked(p, r);
            } else if (r.state == Raider.State.DOWN) {
                followHead(p, r);
            }
        }
    }

    private void clearSmoke() {
        for (Smoke sm : smokes) sm.remove();
        smokes.clear();
    }

    private void smokeTick() {
        Iterator<Smoke> it = smokes.iterator();
        while (it.hasNext()) {
            Smoke sm = it.next();
            if (sm.over(tick)) {
                sm.remove();
                it.remove();
                continue;
            }
            for (Raider r : raiders.values()) {
                Player p = r.player();
                if (p == null || !(r.alive() || r.state == Raider.State.HEAD)) continue;
                double away = p.getEyeLocation().distance(sm.center);
                if (away < Smoke.INSIDE) fx.pulse(p, PostFx.SMOKE, tick + 3);
                else if (away < Smoke.EDGE) fx.pulse(p, PostFx.SMOKE_EDGE, tick + 3);
            }
        }
    }

    /** そのチームの候補から、今の場所以外を選ぶ。 */
    private int pick(Floor f, Side s, int except) {
        List<Integer> c = new ArrayList<>();
        for (int i = 0; i < f.exits.size(); i++) if (f.exits.get(i).side() == s && i != except) c.add(i);
        return c.get(rnd.nextInt(c.size()));
    }

    /** そのチームの今開いている搬入口。 */
    private Floor.Exit pad(Side s) {
        Integer a = active.get(s);
        return a == null ? null : floor().exits.get(a);
    }

    /** 搬入口の床の色と光の柱を、その状態にする。 */
    private void showPad(Floor.Exit e, Dungeon.PadState state) {
        Dungeon.paintExit(e, state);
        beams.set(e, state);
    }

    /** 次に移る前にラウンドが終わる（今の搬入口がこのラウンドの最後）。予告も移動もしない。 */
    private boolean lastPads() {
        return moveAt >= phaseEnd;
    }

    private void movePads(Floor f) {
        boolean first = active.isEmpty();
        for (Side s : Side.values()) {
            Integer old = active.get(s);
            if (old != null) showPad(f.exits.get(old), Dungeon.PadState.CLOSED);
            Integer n = next.get(s);
            if (n == null) n = pick(f, s, old == null ? -1 : old);
            active.put(s, n);
            showPad(f.exits.get(n), Dungeon.PadState.OPEN);
        }
        next.clear();
        moveAt = tick + s().padSeconds * 20;
        for (Raider r : raiders.values()) {
            Player p = r.player();
            if (p != null) Sfx.to(p, "gate", 0.9, 1);
        }
        feed.padsMoved(tick, first);
        // 一斉復活
        for (Raider r : raiders.values()) {
            if (r.state != Raider.State.DOWN) continue;
            Player p = r.player();
            if (p != null) revive(p, r, f.spawn.get(r.side));
        }
    }

    // ------------------------------------------------------------------ delivery

    /** 頭の持ち主のチーム。 */
    private Side headSide(BigLoot b) {
        Raider r = raiders.get(b.owner);
        return r == null ? practice ? b.lastSide : null : r.side; // 練習場の人形の頭は、触った人の味方
    }

    /** 前のラウンドで負けたチームは、このラウンドの間、運び込んだ物と欠片の値段がこの倍率になる。 */
    public static final double BOOST = 1.3;
    /** 前のラウンドで稼ぎが少なかったチーム。1ラウンド目と引き分けの後はなし。 */
    private Side behind;

    /** 今の得点で負けているチーム。同点か、OFF の時は null。 */
    private Side trailing() {
        int gap = vault(Side.RED) - vault(Side.BLUE);
        return !s().loot || gap == 0 ? null : gap > 0 ? Side.BLUE : Side.RED;
    }

    private int boosted(Side side, int v) {
        return side == behind && s().boost ? (int) Math.round(v * BOOST) : v;
    }

    /** 搬入口の上で止まっている戦利品は、そのチームの得点になる。敵が掴んでいる間・固定矢で止まっている間は進まない。 */
    /** 開いている搬入口の上か（縁に当たったときも含むよう、少し広めに見る）。どちらのチームの物でもよい。 */
    public boolean onOpenPad(BigLoot b) {
        if (phase != Phase.ROUND) return false;
        for (Side s : Side.values()) {
            Floor.Exit e = pad(s);
            if (b.isHead() && !practice && headSide(b) != s) continue; // 敵の搬入口の上の頭は守られない
            if (e != null && b.world == floor().world && e.pad().clone().expand(1, 1, 1).contains(b.pos.x, b.pos.y, b.pos.z)) return true;
        }
        return false;
    }

    private void padDeposits(Floor f) {
        for (BigLoot b : new ArrayList<>(loot.bigs)) {
            Side owner = null;
            Floor.Exit in = null;
            Vector c = new Vector(b.pos.x, b.pos.y, b.pos.z);
            for (Side s : Side.values()) {
                Floor.Exit e = pad(s);
                if (e != null && e.pad().clone().expand(0, 0.5, 0).contains(c)) {
                    owner = practice && b.lastSide != null ? b.lastSide : s; // 練習場の搬入口は両チームの物
                    in = e;
                }
            }
            Set<Side> grabbing = loot.sides(b);
            boolean ok = in != null && (!b.isHead() || headSide(b) == owner && (s().crawlRevive || !b.rolled)) && // 復活は自分のチームの搬入口だけ
                    b.lastSide == owner && !b.pinned()
                    && !grabbing.contains(owner.other()) && b.vel.lengthSquared() < 0.01;
            if (!ok) {
                b.padTicks = 0;
                continue;
            }
            if (b.live) continue; // 生きている頭は得点にも復活にもならない
            int need = b.isHead() ? 20 : s().restSeconds * 20;
            if (++b.padTicks < need) {
                if (b.padTicks % 10 == 0) f.world.spawnParticle(Particle.WAX_ON, b.location(), 6, 0.3, 0.3, 0.3);
                continue;
            }
            if (b.isHead()) {
                Raider r = raiders.get(b.owner);
                Player p = r == null ? null : r.player();
                loot.remove(b);
                beams.pulse(in);
                if (r != null && p != null && r.state == Raider.State.DOWN) {
                    r.head = null;
                    revive(p, r, in.center().clone());
                    feed.revived(tick, r.id, p.getName(), r.side);
                }
                if (practice) onDeposit.accept(b);
                continue;
            }
            int v = boosted(owner, b.value());
            if (!practice) {
                credit(owner, v, b.lastToucher);
                takes.get(owner).add(new LootPile.Take(b.type, b.crackStage(), v));
            }
            Floor.Exit pad = in;
            loot.ascend(b, pad.center(), beams.height(pad), v, owner.color, () -> {
                beams.pulse(pad);
                Sfx.at(pad.center(), "bank", 1.6, 1);
            });
            if (!practice) feed.banked(tick, b.lastToucher, b.lastToucher == null ? "" : name(b.lastToucher), v, owner);
            if (b == wanted) bounty(owner, b, pad.center());
            if (practice) onDeposit.accept(b);
        }
    }

    private void credit(Side side, int v, UUID who) {
        vault.put(side, vault(side) + v);
        Raider r = who == null ? null : raiders.get(who);
        if (r != null && r.side == side) r.banked += v;
    }

    private void depositShards(Player p, Raider r) {
        int v = boosted(r.side, r.shardValue());
        r.emptyBag();
        vault.put(r.side, vault(r.side) + v);
        r.banked += v;
        Sfx.at(p.getLocation(), "bank", 0.8, 1.1);
        Floor.Exit e = pad(r.side);
        if (e != null) loot.money(e.center().clone().add(0, 2.2, 0), v, 1.8f);
        feed.banked(tick, r.id, p.getName(), v, r.side);
    }

    // ------------------------------------------------------------------ down / revive

    /** 倒れた: 欠片を落とし、頭になる。時間では戻れない。 */
    public void die(Player p, Raider r, Player killer) {
        Location at = r.head != null ? r.head.location() : p.getLocation();
        if (r.carrying != null) dropCarry(p, r);
        if (r.coins > 0) loot.dropCoins(at.clone().add(0, 0.5, 0), r.coins, false, new Vector(0, 0.2, 0));
        for (int v : r.shards) {
            Vector vel = new Vector(rnd.nextDouble() - 0.5, 0.3, rnd.nextDouble() - 0.5).multiply(0.35);
            loot.dropShard(at.clone().add(0, 0.5, 0), v, "欠片", vel);
        }
        r.emptyBag();
        r.deaths++;
        r.state = Raider.State.DOWN;
        r.downTick = tick;
        r.floatSince = -1;
        if (r.head == null) r.eyeLift = EYE_START;
        r.head = r.head != null ? loot.deaden(r.head) : loot.spawnHead(p, at, new Vector(p.getVelocity().getX(), 0.15, p.getVelocity().getZ()), false);
        p.closeInventory();
        p.getInventory().clear();
        carrySlow(p, null);
        p.setGameMode(GameMode.SPECTATOR);
        heal(p);
        Sfx.at(at, "down", 1, 1);
        Raider kr = raider(killer);
        if (kr != null && kr.side != r.side) {
            kr.kills++;
            kr.refillSpecials();
            if (kr.alive()) syncArrows(killer, kr);
            killer.playSound(killer, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1f);
        }
        if (kr != null) feed.kill(tick, kr.id, killer.getName(), kr.side, r.id, p.getName(), r.side);
        else feed.down(tick, r.id, p.getName(), r.side);
    }

    /** 倒れている間は頭の位置から見る（Simple Voice Chat の声もそこから出る）。頭が壊れたら味方を観戦。 */
    private void followHead(Player p, Raider r) {
        if (r.head != null && loot.bigs.contains(r.head)) {
            if (p.getSpectatorTarget() != null) p.setSpectatorTarget(null);
            ashore(p, r);
            if (r.head == null) return;
            crawl(p, r);
            viewFrom(p, r);
            return;
        }
        r.head = null;
        cam.free(r.id);
        if (p.getSpectatorTarget() instanceof Player t && raider(t) != null && raider(t).alive()) return;
        for (Raider o : raiders.values()) {
            Player op = o.player();
            if (o.side == r.side && o.alive() && op != null) {
                p.setSpectatorTarget(op);
                return;
            }
        }
    }

    /** 倒れてから転がれるようになるまでと、ひと転がり・ひと跳ねの間隔（tick）。 */
    private static final int CRAWL_AFTER = 20, CRAWL_EVERY = 12, CRAWL_HOP = 30;

    /** 倒れた人も、移動キーでコロ…コロ…とゆっくり転がれる。ジャンプで1段は上がれる。水の中とつかまれている間は動けない。 */
    private void crawl(Player p, Raider r) {
        BigLoot h = r.head;
        if (tick - r.downTick < CRAWL_AFTER || h.held() || h.padTicks > 0) return; // 自分の搬入口に乗れたら、復活するまで止まる
        org.bukkit.Input in = p.getCurrentInput();
        double f = (in.isForward() ? 1 : 0) - (in.isBackward() ? 1 : 0), s = (in.isLeft() ? 1 : 0) - (in.isRight() ? 1 : 0);
        boolean moved = false;
        if ((f != 0 || s != 0) && tick - r.crawlTick >= CRAWL_EVERY && h.grounded()) {
            double yaw = Math.toRadians(p.getLocation().getYaw()), n = Math.hypot(f, s);
            loot.roll(h, (-Math.sin(yaw) * f + Math.cos(yaw) * s) / n, (Math.cos(yaw) * f + Math.sin(yaw) * s) / n);
            r.crawlTick = tick;
            moved = true;
        }
        if (in.isJump() && tick - r.hopTick >= CRAWL_HOP && h.grounded() && loot.hop(h)) {
            r.hopTick = tick;
            moved = true;
        }
        if (moved && !h.pinned()) {
            h.rolled = true;
            h.lastSide = r.side; // 敵に運ばれた後でも、自分で帰ってくれば復活できる
        }
    }

    /**
     * 頭の中心から目までの高さ。見下ろすと自分の頭が見え、転がっても画面に刺さらない。床からは0.95なので、1ブロックの遮蔽物ごしにはのぞけない。
     * 頭になった瞬間は EYE_START（立っていた時の目の高さ）から始めて、なめらかに上げる。
     */
    private static final double EYE = 0.7, EYE_START = 0.47, EYE_RISE = 0.04;
    /** 天井が低くて目がこれより下がる間は、自分の頭が画面に刺さるので本人にだけ隠す。 */
    private static final double EYE_CLEAR = 0.5;
    private final HeadCam cam = new HeadCam();

    /** p の視点を自分の頭の少し上に置く。天井が低い所では、天井の下まで下げる。 */
    private void viewFrom(Player p, Raider r) {
        Location at = r.head.location();
        r.eyeLift = Math.min(Math.min(EYE, r.eyeLift + EYE_RISE), headroom(at));
        r.seesHead = r.eyeLift >= (r.seesHead ? EYE_CLEAR : EYE_CLEAR + 0.05); // 境目でちらつかせない
        r.head.showOwner(plugin, p, r.seesHead);
        cam.follow(p, at.add(0, r.eyeLift, 0));
    }

    /** 頭の中心から、目を天井に入れずに上げられる高さ。 */
    private static double headroom(Location at) {
        double gap = 0.12;
        org.bukkit.util.RayTraceResult hit = at.getWorld().rayTraceBlocks(at, new Vector(0, 1, 0), EYE + gap, org.bukkit.FluidCollisionMode.NEVER, true);
        return hit == null ? EYE : Math.max(0.1, hit.getHitPosition().getY() - at.getY() - gap);
    }

    /** スニークで頭の視点から降りないようにする。 */
    public boolean headSeat(UUID id, org.bukkit.entity.Entity seat) {
        return cam.holds(id, seat);
    }

    // ------------------------------------------------------------------ スニークで頭だけになる

    /** スニークを押した瞬間に頭になる。物を持っている・弓を引いている時に押しても、ならない（離して押し直す）。 */
    private void sneak(Player p, Raider r) {
        Location l = p.getLocation(), last = r.lastAt;
        boolean pressed = p.isSneaking() && !r.sneaking;
        r.sneaking = p.isSneaking();
        r.lastAt = l;
        keepRunning(p, r);
        if (p.isSprinting()) r.ranTick = tick;
        if (((org.bukkit.entity.Entity) p).isOnGround() && !p.isInWater()) r.dryAt = l;
        if (!pressed || r.carrying != null || p.isHandRaised() || tick - r.tuckTick < 4) return;
        // 走る・跳ぶ勢いを頭に引きつぐ
        Vector v = last == null || last.getWorld() != l.getWorld() ? new Vector() : l.toVector().subtract(last.toVector());
        if (v.lengthSquared() > 1) v.zero();
        if (v.getY() > 0) v.setY(v.getY() * RISE); // 頭は落ちるのが遅いので、跳んだ高さが同じになるように
        tuck(p, r, v);
    }

    /** 頭になってから、元の体にも矢が当たる時間（tick）。最大まで引いた矢が約28ブロック飛ぶ長さ。 */
    private static final int LINGER = 10;

    /**
     * 頭になった直後の人の、元の体があった所に矢が当たったか。from から dir へ len 進む間で、limit より手前なら当てて true。
     * 体は頭の真下に立っているものとして見る（走っていた勢いで頭と一緒に動く）。
     */
    public boolean hitBody(Player shooter, Arrow type, float force, Vector from, Vector dir, double len, double limit) {
        if (practice || phase != Phase.ROUND || type == Arrow.SMOKE) return false;
        Raider s = raider(shooter);
        for (Raider r : raiders.values()) {
            if (r.state != Raider.State.HEAD || tick > r.bodyUntil || r.head == null || r.head.held() || r.tuckedAt == null) continue;
            if (s != null && s.side == r.side || r.player() == null) continue;
            double y = r.tuckedAt.getY(), w = 0.3 + ARROW_MARGIN;
            org.bukkit.util.BoundingBox box = new org.bukkit.util.BoundingBox(r.head.pos.x - w, y - ARROW_MARGIN, r.head.pos.z - w, r.head.pos.x + w, y + 1.8 + ARROW_MARGIN, r.head.pos.z + w);
            org.bukkit.util.RayTraceResult hit = box.contains(from) ? null : box.rayTrace(from, dir, len);
            Vector at = box.contains(from) ? from : hit == null ? null : hit.getHitPosition();
            if (at == null || at.distance(from) > limit) continue;
            boolean head = at.getY() >= y + 1.32; // 立っている人と同じ（目の高さ1.62の0.3下から上）
            if (head && shooter != null) Sfx.to(shooter, "headshot", 1, 1);
            hurtHead(r.id, shooter, (head ? 10 : 7) * force * (type == Arrow.NORMAL ? 1 : 0.5));
            return true;
        }
        return false;
    }

    /** 矢の当たり判定の太さ（昔のマイクラと同じ。撃った直後から変わらない）。 */
    private static final double ARROW_MARGIN = 0.3;
    /** 26.x の矢は、撃って8tickたつまで当たり判定が細い（tickCount で太くなる）。これだけたった扱いにして、昔と同じにする。 */
    private static final int ARROW_AGE = 8;

    /** 人の重力（0.08）と頭の重力の差を、跳ぶ高さでそろえる倍率。 */
    private static final double RISE = Math.sqrt(BigLoot.G / 0.08);
    /** 足元から、頭になった時の頭の底までの高さ。 */
    private static final double TUCK_UP = 1.15;

    public void tuck(Player p, Raider r, Vector speed) {
        if (phase != Phase.ROUND || !r.alive()) return;
        if (r.carrying != null) dropCarry(p, r);
        r.state = Raider.State.HEAD;
        r.tuckTick = tick;
        r.ran = tick - r.ranTick <= 5; // スニークを押すと走りが先に止まるので、少し前まで見る
        r.runUntil = -1;
        r.stuckSince = -1;
        r.bodyUntil = tick + LINGER;
        r.keys = keys(p.getCurrentInput());
        r.struggle = 0;
        r.tuckedAt = p.getLocation();
        r.head = loot.spawnHead(p, p.getLocation().add(0, TUCK_UP, 0), speed, true); // 頭のあった高さから落ちる
        p.closeInventory();
        p.setGameMode(GameMode.SPECTATOR);
        r.eyeLift = EYE_START;
        viewFrom(p, r);
        lowSent.remove(r.id);
        p.getWorld().spawnParticle(Particle.POOF, p.getLocation().add(0, 0.9, 0), 10, 0.2, 0.5, 0.2, 0.02);
        Sfx.at(p.getLocation(), "tuck", 0.22, 1);
    }

    /** 頭になっている間: 視点がついていき、移動キーで転がり、ジャンプで跳ねる。スニークを離したら戻る。 */
    private void tucked(Player p, Raider r) {
        if (r.head == null || !loot.bigs.contains(r.head)) {
            // 頭がなくなった（テスト用コマンドなど）: 出発地点で体に戻す
            r.head = null;
            body(p, r, floor().spawn.get(r.side).clone());
            return;
        }
        BigLoot h = r.head;
        org.bukkit.Input in = p.getCurrentInput(); // 乗っている間は isSneaking が消えるので、押しているキーを見る
        struggle(p, r, in);
        if (in.isSneak() || h.held()) r.stuckSince = -1;
        else if (tick - r.tuckTick >= 2) {
            if (untuck(p, r)) return;
            if (r.stuckSince < 0) r.stuckSince = tick;
            else if (tick - r.stuckSince >= UNSTICK && r.tuckedAt != null && r.tuckedAt.getWorld() == h.world) {
                body(p, r, r.tuckedAt.clone()); // どうしても戻れない所にはまった: 頭になった場所で戻す
                return;
            }
        }
        double f = (in.isForward() ? 1 : 0) - (in.isBackward() ? 1 : 0), s = (in.isLeft() ? 1 : 0) - (in.isRight() ? 1 : 0);
        if (f != 0 || s != 0) {
            double yaw = Math.toRadians(p.getLocation().getYaw()), n = Math.hypot(f, s);
            loot.roll(h, (-Math.sin(yaw) * f + Math.cos(yaw) * s) / n, (Math.cos(yaw) * f + Math.sin(yaw) * s) / n);
        }
        if (in.isJump() && tick - r.hopTick > 12 && loot.hop(h)) r.hopTick = tick;
        viewFrom(p, r);
    }

    /** 暴れて抜けるまでのキーを押す回数の目安と、1tickごとに落ち着く量（ゆっくり押しても抜けない）。 */
    private static final double BREAK_FREE = 10, CALM = 0.06;
    /** 抜けた後、つかみ直せない時間（tick）。 */
    private static final int SLIPPERY = 30;

    /** 今押している移動・ジャンプ・スニークキー（1ビットずつ）。 */
    private static int keys(org.bukkit.Input in) {
        return (in.isForward() ? 1 : 0) | (in.isBackward() ? 2 : 0) | (in.isLeft() ? 4 : 0) | (in.isRight() ? 8 : 0) | (in.isJump() ? 16 : 0) | (in.isSneak() ? 32 : 0);
    }

    /** つかまれている間にキーを連打すると頭が暴れ、続けると手から抜ける。 */
    private void struggle(Player p, Raider r, org.bukkit.Input in) {
        int now = keys(in), fresh = now & ~r.keys;
        r.keys = now;
        BigLoot h = r.head;
        if (!h.held()) {
            r.struggle = 0;
            return;
        }
        r.struggle = Math.max(0, r.struggle - CALM);
        if (fresh == 0) return;
        r.struggle += Integer.bitCount(fresh);
        if (r.struggle < BREAK_FREE) {
            double yaw = Math.toRadians(p.getLocation().getYaw());
            double f = (fresh & 1) - (fresh >> 1 & 1), s = (fresh >> 2 & 1) - (fresh >> 3 & 1);
            loot.thrash(h, -Math.sin(yaw) * f + Math.cos(yaw) * s, Math.cos(yaw) * f + Math.sin(yaw) * s, r.struggle / BREAK_FREE, tick);
            Sfx.at(h.location(), "tuck", 0.3, 1.2);
            return;
        }
        r.struggle = 0;
        List<UUID> all = new ArrayList<>(h.grabbers.keySet());
        loot.slip(h, tick + SLIPPERY);
        for (UUID u : all) {
            onCarryLost(u);
            Raider o = raiders.get(u);
            if (o != null) o.grabLockUntil = Math.max(o.grabLockUntil, tick + SLIPPERY);
        }
    }

    /** 倒れた人は自分で動けないので、頭が水に浮いたままなら、最後に立っていた陸へ流れ着く。敵が水に落とした頭は、味方が拾わなければ壊れる。 */
    private void ashore(Player p, Raider r) {
        if (r.head.held() || !r.head.afloat()) r.floatSince = -1;
        else if (r.floatSince < 0) r.floatSince = tick;
        else if (tick - r.floatSince >= UNSTICK && enemyTouched(r)) {
            loot.breakHead(r.head);
        } else if (tick - r.floatSince >= UNSTICK && r.dryAt != null && r.dryAt.getWorld() == r.head.world) {
            r.floatSince = -1;
            loot.moveHead(r.head, r.dryAt);
        }
    }

    /** その人の頭に最後に触った（掴んだ・矢を当てた）のが敵か。 */
    private boolean enemyTouched(Raider r) {
        Raider by = r.head.lastToucher == null ? null : raiders.get(r.head.lastToucher);
        return by != null && by.side != r.side;
    }

    /** 離しても体に戻れないまま、これだけたつと（tick）、頭になった場所へ戻す。 */
    private static final int UNSTICK = 100;

    /** 体に戻る。投げられて飛んでいる間と、立てる広さがない所では戻れない。 */
    private boolean untuck(Player p, Raider r) {
        BigLoot h = r.head;
        if (h.held()) r.tuckTick = -100;
        else if (!h.grounded() && !h.afloat() && tick - r.tuckTick > 12) return false; // なった直後なら、落ちきる前でも戻れる
        boolean air = !h.grounded() && !h.afloat();
        Location at = standing(air ? feetBelow(h) : h.location().subtract(0, h.half.y, 0));
        // 頭は立っていた時の頭の高さに出るので、空中で足をそこに置くと、くり返すだけで上へ登れてしまう
        if (at != null && air && r.tuckedAt != null && at.getY() > Math.max(r.tuckedAt.getY(), h.pos.y - h.half.y - TUCK_UP) + 0.05) at = null;
        if (at == null) {
            if (tick % 20 == 0) refuse(p);
            return false;
        }
        Vector go = new Vector(h.vel.x, 0, h.vel.z);
        body(p, r, at);
        // 転がっていた勢いと、走っていた状態を体に引きつぐ
        if (go.length() > 0.28) go.normalize().multiply(0.28);
        if (air) go.setY(Math.min(0, h.vel.y)); // 落ちている途中なら、そのまま落ちる
        if (go.length() > 0.03) p.setVelocity(go);
        if (r.ran || p.getCurrentInput().isSprint()) {
            r.runUntil = tick + 5;
            p.setSprinting(false); // 走っている扱いが残っていると、本人の画面に送られない
            keepRunning(p, r);
        }
        return true;
    }

    /** 空中の頭から体に戻る時の足元: 頭の下に体を戻した高さ。床があればその上。 */
    private static Location feetBelow(BigLoot h) {
        Location bottom = h.location().subtract(0, h.half.y, 0);
        org.bukkit.util.RayTraceResult floor = bottom.getWorld().rayTraceBlocks(bottom, new Vector(0, -1, 0), TUCK_UP, org.bukkit.FluidCollisionMode.NEVER, true);
        bottom.setY(floor == null ? bottom.getY() - TUCK_UP : floor.getHitPosition().getY());
        return bottom;
    }

    /** 体に戻った直後、前キーを押したままなら走らせる。画面側が受け取りそこねることがあるので、数tickは見直す。 */
    private void keepRunning(Player p, Raider r) {
        if (tick > r.runUntil) return;
        if (!p.getCurrentInput().isForward() || p.isSneaking() || r.carrying != null) r.runUntil = -1;
        else if (!p.isSprinting()) p.setSprinting(true);
    }

    private void body(Player p, Raider r, Location at) {
        if (r.head != null) loot.remove(r.head);
        r.head = null;
        r.state = Raider.State.ALIVE;
        r.tuckTick = tick;
        r.lastAt = null;
        r.sneaking = true; // 押し直すまで次の頭にはならない
        cam.free(r.id);
        at.setYaw(p.getLocation().getYaw());
        at.setPitch(p.getLocation().getPitch());
        p.teleport(at);
        p.setGameMode(GameMode.ADVENTURE);
        p.setFallDistance(0);
        syncArrows(p, r);
        Sfx.at(at, "tuck", 0.18, 1.15);
    }

    /** 足元 feet の近くで、人が立てる場所。なければ null。 */
    private static Location standing(Location feet) {
        double[] side = {0, 0.3, -0.3, 0.6, -0.6};
        for (double up : new double[]{0.02, 0.3, 0.6})
            for (double x : side)
                for (double z : side) {
                    Location l = feet.clone().add(x, up, z);
                    if (!l.getWorld().hasCollisionsIn(new org.bukkit.util.BoundingBox(l.getX() - 0.3, l.getY(), l.getZ() - 0.3, l.getX() + 0.3, l.getY() + 1.8, l.getZ() + 0.3))) return l;
                }
        return null;
    }

    /** 頭になっている人に敵の矢が当たった。体力がなくなると、そのまま倒れた頭になる。 */
    public void hurtHead(UUID owner, Player shooter, double dmg) {
        Raider r = raiders.get(owner), s = raider(shooter);
        Player p = r == null ? null : r.player();
        if (p == null || r.state != Raider.State.HEAD || s != null && s.side == r.side || practice || god(p)) return;
        if (p.getHealth() - dmg <= 0) {
            die(p, r, shooter);
            return;
        }
        p.setHealth(p.getHealth() - dmg);
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_HURT, 1f, 1.2f);
    }

    /** 頭が矢で壊された。 */
    public void headDestroyed(UUID owner) {
        Raider r = raiders.get(owner);
        if (r == null) return;
        r.head = null;
        feed.headBroken(tick, owner, name(owner), r.side);
    }

    private void revive(Player p, Raider r, Location at) {
        if (r.head != null) {
            loot.remove(r.head);
            r.head = null;
        }
        r.state = Raider.State.ALIVE;
        cam.free(r.id);
        p.setSpectatorTarget(null);
        at.setYaw(p.getLocation().getYaw());
        p.teleport(at);
        p.setGameMode(GameMode.ADVENTURE);
        heal(p);
        r.refill(false);
        kit(p, r);
        fx.clear(p);
        fx.pulse(p, PostFx.EXTRACT, tick + 20);
        Sfx.at(p.getLocation(), "revive", 1, 1);
    }

    /** 試合中にサーバーに入り直した。 */
    public void rejoin(Player p) {
        cam.free(p.getUniqueId());
        Raider r = raider(p);
        if (!running()) {
            if (plugin.lobby() != null) plugin.lobby().send(p);
            return;
        }
        if (r == null) {
            // 試合中に来た人は観戦。次の試合からロビーで参加できる
            p.getInventory().clear();
            p.setGameMode(GameMode.SPECTATOR);
            showBar(p);
            p.teleport(floor().spawn.get(Side.RED));
            return;
        }
        showBar(p);
        if (phase == Phase.RESULT && plugin.lobby() != null) {
            reset(p);
            plugin.lobby().view(p, 0);
            return;
        }
        Floor f = floor();
        if (phase == Phase.ROUND) {
            if (r.state != Raider.State.DOWN) {
                r.state = Raider.State.DOWN;
                r.head = null;
            }
            p.getInventory().clear();
            p.setGameMode(GameMode.SPECTATOR);
            p.teleport(f.spawn.get(r.side));
        } else {
            p.teleport(f.spawn.get(r.side));
            p.setGameMode(phase == Phase.RESULT ? GameMode.SPECTATOR : GameMode.ADVENTURE);
            if (phase == Phase.LOADOUT) {
                kit(p, r);
                LoadoutMenu.open(p, r);
            }
        }
    }

    public void quit(Player p) {
        cam.free(p.getUniqueId());
        Raider r = raider(p);
        if (r == null || phase != Phase.ROUND) return;
        if (r.alive() || r.state == Raider.State.HEAD) die(p, r, null);
    }

    private static void heal(Player p) {
        AttributeInstance a = p.getAttribute(Attribute.MAX_HEALTH);
        p.setHealth(a == null ? 20 : a.getValue());
        p.setFoodLevel(20);
        p.setFireTicks(0);
        p.clearActivePotionEffects();
    }

    private void reset(Player p) {
        fx.clear(p);
        carrySlow(p, null);
        p.getInventory().clear();
        cam.free(p.getUniqueId());
        p.setGameMode(GameMode.SURVIVAL);
        heal(p);
    }

    // ------------------------------------------------------------------ kit & arrows

    public void kit(Player p, Raider r) {
        cam.free(r.id);
        PlayerInventory inv = p.getInventory();
        inv.clear();
        for (int i = 0; i < 9; i++) inv.setItem(i, Items.bow());
        carrySlow(p, null);
        syncArrows(p, r);
    }

    /** 弓が使う矢の束（インベントリの見えない所に1スタック）を、選んでいる矢の本数に合わせる。 */
    public void syncArrows(Player p, Raider r) {
        if (r.count(r.arrow) == 0 && r.arrow != Arrow.NORMAL) { // 特殊矢を撃ちきって、普通の矢に戻った
            r.arrow = Arrow.NORMAL;
            r.nameUntil = tick + NAME;
        }
        int n = r.count(r.arrow);
        ItemStack cur = p.getInventory().getItem(SLOT_ARROWS);
        int have = cur == null ? 0 : cur.getAmount();
        if (n == 0) {
            if (cur != null) p.getInventory().setItem(SLOT_ARROWS, null);
        } else if (have != Math.min(64, n)) {
            p.getInventory().setItem(SLOT_ARROWS, Items.arrows(n));
        }
    }

    /** ホイールを下へ down 目盛り回した（負なら上へ）。上に回すと持っている物が遠ざかる。 */
    public void wheel(Player p, Raider r, int down) {
        if (!r.alive() || phase == Phase.RESULT) return;
        if (r.carrying != null) loot.reel(r.carrying, r.id, -down);
        else cycleArrow(p, r, down > 0 ? 1 : -1);
    }

    /** 切り替えた矢の名前を出す長さ（tick）。 */
    private static final int NAME = 30;

    /** ホイール: 次（dir が負なら前）の矢へ（普通の矢 → 選んだ特殊矢）。 */
    public void cycleArrow(Player p, Raider r, int dir) {
        List<Arrow> order = new ArrayList<>();
        order.add(Arrow.NORMAL);
        order.addAll(r.loadout);
        int start = Math.max(0, order.indexOf(r.arrow));
        for (int k = 1; k <= order.size(); k++) {
            Arrow a = order.get(Math.floorMod(start + k * dir, order.size()));
            if (r.count(a) > 0) {
                r.arrow = a;
                r.nameUntil = tick + NAME;
                break;
            }
        }
        syncArrows(p, r);
        Sfx.to(p, "select", 0.8, 1);
    }

    /** 撃った: 1本減らし、矢に種類と溜めを記録する。false なら撃てない。 */
    public boolean shoot(Player p, Raider r, AbstractArrow arrow, float force) {
        if (phase != Phase.ROUND || !r.alive() || r.carrying != null) return false;
        Arrow t = r.arrow;
        if (r.count(t) <= 0 || (t == Arrow.NORMAL && r.reloadUntil > 0)) return false;
        if (!practice || t == Arrow.NORMAL) r.take(t);
        if (t == Arrow.NORMAL && r.normal == 0) reload(p, r);
        arrow.getPersistentDataContainer().set(K.ARROW, PersistentDataType.STRING, t.id);
        arrow.getPersistentDataContainer().set(K.FORCE, PersistentDataType.FLOAT, force);
        arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
        if (t != Arrow.NORMAL) arrow.setGlowing(true);
        arrow.setTicksLived(ARROW_AGE);
        loot.track(arrow);
        Bukkit.getScheduler().runTask(plugin, () -> syncArrows(p, r));
        return true;
    }

    public void arrowLanded(AbstractArrow a, Location at) {
        Arrow t = Arrow.byId(a.getPersistentDataContainer().getOrDefault(K.ARROW, PersistentDataType.STRING, "arrow"));
        if (t == Arrow.SMOKE) {
            smokes.add(new Smoke(at.clone().add(0, 0.5, 0), tick));
            at.getWorld().playSound(at, Sound.BLOCK_FIRE_EXTINGUISH, 1f, 0.7f);
            a.remove();
        } else {
            // 矢は無限なので、刺さった矢は少しして消す
            Bukkit.getScheduler().runTaskLater(plugin, a::remove, t == Arrow.NORMAL ? 60L : 1L);
        }
    }

    /** 普通の矢のリロード（撃ち切ると自動、F で途中でも）。 */
    public void reload(Player p, Raider r) {
        if (phase != Phase.ROUND || !r.alive() || r.reloadUntil > 0 || r.normal >= Raider.MAG) return;
        r.reloadUntil = tick + RELOAD_TICKS;
        r.normal = 0;
        syncArrows(p, r);
        Sfx.at(p.getLocation(), "reload", 0.7, 1);
    }

    /** 傷を負わないまましばらくたつと、体力が少しずつ戻る（頭になっている間も）。 */
    private void heal(Player p, Raider r) {
        double hp = p.getHealth();
        if (hp < r.lastHealth) r.hurtAt = tick;
        AttributeInstance a = p.getAttribute(Attribute.MAX_HEALTH);
        double max = a == null ? 20 : a.getValue();
        if (s().healAfter > 0 && hp < max && tick - r.hurtAt >= s().healAfter * 20 && tick % 10 == 0) {
            hp = Math.min(max, hp + 1);
            p.setHealth(hp);
        }
        r.lastHealth = hp;
    }

    /** 切断矢が運んでいる人に当たった: 手が外れて1.5秒掴めない。 */
    public void cut(Player p, Raider r) {
        if (r.carrying == null) return;
        dropCarry(p, r);
        r.grabLockUntil = tick + 30;
        p.playSound(p.getLocation(), Sound.ENTITY_SHEEP_SHEAR, 1f, 0.8f);
    }

    /** F: 装備選択中は選び直し、ラウンド中はリロード。 */
    public void pressF(Player p, Raider r) {
        if (phase == Phase.LOADOUT) LoadoutMenu.open(p, r);
        else reload(p, r);
    }

    // ------------------------------------------------------------------ carrying（弓で左クリック: 掴む / シフト+左クリック: 降ろす / 右クリック: 投げる）

    /** 左クリック（腕振り）。持っていなければ掴む、持っていてシフト中なら降ろす。 */
    public void swing(Player p, Raider r) {
        if (phase != Phase.ROUND || !r.alive() || tick - r.lastUse <= 2) return;
        if (r.carrying == null) {
            tryGrab(p, r);
        } else if (p.isSneaking() && tick - r.carryTick >= 4) {
            dropCarry(p, r);
            p.playSound(p.getLocation(), Sound.BLOCK_WOOD_PLACE, 0.5f, 1.2f);
        }
    }

    /** 手を伸ばして掴める距離。 */
    private static final double REACH = 3.6;

    /** いま左クリックしたら掴む物。手がふさがっているときと弓を引いている間は null。 */
    private BigLoot aiming(Player p, Raider r) {
        if (!r.alive() || r.carrying != null || tick < r.grabLockUntil || p.isHandRaised()) return null;
        BigLoot b = loot.aim(p, REACH, new org.joml.Vector3d(), new double[1]);
        return b == null || tick < b.slipUntil ? null : b;
    }

    /** 目線の先の戦利品（頭も）を掴む。1つの物を掴めるのは1チーム3人まで。 */
    public void tryGrab(Player p, Raider r) {
        if (phase != Phase.ROUND || !r.alive() || r.carrying != null) return;
        if (tick < r.grabLockUntil) return;
        org.joml.Vector3d local = new org.joml.Vector3d();
        double[] dist = new double[1];
        BigLoot b = loot.aim(p, REACH, local, dist);
        if (b == null || tick < b.slipUntil) return;
        if (loot.grabbersOf(b, r.side) >= MAX_PER_TEAM) {
            refuse(p);
            return;
        }
        loot.grab(b, p, local, dist[0], tick);
        r.carrying = b;
        r.carryTick = tick;
        carrySlow(p, b);
        for (UUID u : b.grabbers.keySet()) {
            Player o = Bukkit.getPlayer(u);
            if (o != null && o != p) carrySlow(o, b);
        }
    }

    public void dropCarry(Player p, Raider r) {
        BigLoot b = r.carrying;
        if (b == null) return;
        r.carrying = null;
        loot.release(b, r.id);
        if (p != null) carrySlow(p, null);
        for (UUID u : b.grabbers.keySet()) {
            Player o = Bukkit.getPlayer(u);
            if (o != null) carrySlow(o, b);
        }
    }

    /** 掴んだまま右クリック: 押し出して投げる。 */
    public void shove(Player p, Raider r) {
        BigLoot b = r.carrying;
        if (b == null || tick - r.carryTick < 4) return;
        r.throwTick = tick;
        List<UUID> all = new ArrayList<>(b.grabbers.keySet());
        loot.shove(b, p);
        for (UUID u : all) onCarryLost(u);
    }

    /** 戦利品が壊れた・運び込まれた等で手から離れた。 */
    public void onCarryLost(UUID player) {
        Raider r = raiders.get(player);
        if (r == null) return;
        r.carrying = null;
        Player p = r.player();
        if (p != null) carrySlow(p, null);
    }

    /** 重い物ほど遅くなる（持つ人数で割る）。 */
    private void carrySlow(Player p, BigLoot b) {
        AttributeInstance speed = p.getAttribute(Attribute.MOVEMENT_SPEED);
        AttributeInstance jump = p.getAttribute(Attribute.JUMP_STRENGTH);
        if (speed != null) speed.removeModifier(CARRY_SPEED);
        if (jump != null) jump.removeModifier(CARRY_JUMP);
        if (jump != null) jump.removeModifier(LEASH_JUMP);
        if (p.getWalkSpeed() != WALK) p.setWalkSpeed(WALK);
        if (b == null) return;
        double share = b.mass / Math.max(1, b.grabbers.size());
        if (speed != null) speed.addModifier(new AttributeModifier(CARRY_SPEED, -Math.min(0.45, 0.07 * share), AttributeModifier.Operation.MULTIPLY_SCALAR_1, EquipmentSlotGroup.ANY));
        if (jump != null) jump.addModifier(new AttributeModifier(CARRY_JUMP, -Math.min(0.35, 0.06 * share), AttributeModifier.Operation.MULTIPLY_SCALAR_1, EquipmentSlotGroup.ANY));
    }

    private static final float WALK = 0.2f;
    private static final NamespacedKey LEASH_JUMP = new NamespacedKey("bowheist", "leash_jump");

    /**
     * 物が遅れて線が張ると、離れる向きには進みにくくなる（物の重さが足に返ってくる）。物の方へ戻る時は軽い。
     * lag は持つ距離より余計に離れている長さ、(x, z) は持つ人から物への向き。
     * 速さの補正（AttributeModifier）だと視野がせばまるので、視野が変わらない歩く速さのほうを変える。
     */
    public void leash(Player p, double lag, double x, double z) {
        double pull = Math.clamp((lag - 0.7) / 1.3, 0, 1);
        if (pull > 0) {
            org.bukkit.Input in = p.getCurrentInput();
            double f = (in.isForward() ? 1 : 0) - (in.isBackward() ? 1 : 0), s = (in.isLeft() ? 1 : 0) - (in.isRight() ? 1 : 0);
            double yaw = Math.toRadians(p.getLocation().getYaw());
            double mx = -Math.sin(yaw) * f + Math.cos(yaw) * s, mz = Math.cos(yaw) * f + Math.sin(yaw) * s;
            double n = Math.hypot(mx, mz) * Math.hypot(x, z);
            if (n > 1e-6 && (mx * x + mz * z) / n > 0.3) pull = 0;
        }
        float speed = WALK * (float) Math.max(0.05, 1 - Math.round(pull * 10) / 10.0);
        if (Math.abs(p.getWalkSpeed() - speed) > 1e-4) p.setWalkSpeed(speed);
        // 空中では歩く速さが効かないので、張りきっている間は跳んで抜けられないようにする
        AttributeInstance jump = p.getAttribute(Attribute.JUMP_STRENGTH);
        if (jump == null) return;
        boolean taut = pull > 0.6;
        if (taut == (jump.getModifier(LEASH_JUMP) != null)) return;
        if (taut) jump.addTransientModifier(new AttributeModifier(LEASH_JUMP, -0.8, AttributeModifier.Operation.MULTIPLY_SCALAR_1, EquipmentSlotGroup.ANY));
        else jump.removeModifier(LEASH_JUMP);
    }

    /** 飛んできた戦利品が当たった。 */
    public void hitByObject(Player p, Player source, double dmg, Vector knock) {
        if (god(p)) return;
        Raider r = raider(p);
        if (r == null || !r.alive() || phase != Phase.ROUND) return;
        p.setVelocity(p.getVelocity().add(knock));
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_HURT, 1f, 0.8f);
        if (dmg <= 0.5 || practice) return;
        if (p.getHealth() - dmg <= 0) die(p, r, source != null && !source.equals(p) ? source : null);
        else p.damage(dmg);
    }

    // ------------------------------------------------------------------ hud（Simple Voice Chat 前提なので味方の位置などは出さない）

    public void broadcast(Component c) {
        if (practice) return;
        for (Player p : Bukkit.getOnlinePlayers()) if (raiders.containsKey(p.getUniqueId()) || p.isOp()) p.sendMessage(c);
    }

    /** 上のHUD（ボスバーの名前）。人ごとに向きが違うので、バーも1人1本。 */
    private final Map<UUID, BossBar> bars = new HashMap<>();
    private final Map<UUID, Component> lowSent = new HashMap<>();
    /** 右上のお知らせ。上のHUDの次に出す2本目のボスバー。 */
    private final Map<UUID, BossBar> feedBars = new HashMap<>();

    private void showBar(Player p) {
        p.showBossBar(bars.computeIfAbsent(p.getUniqueId(), u -> BossBar.bossBar(Component.empty(), 0f, BossBar.Color.WHITE, BossBar.Overlay.PROGRESS)));
        showFeed(p);
    }

    private void showFeed(Player p) {
        p.showBossBar(feedBars.computeIfAbsent(p.getUniqueId(), u -> BossBar.bossBar(Component.empty(), 0f, BossBar.Color.WHITE, BossBar.Overlay.PROGRESS)));
    }

    private void hideBars() {
        bars.forEach((u, b) -> {
            Player p = Bukkit.getPlayer(u);
            if (p != null) p.hideBossBar(b);
        });
        feedBars.forEach((u, b) -> {
            Player p = Bukkit.getPlayer(u);
            if (p != null) p.hideBossBar(b);
        });
        bars.clear();
        feedBars.clear();
        feed.clear();
        lowSent.clear();
    }

    /** できない操作をした時の合図。文は出さず、鈍い音だけ。 */
    public static void refuse(Player p) {
        Sfx.to(p, "bump_stone", 0.7, 0.7);
    }

    private void hud() {
        for (Map.Entry<UUID, BossBar> e : bars.entrySet()) {
            Player p = Bukkit.getPlayer(e.getKey());
            if (p != null) e.getValue().name(phase == Phase.RESULT ? resultTop(raiders.get(e.getKey())) : Hud.top(top(p, raiders.get(e.getKey())))); // 同じ中身なら送られない
        }
        feedHud();
        for (Raider r : raiders.values()) {
            Player p = r.player();
            if (p != null) sendLow(p, r);
        }
    }

    private void feedHud() {
        for (Map.Entry<UUID, BossBar> e : feedBars.entrySet()) {
            Player p = Bukkit.getPlayer(e.getKey());
            if (p != null) e.getValue().name(feed.show(e.getKey(), tick, p.getWorld().getGameTime()));
        }
    }

    private void sendLow(Player p, Raider r) {
        Component c = low(p, r);
        // 変わった時と、消える前（約1秒おき）だけ送る
        if (tick % 20 >= 2 && c.equals(lowSent.put(p.getUniqueId(), c))) return;
        lowSent.put(p.getUniqueId(), c);
        p.sendActionBar(c);
    }

    private Hud.Top top(Player p, Raider r) {
        int left = Math.max(0, phaseEnd - tick);
        double move = -1;
        int moveSec = 0;
        boolean soon = false;
        Hud.Pointer pointer = null;
        if (phase == Phase.ROUND && !lastPads()) {
            int total = (active.isEmpty() ? s().firstPadSeconds : s().padSeconds) * 20;
            move = Math.max(0, moveAt - tick) / (double) Math.max(1, total);
            moveSec = Math.max(0, moveAt - tick + 19) / 20;
            soon = !next.isEmpty();
        }
        if (phase == Phase.ROUND && r != null) pointer = pointer(p, r);
        return new Hud.Top(vault(Side.RED), vault(Side.BLUE), (left + 19) / 20, round, ROUNDS, move, moveSec, soon, !active.isEmpty(), pointer, behind == null || !s().boost ? 0 : behind == Side.RED ? -1 : 1, glint(0));
    }

    /** HUDの縁を走る光の位置。6秒ごとに1.5秒だけ動かし、あとは 0（同じ中身なので送らない）。 */
    private double glint(int delay) {
        int t = (tick - delay + 120) % 120;
        return t < 30 ? t / 30.0 : 0;
    }

    /** 自分の搬入口（開いていなければ次の場所）の向きと距離。 */
    private Hud.Pointer pointer(Player p, Raider r) {
        Floor.Exit e = pad(r.side);
        boolean open = e != null;
        if (e == null && next.containsKey(r.side)) e = floor().exits.get(next.get(r.side));
        if (e == null) return null;
        Location c = e.center(), l = p.getLocation();
        double dx = c.getX() - l.getX(), dz = c.getZ() - l.getZ();
        double yaw = Math.toDegrees(Math.atan2(-dx, dz));
        double turn = ((yaw - l.getYaw()) % 360 + 360) % 360 / 360;
        return new Hud.Pointer(turn, (int) Math.round(Math.sqrt(dx * dx + dz * dz)), open);
    }

    private Component low(Player p, Raider r) {
        if (phase == Phase.RESULT) return ResultHud.low(row(r, r), tick - phaseStart);
        if (phase == Phase.ROUND && r.state == Raider.State.DOWN) {
            int total = (active.isEmpty() ? s().firstPadSeconds : s().padSeconds) * 20, left = Math.max(0, Math.min(moveAt, phaseEnd) - tick);
            return Hud.down(r.head == null ? 0 : BigTypeHp.HEAD - r.head.headHits, BigTypeHp.HEAD, left / (double) Math.max(1, total), (left + 19) / 20, glint(20));
        }
        if (phase == Phase.ROUND && r.state == Raider.State.HEAD) {
            AttributeInstance a = p.getAttribute(Attribute.MAX_HEALTH);
            return Hud.tucked(p.getHealth() / (a == null ? 20 : a.getValue()), (int) Math.ceil(p.getHealth()), glint(20));
        }
        Hud.Carry carry = null;
        if (r.carrying != null) {
            BigLoot b = r.carrying;
            int need = b.isHead() ? 1 : (int) Math.ceil(b.mass * BigLoot.G / LootManager.STRENGTH);
            carry = new Hud.Carry(b.isHead() ? -1 : b.value(), b.condition(), b.grabbers.size(), need);
        }
        List<Hud.Ammo> special = new ArrayList<>();
        for (Arrow a : r.loadout) special.add(new Hud.Ammo(a, phase == Phase.LOADOUT ? 2 : r.count(a), a == r.arrow));
        double reload = r.reloadUntil > 0 ? Math.max(0, Math.min(1, 1 - (r.reloadUntil - tick) / (double) RELOAD_TICKS)) : -1;
        return Hud.low(new Hud.Low(r.normal, Raider.MAG, reload, r.arrow == Arrow.NORMAL, special,
                r.coins > 0 ? Math.max(1, r.shards.size()) : r.shards.size(), Raider.MAX_SHARDS, r.shardValue(), carry, tick < r.nameUntil ? r.arrow : null, reload >= 0 ? 0 : glint(20)));
    }

    private static final class BigTypeHp {
        static final int HEAD = io.github.savamiso2.bowheist.loot.BigType.HEAD.hp;
    }
}

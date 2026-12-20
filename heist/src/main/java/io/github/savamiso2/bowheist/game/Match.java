package io.github.savamiso2.bowheist.game;

import io.github.savamiso2.bowheist.BowHeistPlugin;
import io.github.savamiso2.bowheist.K;
import io.github.savamiso2.bowheist.Settings;
import io.github.savamiso2.bowheist.hud.Glyph;
import io.github.savamiso2.bowheist.hud.PostFx;
import io.github.savamiso2.bowheist.loot.BigLoot;
import io.github.savamiso2.bowheist.loot.Items;
import io.github.savamiso2.bowheist.loot.LootManager;
import io.github.savamiso2.bowheist.loot.LootType;
import io.github.savamiso2.bowheist.pouch.PouchItem;
import io.github.savamiso2.bowheist.pouch.PouchMenu;
import io.github.savamiso2.bowheist.pouch.ShopMenu;
import io.github.savamiso2.bowheist.world.Dungeon;
import io.github.savamiso2.bowheist.world.Floor;
import io.github.savamiso2.bowheist.world.VoidGenerator;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.title.Title;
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
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 試合の進行。準備 → 1階 → ショップ → 2階 → ショップ → 3階 → 結果。
 * 勝敗は持ち帰った価値（金庫）の合計だけで決まる。ショップで使うと金庫が減る。
 */
public final class Match {
    public enum Phase { IDLE, PREP, FLOOR, SHOP, RESULT }

    public static final int SLOT_BOW = 0, SLOT_POUCH = 8, SLOT_ARROWS = 9;
    private static final NamespacedKey CARRY_SPEED = new NamespacedKey(K.NS, "carry_speed");
    private static final NamespacedKey CARRY_JUMP = new NamespacedKey(K.NS, "carry_jump");

    private final BowHeistPlugin plugin;
    private final Map<UUID, Raider> raiders = new LinkedHashMap<>();
    /** /heist leave した人（自動振り分けに入れない。観戦・進行役用）。 */
    private final Set<UUID> optedOut = new HashSet<>();
    private final Map<Side, Integer> vault = new EnumMap<>(Side.class);
    private final Map<Side, Boolean> wiped = new EnumMap<>(Side.class);
    private final LootManager loot = new LootManager(this);
    private final PostFx fx = new PostFx();
    private final BossBar bar = BossBar.bossBar(Component.empty(), 1f, BossBar.Color.YELLOW, BossBar.Overlay.PROGRESS);
    private final List<double[]> smokes = new ArrayList<>(); // x,y,z,untilTick
    private Phase phase = Phase.IDLE;
    private int tick, phaseStart, phaseEnd, floorIndex;
    private boolean exitsOpen;
    private Floor[] floors;
    private World world;

    public Match(BowHeistPlugin plugin) {
        this.plugin = plugin;
    }

    // ------------------------------------------------------------------ accessors

    public Phase phase() { return phase; }
    public int tick() { return tick; }
    public LootManager loot() { return loot; }
    public PostFx fx() { return fx; }
    public boolean running() { return phase != Phase.IDLE; }
    public int vault(Side s) { return vault.getOrDefault(s, 0); }
    public Collection<Raider> raiders() { return raiders.values(); }

    public Raider raider(Player p) {
        return p == null ? null : raiders.get(p.getUniqueId());
    }

    private Settings s() {
        return plugin.settings();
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
        p.sendMessage(Component.text(side.label + "チームに入りました", side.color));
    }

    public void leave(Player p) {
        optedOut.add(p.getUniqueId());
        p.sendMessage(Component.text("参加をやめました（自動のチーム分けにも入りません）", NamedTextColor.GRAY));
        Raider r = raiders.remove(p.getUniqueId());
        if (r != null) {
            if (r.carrying != null) loot.release(r.carrying, p.getUniqueId());
            for (Side s : Side.values()) team(s).removeEntry(p.getName());
            reset(p);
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
        world.setTime(18000);
        Dungeon d = new Dungeon(world, System.nanoTime());
        floors = new Floor[3];
        for (int i = 0; i < 3; i++) floors[i] = d.build(i);
        for (Side s : Side.values()) {
            vault.put(s, s().startingVault);
            wiped.put(s, false);
        }
        for (Raider r : raiders.values()) {
            r.pouch.rows = 4;
            r.pouchExpanded = false;
            r.pouch.starter();
            r.banked = 0;
            r.kills = 0;
            r.deaths = 0;
            r.carrying = null;
            r.arrow = LootType.ARROW;
        }
        for (Player p : Bukkit.getOnlinePlayers()) p.showBossBar(bar);
        floorIndex = 0;
        prepare(0, s().prepSeconds, Phase.PREP);
        broadcast(Component.text("持ち帰り戦を始めます。3階ぶんの宝を持ち帰り、金庫の合計で勝負です。", Items.GOLD));
        return null;
    }

    private void prepare(int idx, int seconds, Phase ph) {
        phase = ph;
        floorIndex = idx;
        phaseStart = tick;
        phaseEnd = tick + seconds * 20;
        Floor f = floors[idx];
        Dungeon.gates(f, true);
        for (Floor.Exit e : f.exits) Dungeon.paintExit(e, false);
        for (Raider r : raiders.values()) {
            Player p = r.player();
            r.state = Raider.State.WAITING;
            r.extractTicks = 0;
            r.respawnAt = -1;
            if (p == null) continue;
            p.teleport(f.spawn.get(r.side));
            p.setGameMode(GameMode.ADVENTURE);
            heal(p);
            kit(p, r);
            fx.clear(p);
            ShopMenu.open(p, r, () -> vault(r.side));
        }
        broadcast(Component.text("第" + (idx + 1) + "階の準備。ショップで買い物ができます（F でショップ、ポーチはアイテムから）", NamedTextColor.YELLOW));
    }

    private void beginFloor() {
        Floor f = floors[floorIndex];
        phase = Phase.FLOOR;
        phaseStart = tick;
        phaseEnd = tick + s().floorSeconds[floorIndex] * 20;
        exitsOpen = false;
        Dungeon.gates(f, false);
        loot.populate(f);
        for (Raider r : raiders.values()) {
            Player p = r.player();
            if (p == null) continue;
            p.closeInventory();
            r.state = Raider.State.INSIDE;
            p.showTitle(Title.title(Component.text("第" + (floorIndex + 1) + "階", Items.GOLD),
                    Component.text(floorIndex < 2 ? "自陣の角の出口から持ち帰れ" : "出口は中央に1つだけ。復帰なし", NamedTextColor.WHITE),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(500))));
            p.playSound(p.getLocation(), Sound.BLOCK_IRON_DOOR_OPEN, 1f, 0.7f);
        }
    }

    private void endFloor() {
        Floor f = floors[floorIndex];
        // 残っていた人は持ち物を失う
        for (Raider r : raiders.values()) {
            Player p = r.player();
            if (r.inside()) {
                if (r.carrying != null) dropCarry(p, r);
                r.pouch.items.removeIf(i -> i.type.kind == LootType.Kind.VALUABLE);
                if (p != null) p.sendMessage(Component.text("時間切れ。持っていた宝を失いました", NamedTextColor.RED));
                r.state = Raider.State.DEAD;
            }
            if (r.state == Raider.State.DEAD) r.pouch.starter();
        }
        if (floorIndex == 2) {
            for (Side s : Side.values()) {
                boolean any = raiders.values().stream().anyMatch(r -> r.side == s);
                boolean someoneOut = raiders.values().stream().anyMatch(r -> r.side == s && r.state == Raider.State.EXTRACTED);
                if (any && !someoneOut && !wiped.get(s)) {
                    wiped.put(s, true);
                    int lost = (int) Math.round(vault(s) * s().wipePenalty);
                    vault.put(s, vault(s) - lost);
                    broadcast(Component.text(s.label + "チームは最終階で全滅。金庫 -" + lost, s.color));
                }
            }
        }
        loot.clear();
        smokes.clear();
        for (Floor.Exit e : f.exits) Dungeon.paintExit(e, false);
        if (floorIndex < 2) prepare(floorIndex + 1, s().shopSeconds, Phase.SHOP);
        else result();
    }

    private void result() {
        phase = Phase.RESULT;
        phaseStart = tick;
        phaseEnd = tick + s().resultSeconds * 20;
        int red = vault(Side.RED), blue = vault(Side.BLUE);
        Side win = red == blue ? null : red > blue ? Side.RED : Side.BLUE;
        Component head = win == null ? Component.text("引き分け", NamedTextColor.WHITE)
                : Component.text(win.label + "チームの勝ち", win.color);
        Component sub = Component.text("赤 " + Glyph.money(red), Side.RED.color)
                .append(Component.text("  -  ", NamedTextColor.GRAY))
                .append(Component.text("青 " + Glyph.money(blue), Side.BLUE.color));
        for (Raider r : raiders.values()) {
            Player p = r.player();
            if (p == null) continue;
            p.setGameMode(GameMode.SPECTATOR);
            p.showTitle(Title.title(head, sub));
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        }
        broadcast(Component.text("―― 結果 ――", Items.GOLD));
        broadcast(sub);
        raiders.values().stream().sorted((a, b) -> b.banked - a.banked).limit(5).forEach(r -> {
            Player p = r.player();
            broadcast(Component.text("  " + (p == null ? "?" : p.getName()) + "  持ち帰り " + Glyph.money(r.banked)
                    + "  K" + r.kills + " / D" + r.deaths, r.side.color));
        });
    }

    public void stop(boolean announce) {
        if (phase == Phase.IDLE) return;
        loot.clear();
        smokes.clear();
        phase = Phase.IDLE;
        World main = Bukkit.getWorlds().getFirst();
        for (Player p : Bukkit.getOnlinePlayers()) p.hideBossBar(bar);
        for (Raider r : raiders.values()) {
            Player p = r.player();
            if (p == null) continue;
            reset(p);
            p.teleport(main.getSpawnLocation());
        }
        if (announce) broadcast(Component.text("持ち帰り戦を終了しました", NamedTextColor.GRAY));
    }

    /** 次の段階へ飛ばす（テスト用）。 */
    public void skip() {
        if (phase == Phase.PREP || phase == Phase.SHOP) phaseEnd = tick;
        else if (phase == Phase.FLOOR) phaseEnd = tick;
        else if (phase == Phase.RESULT) phaseEnd = tick;
    }

    // ------------------------------------------------------------------ tick

    public void update() {
        tick++;
        if (phase == Phase.IDLE) return;
        switch (phase) {
            case PREP, SHOP -> {
                if (tick >= phaseEnd) beginFloor();
            }
            case FLOOR -> floorTick();
            case RESULT -> {
                if (tick >= phaseEnd) stop(false);
            }
            default -> {}
        }
        if (phase == Phase.IDLE) return;
        if (tick % 5 == 0) hud();
        for (Raider r : raiders.values()) {
            Player p = r.player();
            if (p == null) continue;
            p.setFoodLevel(20);
            p.setSaturation(5);
            Set<Key> want = new HashSet<>();
            if (r.state == Raider.State.DEAD) want.add(PostFx.DOWNED);
            if (r.inside()) {
                if (r.carrying != null) want.add(PostFx.CARRY);
                if (p.getHealth() <= 6) want.add(PostFx.LOW_HEALTH);
            }
            fx.apply(p, want, tick);
        }
    }

    private void floorTick() {
        Floor f = floors[floorIndex];
        int elapsed = tick - phaseStart;
        if (!exitsOpen && elapsed >= s().exitOpenSeconds[floorIndex] * 20) {
            exitsOpen = true;
            for (Floor.Exit e : f.exits) Dungeon.paintExit(e, true);
            broadcast(Component.text("出口が開いた！", Items.GOLD));
            for (Raider r : raiders.values()) {
                Player p = r.player();
                if (p != null) p.playSound(p.getLocation(), Sound.BLOCK_BELL_USE, 1f, 1f);
            }
        }
        if (exitsOpen && tick % 10 == 0) {
            for (Floor.Exit e : f.exits) {
                Particle.DustOptions dust = new Particle.DustOptions(
                        e.side() == null ? org.bukkit.Color.fromRGB(0xF2C14E) : e.side() == Side.RED ? org.bukkit.Color.fromRGB(0xE2595E) : org.bukkit.Color.fromRGB(0x4F9BE8), 1.4f);
                f.world.spawnParticle(Particle.DUST, e.center().clone().add(0, 0.6, 0), 12, 1.0, 0.5, 1.0, dust);
            }
        }

        for (Raider r : raiders.values()) {
            Player p = r.player();
            if (p == null) continue;
            if (r.inside()) {
                // 出口の上に立ち続けたら持ち帰り
                boolean onPad = false;
                if (exitsOpen) {
                    for (Floor.Exit e : f.exits) {
                        if (e.usableBy(r.side) && e.pad().contains(p.getLocation().toVector())) onPad = true;
                    }
                }
                r.extractTicks = onPad ? r.extractTicks + 1 : 0;
                if (r.extractTicks >= s().extractSeconds * 20) extract(p, r);
                if (tick % 10 == 0) syncArrows(p, r);
            } else if (r.state == Raider.State.DEAD && r.respawnAt > 0 && tick >= r.respawnAt) {
                respawn(p, r);
            }
        }

        // 煙
        Iterator<double[]> it = smokes.iterator();
        while (it.hasNext()) {
            double[] sm = it.next();
            if (tick > sm[3]) {
                it.remove();
                continue;
            }
            Location c = new Location(f.world, sm[0], sm[1], sm[2]);
            if (tick % 3 == 0) f.world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, c, 6, 1.6, 0.8, 1.6, 0.005);
            for (Raider r : raiders.values()) {
                Player p = r.player();
                if (p != null && r.inside() && p.getLocation().distanceSquared(c) < 3.5 * 3.5) fx.pulse(p, PostFx.SMOKE, tick + 8);
            }
            for (var e : f.world.getNearbyEntitiesByType(Mob.class, c, 4)) e.setTarget(null);
        }

        loot.tick(tick);
        loot.tickCaches();
        padDeposits(f);

        boolean anyoneLeft = raiders.values().stream().anyMatch(r -> r.inside() || (r.state == Raider.State.DEAD && r.respawnAt > 0));
        if (tick >= phaseEnd || !anyoneLeft) endFloor();
    }

    // ------------------------------------------------------------------ players

    private void extract(Player p, Raider r) {
        int value = 0;
        int n = 0;
        for (PouchItem i : r.pouch.takeValuables()) {
            value += i.value;
            n++;
        }
        if (r.carrying != null) {
            BigLoot b = r.carrying;
            value += b.value();
            n++;
            loot.remove(b);
        }
        vault.put(r.side, vault(r.side) + value);
        r.banked += value;
        r.state = Raider.State.EXTRACTED;
        r.extractTicks = 0;
        p.closeInventory();
        p.setGameMode(GameMode.SPECTATOR);
        fx.pulse(p, PostFx.EXTRACT, tick + 25);
        p.showTitle(Title.title(Component.text("持ち帰り  +" + Glyph.money(value), Items.GOLD),
                Component.text(n + "個を金庫へ。階の終わりまで観戦", NamedTextColor.WHITE),
                Title.Times.times(Duration.ofMillis(100), Duration.ofSeconds(2), Duration.ofMillis(600))));
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.3f);
        broadcast(Component.text(p.getName() + " が " + Glyph.money(value) + " を持ち帰った", r.side.color));
    }

    /** 倒れた。持ち物はその場に遺品袋として残る。 */
    public void die(Player p, Raider r, Player killer) {
        Location at = p.getLocation();
        if (r.carrying != null) dropCarry(p, r);
        loot.dropBag(at.clone().add(0, 0.3, 0), new ArrayList<>(r.pouch.items), p.getName());
        r.pouch.items.clear();
        r.selected = null;
        r.deaths++;
        r.state = Raider.State.DEAD;
        r.respawnAt = floorIndex < 2 ? tick + s().respawnSeconds * 20 : -1;
        p.closeInventory();
        p.getInventory().clear();
        p.setGameMode(GameMode.SPECTATOR);
        heal(p);
        p.playSound(at, Sound.ENTITY_PLAYER_DEATH, 1f, 0.8f);
        Raider kr = raider(killer);
        if (kr != null) kr.kills++;
        Component msg = killer != null
                ? Component.text(killer.getName(), kr == null ? NamedTextColor.WHITE : kr.side.named)
                .append(Component.text(" → ", NamedTextColor.GRAY)).append(Component.text(p.getName(), r.side.named))
                : Component.text(p.getName() + " が倒れた", r.side.named);
        broadcast(msg);
        p.showTitle(Title.title(Component.text("倒れた", NamedTextColor.RED),
                Component.text(r.respawnAt > 0 ? s().respawnSeconds + "秒後に自陣から復帰" : "この階では復帰なし", NamedTextColor.WHITE)));
    }

    private void respawn(Player p, Raider r) {
        Floor f = floors[floorIndex];
        r.state = Raider.State.INSIDE;
        r.respawnAt = -1;
        r.pouch.starter();
        p.teleport(f.spawn.get(r.side));
        p.setGameMode(GameMode.ADVENTURE);
        heal(p);
        kit(p, r);
        fx.clear(p);
        p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.6f, 1.4f);
    }

    /** 試合中にサーバーに入り直した。 */
    public void rejoin(Player p) {
        Raider r = raider(p);
        if (r == null || !running()) return;
        p.showBossBar(bar);
        Floor f = floors[floorIndex];
        p.teleport(f.spawn.get(r.side));
        if (phase == Phase.FLOOR) {
            r.state = Raider.State.DEAD;
            r.respawnAt = floorIndex < 2 ? tick + 100 : -1;
            p.setGameMode(GameMode.SPECTATOR);
        } else {
            p.setGameMode(GameMode.ADVENTURE);
            kit(p, r);
        }
    }

    public void quit(Player p) {
        Raider r = raider(p);
        if (r == null || phase != Phase.FLOOR) return;
        if (r.inside()) die(p, r, null);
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
        p.setGameMode(GameMode.SURVIVAL);
        heal(p);
    }

    // ------------------------------------------------------------------ kit & arrows

    public void kit(Player p, Raider r) {
        PlayerInventory inv = p.getInventory();
        inv.clear();
        inv.setItem(SLOT_BOW, Items.bow());
        inv.setItem(SLOT_POUCH, Items.pouch());
        inv.setHeldItemSlot(SLOT_BOW);
        carrySlow(p, null);
        syncArrows(p, r);
    }

    /** 弓が使う矢の束（インベントリの見えない所に1スタック）を、ポーチの中身に合わせる。 */
    public void syncArrows(Player p, Raider r) {
        if (r.pouch.count(r.arrow) == 0) r.arrow = LootType.ARROW;
        int n = r.pouch.count(r.arrow);
        ItemStack cur = p.getInventory().getItem(SLOT_ARROWS);
        int have = cur == null ? 0 : cur.getAmount();
        if (n == 0) {
            if (cur != null) p.getInventory().setItem(SLOT_ARROWS, null);
        } else if (have != Math.min(64, n)) {
            p.getInventory().setItem(SLOT_ARROWS, Items.arrows(n));
        }
    }

    public void cycleArrow(Player p, Raider r) {
        int start = 0;
        for (int i = 0; i < LootType.ARROWS.length; i++) if (LootType.ARROWS[i] == r.arrow) start = i;
        for (int k = 1; k <= LootType.ARROWS.length; k++) {
            LootType t = LootType.ARROWS[(start + k) % LootType.ARROWS.length];
            if (r.pouch.count(t) > 0) {
                r.arrow = t;
                break;
            }
        }
        syncArrows(p, r);
        p.playSound(p.getLocation(), Sound.ITEM_CROSSBOW_LOADING_MIDDLE, 0.6f, 1.3f);
        p.sendActionBar(Component.text("次の矢: " + r.arrow.name + "（" + r.pouch.count(r.arrow) + "）", Items.GOLD));
    }

    /** 撃った: ポーチから1本減らし、矢に種類と溜めを記録する。false なら撃てない。 */
    public boolean shoot(Player p, Raider r, AbstractArrow arrow, float force) {
        if (phase != Phase.FLOOR || !r.inside() || r.carrying != null) return false;
        LootType t = r.arrow;
        if (!r.pouch.take(t, 1)) return false;
        arrow.getPersistentDataContainer().set(K.ARROW, PersistentDataType.STRING, t.id);
        arrow.getPersistentDataContainer().set(K.FORCE, PersistentDataType.FLOAT, force);
        arrow.setPickupStatus(t == LootType.ARROW ? AbstractArrow.PickupStatus.ALLOWED : AbstractArrow.PickupStatus.DISALLOWED);
        if (t != LootType.ARROW) arrow.setGlowing(true);
        loot.track(arrow);
        Bukkit.getScheduler().runTask(plugin, () -> syncArrows(p, r));
        return true;
    }

    public void arrowLanded(AbstractArrow a, Location at) {
        String t = a.getPersistentDataContainer().get(K.ARROW, PersistentDataType.STRING);
        if (t == null) return;
        if (LootType.ARROW_SMOKE.id.equals(t)) {
            smokes.add(new double[]{at.getX(), at.getY() + 0.5, at.getZ(), tick + 160});
            at.getWorld().playSound(at, Sound.BLOCK_FIRE_EXTINGUISH, 1f, 0.7f);
            a.remove();
        } else if (LootType.ARROW_SOUND.id.equals(t)) {
            at.getWorld().playSound(at, Sound.BLOCK_BELL_USE, 1.5f, 1.4f);
            at.getWorld().spawnParticle(Particle.NOTE, at.clone().add(0, 0.5, 0), 6, 0.4, 0.3, 0.4);
            reveal(a, at);
            a.remove();
        } else if (LootType.ARROW_HEAVY.id.equals(t)) {
            a.remove();
        }
    }

    public boolean pickupArrow(Player p, Raider r, AbstractArrow a) {
        if (!r.inside()) return false;
        if (r.pouch.add(new PouchItem(LootType.ARROW, 0, 1, null)) != 0) return false;
        p.playSound(p.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.4f, 1.6f);
        syncArrows(p, r);
        return true;
    }

    // ------------------------------------------------------------------ carrying（弓で左クリック: 掴む / シフト+左クリック: 降ろす / 右クリック: 投げる）

    /** 左クリック（腕振り）。持っていなければ掴む、持っていてシフト中なら降ろす。 */
    public void swing(Player p, Raider r) {
        if (phase != Phase.FLOOR || !r.inside() || tick - r.lastUse <= 2) return;
        if (r.carrying == null) {
            tryGrab(p, r);
        } else if (p.isSneaking() && tick - r.carryTick >= 4) {
            dropCarry(p, r);
            p.playSound(p.getLocation(), Sound.BLOCK_WOOD_PLACE, 0.5f, 1.2f);
        }
    }

    /** 目線の先の大物を掴む。 */
    public void tryGrab(Player p, Raider r) {
        if (phase != Phase.FLOOR || !r.inside() || r.carrying != null) return;
        org.joml.Vector3d local = new org.joml.Vector3d();
        double[] dist = new double[1];
        BigLoot b = loot.aim(p, 3.6, local, dist);
        if (b == null) return;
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

    /** 大物が壊れた・持ち帰られた等で手から離れた。 */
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
        if (b == null) return;
        double share = b.mass / Math.max(1, b.grabbers.size());
        if (speed != null) speed.addModifier(new AttributeModifier(CARRY_SPEED, -Math.min(0.45, 0.07 * share), AttributeModifier.Operation.MULTIPLY_SCALAR_1, EquipmentSlotGroup.ANY));
        if (jump != null) jump.addModifier(new AttributeModifier(CARRY_JUMP, -Math.min(0.35, 0.06 * share), AttributeModifier.Operation.MULTIPLY_SCALAR_1, EquipmentSlotGroup.ANY));
    }

    /** 飛んできた大物が当たった。 */
    public void hitByObject(Player p, Player source, double dmg, Vector knock) {
        Raider r = raider(p);
        if (r == null || !r.inside() || phase != Phase.FLOOR) return;
        p.setVelocity(p.getVelocity().add(knock));
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_HURT, 1f, 0.8f);
        if (dmg <= 0.5) return;
        if (p.getHealth() - dmg <= 0) die(p, r, source != null && !source.equals(p) ? source : null);
        else p.damage(dmg);
    }

    /** 出口の床に置かれた（投げ込まれた）大物は、少し止まっていれば持ち帰り扱い。 */
    private void padDeposits(Floor f) {
        if (!exitsOpen) return;
        for (BigLoot b : new ArrayList<>(loot.bigs)) {
            Floor.Exit in = null;
            Vector c = new Vector(b.pos.x, b.pos.y, b.pos.z);
            for (Floor.Exit e : f.exits) if (e.pad().clone().expand(0, 0.5, 0).contains(c)) in = e;
            if (in == null || b.held()) {
                b.padTicks = 0;
                continue;
            }
            Raider last = b.lastToucher == null ? null : raiders.get(b.lastToucher);
            Side side = in.side() != null ? in.side() : last == null ? null : last.side;
            if (side == null) continue;
            if (++b.padTicks < 40) {
                if (b.padTicks % 10 == 0) f.world.spawnParticle(Particle.WAX_ON, b.location(), 6, 0.3, 0.3, 0.3);
                continue;
            }
            int v = b.value();
            vault.put(side, vault(side) + v);
            if (last != null && last.side == side) last.banked += v;
            loot.remove(b);
            f.world.playSound(in.center(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.5f);
            broadcast(Component.text(b.type.name + "（" + Glyph.money(v) + "）が" + side.label + "の金庫へ", side.color));
        }
    }

    /** 音矢: 当たった所の近くにいる、撃った人の敵を3秒光らせる。 */
    private void reveal(AbstractArrow a, Location at) {
        if (!(a.getShooter() instanceof Player shooter)) return;
        Raider sr = raider(shooter);
        for (Player p : at.getWorld().getNearbyPlayers(at, 8)) {
            Raider r = raider(p);
            if (r == null || !r.inside() || (sr != null && r.side == sr.side)) continue;
            p.setGlowing(true);
            p.playSound(p.getLocation(), Sound.BLOCK_BELL_RESONATE, 0.6f, 1.6f);
            Bukkit.getScheduler().runTaskLater(plugin, () -> p.setGlowing(false), 60L);
        }
    }

    // ------------------------------------------------------------------ pouch / shop hooks

    public final PouchMenu.Actions pouchActions = new PouchMenu.Actions() {
        @Override
        public void drop(Player p, Raider r, PouchItem item) {
            Vector v = p.getEyeLocation().getDirection().multiply(0.3);
            loot.drop(p.getLocation().add(0, 1.2, 0), item, v);
            syncArrows(p, r);
        }

        @Override
        public void useBandage(Player p, Raider r, PouchItem item) {
            AttributeInstance a = p.getAttribute(Attribute.MAX_HEALTH);
            double max = a == null ? 20 : a.getValue();
            p.setHealth(Math.min(max, p.getHealth() + 8));
            p.playSound(p.getLocation(), Sound.ITEM_ARMOR_EQUIP_LEATHER, 1f, 1.4f);
        }
    };

    public boolean pay(Raider r, int price) {
        if (vault(r.side) < price) return false;
        vault.put(r.side, vault(r.side) - price);
        return true;
    }

    public void openPouch(Player p, Raider r) {
        PouchMenu.open(p, r);
    }

    /** チェスト・樽を右クリック: あさる画面を開く。 */
    public void openCache(Player p, Raider r, org.bukkit.block.Block block) {
        if (phase != Phase.FLOOR || !r.inside() || r.carrying != null) return;
        io.github.savamiso2.bowheist.loot.CacheMenu.Cache c = loot.cacheAt(block);
        if (c == null) return;
        io.github.savamiso2.bowheist.loot.CacheMenu.open(p, r, c);
    }

    public void openShop(Player p, Raider r) {
        ShopMenu.open(p, r, () -> vault(r.side));
    }

    // ------------------------------------------------------------------ misc

    public void broadcast(Component c) {
        for (Player p : Bukkit.getOnlinePlayers()) if (raiders.containsKey(p.getUniqueId()) || p.isOp()) p.sendMessage(c);
    }

    private static String clock(int ticks) {
        int s = Math.max(0, ticks) / 20;
        return s / 60 + ":" + String.format("%02d", s % 60);
    }

    private void hud() {
        int left = phaseEnd - tick;
        float progress = Math.max(0f, Math.min(1f, left / (float) Math.max(1, phaseEnd - phaseStart)));
        TextComponent.Builder b = Component.text();
        Component vaults = Component.text().append(Glyph.icon(Glyph.COIN)).append(Component.text(" 赤 " + Glyph.money(vault(Side.RED)), Side.RED.color))
                .append(Component.text("   ")).append(Component.text("青 " + Glyph.money(vault(Side.BLUE)), Side.BLUE.color)).build();
        switch (phase) {
            case PREP, SHOP -> b.append(Component.text("第" + (floorIndex + 1) + "階の準備  ", NamedTextColor.WHITE))
                    .append(Glyph.icon(Glyph.CLOCK)).append(Component.text(" " + clock(left) + "     ", NamedTextColor.WHITE)).append(vaults);
            case FLOOR -> {
                int open = phaseStart + s().exitOpenSeconds[floorIndex] * 20 - tick;
                b.append(Component.text("第" + (floorIndex + 1) + "階  ", Items.GOLD))
                        .append(Glyph.icon(Glyph.CLOCK)).append(Component.text(" " + clock(left) + "     ", NamedTextColor.WHITE))
                        .append(Glyph.icon(Glyph.EXIT))
                        .append(exitsOpen ? Component.text(" 出口 開放中     ", Items.GOLD)
                                : Component.text(" 出口まで " + clock(open) + "     ", Items.MUTED))
                        .append(vaults);
            }
            case RESULT -> b.append(Component.text("結果  ", Items.GOLD)).append(vaults);
            default -> {}
        }
        bar.name(b.build());
        bar.progress(progress);
        bar.color(phase == Phase.FLOOR && exitsOpen ? BossBar.Color.YELLOW : BossBar.Color.WHITE);

        for (Raider r : raiders.values()) {
            Player p = r.player();
            if (p == null) continue;
            p.sendActionBar(actionBar(p, r));
        }
    }

    private Component actionBar(Player p, Raider r) {
        TextColor muted = Items.MUTED;
        if (phase == Phase.RESULT) return Component.text("持ち帰り " + Glyph.money(r.banked), Items.GOLD);
        if (r.state == Raider.State.EXTRACTED) return Component.text("持ち帰り済み。階の終わりまで観戦", Items.GOLD);
        if (r.state == Raider.State.DEAD) {
            return r.respawnAt > 0 ? Component.text("復帰まで " + Math.max(0, (r.respawnAt - tick) / 20 + 1) + "秒", NamedTextColor.RED)
                    : Component.text("この階では復帰なし（観戦中）", NamedTextColor.RED);
        }
        if (r.extractTicks > 0) {
            int total = s().extractSeconds * 20;
            int done = Math.min(10, r.extractTicks * 10 / total);
            return Component.text("持ち帰り中  " + "■".repeat(done) + "□".repeat(10 - done), Items.GOLD);
        }
        if (r.carrying != null) {
            BigLoot c = r.carrying;
            String crew = c.grabbers.size() > 1 ? "（" + c.grabbers.size() + "人で）" : c.mass * BigLoot.G > io.github.savamiso2.bowheist.loot.LootManager.STRENGTH ? "（重い！もう1人いると持ち上がる）" : "";
            return Component.text().append(Glyph.icon(Glyph.HAND)).append(Component.text(" " + c.type.name + "  " + c.value() + "（耐久 " + c.hp + "/" + c.type.hp + "）" + crew, Items.GOLD))
                    .append(Component.text("   右クリック: 投げる  シフト+左クリック: 降ろす", muted)).build();
        }
        TextComponent.Builder b = Component.text();
        b.append(Glyph.icon(Glyph.ARROW)).append(Component.text(" "));
        for (LootType t : LootType.ARROWS) {
            int n = r.pouch.count(t);
            if (n == 0 && t != LootType.ARROW) continue;
            b.append(Component.text(t.name + " " + n + "  ", t == r.arrow ? NamedTextColor.WHITE : muted));
        }
        b.append(Component.text("  ")).append(Glyph.icon(Glyph.COIN)).append(Component.text(" " + Glyph.money(r.pouch.value()) + "   ", Items.GOLD));
        b.append(Glyph.icon(Glyph.POUCH)).append(Component.text(" " + r.pouch.usedCells() + "/" + (6 * r.pouch.rows), muted));
        return b.build();
    }
}

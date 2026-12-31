package io.github.savamiso2.bowheist.loot;

import io.github.savamiso2.bowheist.K;
import io.github.savamiso2.bowheist.game.Arrow;
import io.github.savamiso2.bowheist.game.Match;
import io.github.savamiso2.bowheist.game.Raider;
import io.github.savamiso2.bowheist.game.Side;
import io.github.savamiso2.bowheist.hud.Sfx;
import io.github.savamiso2.bowheist.world.Dungeon;
import io.github.savamiso2.bowheist.world.Floor;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/** 物理で運ぶ戦利品・頭・破片・飛んでいる矢を管理する。 */
public final class LootManager {
    private final Match match;
    private final Random rnd = new Random();
    public final List<BigLoot> bigs = new ArrayList<>();
    /** /heist test hitbox: 当たり判定の角を粒子で見せる。 */
    public boolean debugBoxes;
    private final List<Entity> spawned = new ArrayList<>();
    private final Map<AbstractArrow, Vector> arrows = new HashMap<>();
    private final List<Floor.Spot> unused = new ArrayList<>();
    private Floor floor;
    private final GrabBeams grabBeams = new GrabBeams();
    private GrabMarks grabMarks;

    public LootManager(Match match) {
        this.match = match;
    }

    // ------------------------------------------------------------------ round setup

    /** ラウンド開始時の戦利品。中間は部屋に1つ、中央は2つ（どれも点対称の位置に同じ物を置く）。 */
    public void populate(Floor f) {
        floor = f;
        unused.clear();
        double mult = mult(f);
        Map<String, Integer> perCell = new HashMap<>();
        // マップは固定でも、どの場所に出るかは毎回変わる
        List<Floor.Spot> spots = new ArrayList<>(f.spots);
        java.util.Collections.shuffle(spots, rnd);
        for (Floor.Spot s : spots) {
            if (nearPad(f, s.loc())) continue;
            String cell = s.group();
            int nb = perCell.getOrDefault(cell, 0);
            boolean placed = false;
            switch (s.zone()) {
                case OWN -> {
                    if (nb < 1 && rnd.nextDouble() < 0.5) {
                        bothBig(f, s, pick(BigType.NEAR), mult * 0.8);
                        placed = true;
                    }
                }
                case MIDDLE -> {
                    if (nb < 2) {
                        bothBig(f, s, pick(BigType.MIDDLE), mult);
                        placed = true;
                    }
                }
                case CENTER -> {
                    if (nb < 3) {
                        bothBig(f, s, centerType(), mult);
                        placed = true;
                    }
                }
                case TOP -> {
                    // 真ん中の目玉: 1つだけ、高め
                    BigType t = centerType();
                    Location a = place(f, s.loc(), t);
                    if (a != null) spawnBig(t, (int) Math.round(t.maxValue * mult * 1.25), a, null);
                    placed = true;
                }
            }
            if (placed) perCell.put(cell, nb + 1);
            else if (s.zone() != Floor.Zone.OWN) unused.add(s);
        }
    }

    /** ラウンドの途中で追加の組を出す（中央寄りの空いている場所）。出した場所を返す。 */
    public Location reinforce() {
        if (floor == null || unused.isEmpty()) return null;
        unused.sort((a, b) -> (b.zone() == Floor.Zone.CENTER ? 1 : 0) - (a.zone() == Floor.Zone.CENTER ? 1 : 0));
        while (!unused.isEmpty()) { // ふさがっている場所は飛ばす
            Floor.Spot s = unused.removeFirst();
            int before = bigs.size();
            bothBig(floor, s, centerType(), mult(floor) * 1.1);
            if (bigs.size() > before) return s.loc();
        }
        return null;
    }

    /** 宝の雨の1回ぶん: 点対称の1組を天井近くから落とす。big なら真ん中寄りに高い物、違えば陣地の外のどこかに軽い物。落とした物を返す。 */
    public List<BigLoot> rain(Floor f, boolean big) {
        List<Floor.Spot> spots = new ArrayList<>(f.spots);
        spots.removeIf(s -> s.zone() != Floor.Zone.CENTER && (big || s.zone() != Floor.Zone.MIDDLE) || nearPad(f, s.loc()));
        java.util.Collections.shuffle(spots, rnd);
        for (Floor.Spot s : spots) {
            BigType t = pick(big ? BigType.CENTER : BigType.NEAR);
            Location a = place(f, s.loc(), t);
            if (a == null) continue;
            int v = value(t, f);
            Location b = Dungeon.mirror(f, a);
            b.setYaw(a.getYaw() + 180);
            return List.of(drop(f, t, v, a), drop(f, t, v, b));
        }
        return List.of();
    }

    /** 宝の雨の金貨: p のまわりの、屋根の下から1枚落とす。取られないまま時間がたつと消える。 */
    public Item coin(Floor f, Player p, int life) {
        Location eye = p.getEyeLocation();
        double a = rnd.nextDouble() * Math.PI * 2, d = 1.5 + Math.sqrt(rnd.nextDouble()) * 10.5;
        Vector out = new Vector(Math.cos(a), 0, Math.sin(a));
        org.bukkit.util.RayTraceResult wall = f.world.rayTraceBlocks(eye, out, d);
        if (wall != null) d = Math.max(0, eye.distance(wall.getHitPosition().toLocation(f.world)) - 0.5); // 壁の向こうには降らせない
        Location at = eye.clone().add(out.multiply(d));
        org.bukkit.util.RayTraceResult roof = f.world.rayTraceBlocks(at, new Vector(0, 1, 0), 11);
        at.setY(roof == null ? at.getY() + 11 : Math.max(at.getY(), roof.getHitPosition().getY() - 0.6));
        boolean gem = rnd.nextInt(12) == 0;
        int v = (int) Math.round((gem ? 25 + rnd.nextInt(16) : 5 + rnd.nextInt(6)) * mult(f));
        Item it = dropCoins(at, v, gem, new Vector((rnd.nextDouble() - 0.5) * 0.08, -0.15, (rnd.nextDouble() - 0.5) * 0.08));
        org.bukkit.Bukkit.getScheduler().runTaskLater(match.plugin(), () -> {
            it.remove();
            spawned.remove(it);
        }, life);
        return it;
    }

    /** 見た目だけの金の粒。p の頭の上から降る。 */
    public void glitter(Player p) {
        Location eye = p.getEyeLocation();
        org.bukkit.util.RayTraceResult roof = eye.getWorld().rayTraceBlocks(eye, new Vector(0, 1, 0), 8);
        double up = roof == null ? 7 : Math.max(0.3, roof.getHitPosition().getY() - eye.getY() - 0.4);
        eye.add(0, up / 2, 0);
        p.spawnParticle(Particle.FALLING_DUST, eye, 14, 6, up / 4, 6, 0, org.bukkit.Material.GOLD_BLOCK.createBlockData());
        p.spawnParticle(Particle.ITEM, eye, 10, 5, up / 4, 5, 0, Items.coin(1, false));
    }

    public Item dropCoins(Location at, int value, boolean gem, Vector vel) {
        Item it = at.getWorld().dropItem(at, Items.coin(value, gem), e -> {
            e.setUnlimitedLifetime(true); // 近くの金貨とまとまって、値段が減らないように
            e.setCanMobPickup(false);
            e.setPickupDelay(10);
            e.setVelocity(vel);
            e.setPersistent(false);
        });
        spawned.add(it);
        return it;
    }

    private int value(BigType t, Floor f) {
        return (int) Math.round((t.minValue + rnd.nextInt(t.maxValue - t.minValue + 1)) * mult(f));
    }

    /** at の天井近くから落とす。落ちて少しの間は光り、落ちた衝撃では傷まない。 */
    private BigLoot drop(Floor f, BigType t, int v, Location at) {
        org.bukkit.util.RayTraceResult roof = f.world.rayTraceBlocks(at.clone().add(0, 1, 0), new Vector(0, 1, 0), 13);
        double up = Math.max(0, (roof == null ? 13 : roof.getHitPosition().getY() - at.getY() - 1) - t.hy * 2);
        BigLoot l = spawnBig(t, v, at.clone().add(0, up, 0), null);
        l.graceUntil = match.tick() + 120;
        l.glow(true);
        f.world.spawnParticle(Particle.END_ROD, at.clone().add(0, up / 2, 0), 40, 0.2, up / 4, 0.2, 0.01);
        return l;
    }

    /** side の陣地側だけに n 個出す（負けている側へのおまけ）。1人で運べる物だけ。fall なら天井から落とす。 */
    public List<BigLoot> extra(Floor f, Side side, int n, boolean fall) {
        List<Floor.Spot> spots = new ArrayList<>(f.spots);
        spots.removeIf(s -> s.zone() == Floor.Zone.TOP || nearPad(f, s.loc()));
        java.util.Collections.shuffle(spots, rnd);
        spots.sort(java.util.Comparator.comparingInt(s -> s.zone() == Floor.Zone.MIDDLE ? 0 : 1)); // なるべく陣地と真ん中の間
        Vector home = f.spawn.get(side).toVector(), away = f.spawn.get(side.other()).toVector();
        List<BigLoot> out = new ArrayList<>();
        for (Floor.Spot s : spots) {
            if (out.size() >= n) break;
            BigType t = pick(BigType.MIDDLE);
            if (t == BigType.IDOL || t.mass * BigLoot.GRAVITY > STRENGTH) t = BigType.CROWN;
            Location a = place(f, s.loc(), t);
            if (a == null) continue;
            if (a.toVector().distanceSquared(home) > a.toVector().distanceSquared(away)) {
                float yaw = a.getYaw() + 180;
                a = Dungeon.mirror(f, a);
                a.setYaw(yaw);
            }
            out.add(fall ? drop(f, t, value(t, f), a) : spawnBig(t, value(t, f), a, null));
        }
        return out;
    }

    /** 重さを変えて全部を起こす。up を付けると浮き上がる。until まで割れない。 */
    public void gravity(double scale, double up, int until) {
        BigLoot.G = BigLoot.GRAVITY * scale;
        for (BigLoot b : bigs) {
            b.graceUntil = Math.max(b.graceUntil, until);
            b.wake();
            if (up > 0 && !b.held()) {
                b.vel.y += up;
                b.ang.add((rnd.nextDouble() - 0.5) * 0.08, (rnd.nextDouble() - 0.5) * 0.08, (rnd.nextDouble() - 0.5) * 0.08);
            }
        }
    }

    private BigType centerType() {
        return pick(BigType.CENTER);
    }

    private BigType pick(BigType[] from) {
        return from[rnd.nextInt(from.length)];
    }

    private double mult(Floor f) {
        return match.settings().mult(f.index);
    }

    private static boolean nearPad(Floor f, Location l) {
        for (Floor.Exit e : f.exits) if (e.pad().clone().expand(1.5, 2, 1.5).contains(l.toVector())) return true;
        Location m = Dungeon.mirror(f, l);
        for (Floor.Exit e : f.exits) if (e.pad().clone().expand(1.5, 2, 1.5).contains(m.toVector())) return true;
        return false;
    }

    private void bothBig(Floor f, Floor.Spot s, BigType t, double mult) {
        Location a = place(f, s.loc(), t);
        if (a == null) {
            // 大きすぎて入らない場所なら、小さめの物にする
            for (BigType alt : BigType.MIDDLE) {
                a = place(f, s.loc(), alt);
                if (a != null) {
                    t = alt;
                    break;
                }
            }
            if (a == null) return;
        }
        int v = (int) Math.round((t.minValue + rnd.nextInt(t.maxValue - t.minValue + 1)) * mult);
        spawnBig(t, v, a, null);
        Location b = Dungeon.mirror(f, a);
        b.setYaw(a.getYaw() + 180);
        spawnBig(t, v, b, null);
        f.world.spawnParticle(Particle.END_ROD, a.clone().add(0, 0.8, 0), 20, 0.2, 0.6, 0.2, 0.02);
        f.world.spawnParticle(Particle.END_ROD, b.clone().add(0, 0.8, 0), 20, 0.2, 0.6, 0.2, 0.02);
    }

    /**
     * 壁やほかの戦利品にめり込まない向きと位置を探す（90°ずつ回し、少しずらす）。点対称の相方の場所も確かめる。
     * 見つからなければ null。
     */
    private Location place(Floor f, Location base, BigType t) {
        int start = rnd.nextInt(4);
        double[][] offs = {{0, 0}, {0.5, 0}, {-0.5, 0}, {0, 0.5}, {0, -0.5}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (double[] o : offs) {
            for (int k = 0; k < 4; k++) {
                Location a = base.clone().add(o[0], 0, o[1]);
                a.setYaw(((start + k) % 4) * 90);
                Location b = Dungeon.mirror(f, a);
                b.setYaw(a.getYaw() + 180);
                if (fits(t, a) && fits(t, b)) return a;
            }
        }
        return null;
    }

    static double flatRadius(org.joml.Vector3d half) {
        return (half.x + half.z) / 2 * 1.1;
    }

    private boolean fits(BigType t, Location at) {
        double yaw = Math.toRadians(-at.getYaw());
        double cos = Math.cos(yaw), sin = Math.sin(yaw);
        double cy = at.getY() + t.hy + 0.05;
        // ほかの戦利品と近すぎない
        double reach = Math.max(t.hx, t.hz);
        for (BigLoot o : bigs) {
            if (o.world != at.getWorld()) continue;
            double r2 = reach + Math.max(Math.max(o.half.x, o.half.z), flatRadius(o.half)) + 0.3;
            double dx = o.pos.x - at.getX(), dz = o.pos.z - at.getZ();
            if (dx * dx + dz * dz < r2 * r2 && Math.abs(o.pos.y - cy) < t.hy + o.half.y) return false;
        }
        // 箱の中の点がブロックに入っていない
        int n = 4;
        for (int i = 0; i <= n; i++) {
            for (int j = 0; j <= n; j++) {
                for (int k = 0; k <= n; k++) {
                    double lx = (i / (double) n * 2 - 1) * (t.hx - 0.04);
                    double ly = (j / (double) n * 2 - 1) * (t.hy - 0.04);
                    double lz = (k / (double) n * 2 - 1) * (t.hz - 0.04);
                    double x = at.getX() + lx * cos + lz * sin, z = at.getZ() - lx * sin + lz * cos, y = cy + ly;
                    org.bukkit.block.Block bl = at.getWorld().getBlockAt((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
                    if (bl.getType() == org.bukkit.Material.STRUCTURE_VOID) return false;
                    if (!bl.isPassable() && bl.getBoundingBox().contains(x, y, z)) return false;
                }
            }
        }
        return true;
    }

    public BigLoot spawnBig(BigType t, int value, Location at, UUID owner) {
        BigLoot b = new BigLoot(t, value, at, owner);
        b.graceUntil = match.tick() + 60;
        b.spawn();
        bigs.add(b);
        return b;
    }

    /** 頭を置く。live は、倒れたのではなくスニークで頭になった時。 */
    public BigLoot spawnHead(Player p, Location at, Vector speed, boolean live) {
        BigLoot b = new BigLoot(BigType.HEAD, 0, at, p.getUniqueId());
        b.live = live;
        b.graceUntil = match.tick() + 60;
        b.spawn();
        bigs.add(b);
        Raider r = match.raider(p);
        if (r != null) {
            b.lastSide = r.side;
            b.ownerSide = r.side;
        }
        b.vel.set(speed.getX(), speed.getY(), speed.getZ());
        b.wake();
        return b;
    }

    /** 生きていた頭を、倒れた人の頭に変える（場所と勢いはそのまま）。 */
    public BigLoot deaden(BigLoot b) {
        b.deaden();
        return b;
    }

    /** 頭になった人が移動キーで転がる（水の中では泳ぐ）。x, z は進みたい向き（長さ1）。掴まれている間や空中では効かない。 */
    public void roll(BigLoot b, double x, double z) {
        if (b.held() || b.pinned) return;
        if (b.afloat()) { // 水の中: 泳ぐ
            if (b.vel.x * x + b.vel.z * z < SWIM) b.vel.add(x * 0.04, 0, z * 0.04);
            b.wake();
            return;
        }
        if (!b.grounded()) return;
        if (b.vel.x * x + b.vel.z * z > ROLL) return;
        // 上の方を押すので、つんのめって転がる
        b.impulse(new org.joml.Vector3d(x, 0.35, z).mul(0.075 * b.mass), new org.joml.Vector3d(0, 0.2, 0));
    }

    /** つかまれた頭が、押したキーの向きへもがく。power は 0〜1（抜けるまでの近さ）。 */
    public void thrash(BigLoot b, double x, double z, double power, int now) {
        double k = (0.09 + 0.09 * power) * b.mass;
        double a = rnd.nextDouble() * Math.PI * 2; // 横を押していない時（ジャンプなど）も左右に振れる
        b.impulse(new org.joml.Vector3d(x + Math.cos(a) * 0.4, 0.5, z + Math.sin(a) * 0.4).mul(k), new org.joml.Vector3d(Math.sin(a) * 0.12, 0.15, Math.cos(a) * 0.12));
        b.thrashTick = now;
    }

    /** 暴れた頭が全員の手から抜けて、つかんでいた人から離れる向きへ飛び出す。 */
    public void slip(BigLoot b, int until) {
        org.joml.Vector3d away = new org.joml.Vector3d();
        for (UUID u : new ArrayList<>(b.grabbers.keySet())) {
            Player p = org.bukkit.Bukkit.getPlayer(u);
            if (p != null) {
                Location l = p.getLocation();
                away.add(b.pos.x - l.getX(), 0, b.pos.z - l.getZ());
                Sfx.to(p, "snap", 0.7, 1);
            }
            release(b, u);
        }
        if (away.lengthSquared() > 1e-4) away.normalize(0.2);
        b.vel.set(away.x, 0.25, away.z);
        b.slipUntil = until;
    }

    /** 頭のまま小さく跳ねる。 */
    public boolean hop(BigLoot b) {
        if (b.held() || b.pinned || !b.grounded() && !b.wet()) return false;
        b.vel.y = Math.max(b.vel.y, b.wet() ? LEAP : HOP); // 水からは、1段高い岸へ上がれる強さ
        b.wake();
        return true;
    }

    /** 頭を別の場所へ動かして止める。 */
    public void moveHead(BigLoot b, Location to) {
        b.pos.set(to.getX(), to.getY() + b.half.y + 0.05, to.getZ());
        b.vel.zero();
        b.ang.zero();
        b.dryTicks = 1000;
        b.wake();
    }

    private static final double ROLL = 0.13, HOP = 0.3, SWIM = 0.13, LEAP = 0.52;

    // ------------------------------------------------------------------ shards

    public Item dropShard(Location at, int value, String label, Vector vel) {
        Item it = at.getWorld().dropItem(at, Items.shard(value, label), e -> {
            e.setUnlimitedLifetime(true);
            e.setCanMobPickup(false);
            e.setPickupDelay(10);
            e.setVelocity(vel);
            e.customName(Component.text("$" + value, Items.GOLD));
            e.setCustomNameVisible(true);
            e.setPersistent(false);
        });
        spawned.add(it);
        return it;
    }

    /** 床の破片を拾おうとした。true なら拾い終えて消してよい。 */
    public boolean pickup(Raider r, Item item) {
        int v = Items.shardValue(item.getItemStack());
        if (v >= 0 && Items.isCoin(item.getItemStack())) {
            r.coins += v;
            return true;
        }
        if (v < 0 || r.shards.size() >= Raider.MAX_SHARDS) return false;
        r.shards.add(v);
        return true;
    }

    /** 浮かんで消える値段の減り（REPO式）。 */
    public void popup(Location at, String text, net.kyori.adventure.text.format.TextColor color) {
        TextDisplay t = at.getWorld().spawn(at, TextDisplay.class, d -> {
            d.text(Component.text(text, color));
            d.setBillboard(Display.Billboard.CENTER);
            d.setTeleportDuration(20);
            d.setShadowed(true);
            d.setBackgroundColor(org.bukkit.Color.fromARGB(0, 0, 0, 0));
            d.setPersistent(false);
        });
        spawned.add(t);
        org.bukkit.Bukkit.getScheduler().runTaskLater(org.bukkit.Bukkit.getPluginManager().getPlugin("BowHeist"), () -> {
            if (t.isValid()) t.teleport(at.clone().add(0, 0.9, 0));
        }, 1L);
        org.bukkit.Bukkit.getScheduler().runTaskLater(org.bukkit.Bukkit.getPluginManager().getPlugin("BowHeist"), t::remove, 22L);
    }

    // ------------------------------------------------------------------ grabbing (REPO式: 掴んだ点をばねで引っぱる)

    /** 1人が出せる力の上限。重さ×G がこれを超える物は1人だと持ち上がらず引きずる。 */
    public static final double STRENGTH = 0.15;
    private static final double SPRING = 0.32, DAMP = 0.6;
    /** 目から掴んだ点までが TETHER を超えて TETHER_TICKS 続くか、SNAP を超えたら手が離れる。間に壁があるときは WALL_TICKS で離れる。視線をどれだけ速く振っても離れない。 */
    private static final double TETHER = 7, SNAP = 12;
    private static final int TETHER_TICKS = 40, WALL_TICKS = 20;
    /** 引っぱる先は、掴んだ点の今の向きから視線へ、1度にこれだけ（20度）先まで。急に振り向いても、物は体を突き抜けずに周りを回ってくる。 */
    private static final double SWING = Math.toRadians(20);

    /** 段を上げられるのは、重さのこの割合より強い力で掴んでいる時だけ。 */
    private static final double LIFTS = 0.7;

    /** 掴んでいる全員の力が、重さの何倍か。 */
    private static double able(BigLoot b) {
        return STRENGTH * b.grabbers.size() / (b.mass * BigLoot.G);
    }

    /** 今の向き from から look へ、最大 SWING だけ回した向き。 */
    static org.joml.Vector3d swing(org.joml.Vector3d from, org.joml.Vector3d look) {
        double len = from.length();
        if (len < 0.3) return new org.joml.Vector3d(look);
        org.joml.Vector3d u = new org.joml.Vector3d(from).div(len);
        double angle = u.angle(look);
        if (angle <= SWING) return new org.joml.Vector3d(look);
        org.joml.Vector3d axis = new org.joml.Vector3d(u).cross(look);
        if (axis.lengthSquared() < 0.01) axis.set(0, 1, 0); // ほぼ真後ろ: 横に回す
        return u.rotateAxis(SWING, axis.normalize().x, axis.y, axis.z);
    }

    /** 持つ距離の範囲と、ホイール1目盛りで動く長さ。 */
    public static final double NEAR = 1.3, FAR = 4.2, STEP = 0.3;

    /** ホイール: 持っている物を遠ざける（正）・近づける（負）。 */
    public void reel(BigLoot b, UUID player, int steps) {
        BigLoot.Grab g = b.grabbers.get(player);
        if (g == null) return;
        g.dist = Math.max(NEAR, Math.min(FAR, g.dist + steps * STEP));
        b.wake();
    }

    public BigLoot carriedBy(UUID player) {
        for (BigLoot b : bigs) if (b.grabbers.containsKey(player)) return b;
        return null;
    }

    /** 目線の先で一番近い大物。hitLocal に掴んだ点、戻り値の距離は out[0]。 */
    public BigLoot aim(Player p, double reach, org.joml.Vector3d hitLocal, double[] out) {
        Location eye = p.getEyeLocation();
        org.joml.Vector3d o = new org.joml.Vector3d(eye.getX(), eye.getY(), eye.getZ());
        Vector dv = eye.getDirection();
        org.joml.Vector3d d = new org.joml.Vector3d(dv.getX(), dv.getY(), dv.getZ()).normalize();
        // 壁越しには掴めない
        RayTraceResult wall = p.getWorld().rayTraceBlocks(eye, dv, reach, org.bukkit.FluidCollisionMode.NEVER, true);
        double limit = wall == null ? reach : wall.getHitPosition().distance(eye.toVector());
        BigLoot best = null;
        double bestT = limit;
        org.joml.Vector3d tmp = new org.joml.Vector3d();
        for (BigLoot b : bigs) {
            if (b.world != p.getWorld()) continue;
            double t = b.ray(o, d, bestT, tmp);
            if (t >= 0 && t < bestT) {
                bestT = t;
                best = b;
                hitLocal.set(tmp);
            }
        }
        out[0] = bestT;
        return best;
    }

    /** 手ぶらの人が狙っている物に、本人だけに見える枠を出す。aiming はその人が狙っている物（なければ null）を返す。 */
    public void mark(Iterable<Raider> raiders, java.util.function.BiFunction<Player, Raider, BigLoot> aiming, int now) {
        for (Raider r : raiders) {
            Player p = r.player();
            BigLoot b = p == null ? null : aiming.apply(p, r);
            if (b != null) marks().show(p, b, grabbersOf(b, r.side), now);
        }
        marks().sweep(now);
    }

    private GrabMarks marks() {
        if (grabMarks == null) grabMarks = new GrabMarks(match.plugin());
        return grabMarks;
    }

    public void grab(BigLoot b, Player p, org.joml.Vector3d local, double dist, int now) {
        b.grabbers.put(p.getUniqueId(), new BigLoot.Grab(new org.joml.Vector3d(local), Math.max(NEAR, Math.min(2.6, dist)), now));
        b.lastToucher = p.getUniqueId();
        marks().taken(p, b, now);
        Raider r = match.raider(p);
        if (r != null) b.lastSide = r.side;
        b.rolled = false;
        b.wake();
        Sfx.to(p, "grab", 0.8, 1);
    }

    /** 手を離す。勢いはそのまま残る（振りながら離すと飛んでいく）。 */
    public void release(BigLoot b, UUID player) {
        if (b.grabbers.remove(player) == null) return;
        b.wake();
        Player p = org.bukkit.Bukkit.getPlayer(player);
        if (p != null) Sfx.to(p, "release", 0.7, 1);
    }

    /** 左クリックで押し出すように投げる。 */
    public void shove(BigLoot b, Player p) {
        Vector dv = p.getEyeLocation().getDirection();
        double share = Math.max(1, b.grabbers.size());
        double speed = 0.55 * Math.min(1.0, 2.2 / (b.mass / share));
        org.joml.Vector3d j = new org.joml.Vector3d(dv.getX(), dv.getY() + 0.12, dv.getZ()).normalize().mul(speed * b.mass);
        BigLoot.Grab g = b.grabbers.get(p.getUniqueId());
        org.joml.Vector3d r = g == null ? new org.joml.Vector3d() : b.rot.transform(new org.joml.Vector3d(g.local));
        b.impulse(j, r.mul(0.5));
        for (UUID u : new ArrayList<>(b.grabbers.keySet())) release(b, u);
        b.lastToucher = p.getUniqueId();
        Sfx.at(p.getLocation(), "throw", 0.9, 1);
    }

    /** 搬入された物を、演出つきで片付ける。 */
    public void ascend(BigLoot b, Location pad, double height, int value, net.kyori.adventure.text.format.TextColor color, Runnable done) {
        for (UUID u : new ArrayList<>(b.grabbers.keySet())) match.onCarryLost(u);
        b.grabbers.clear();
        bigs.remove(b);
        ItemDisplay d = b.detach();
        if (d == null || !d.isValid()) {
            done.run();
            return;
        }
        spawned.add(d);
        Ascend.play(match.plugin(), d, pad, height, b.half.y, color, () -> {
            done.run();
            money(pad.clone().add(0, height * 0.5, 0), value, 3f);
        });
    }

    /** 浮かぶ金額。 */
    public void money(Location at, int value, float size) {
        spawned.add(Ascend.money(match.plugin(), at, value, Items.GOLD, size));
    }

    public void remove(BigLoot b) {
        for (UUID u : new ArrayList<>(b.grabbers.keySet())) match.onCarryLost(u);
        b.grabbers.clear();
        b.remove();
        bigs.remove(b);
    }

    // ------------------------------------------------------------------ arrows vs. big loot

    public void track(AbstractArrow a) {
        arrows.put(a, a.getLocation().toVector());
    }

    // ------------------------------------------------------------------ tick

    public void tick(int now) {
        for (BigLoot b : new ArrayList<>(bigs)) {
            b.pinned = now < b.pinnedUntil;
            if (debugBoxes && now % 4 == 0) {
                for (int i = 0; i < 8; i++) {
                    org.joml.Vector3d c = b.rot.transform(new org.joml.Vector3d((i & 1) == 0 ? -b.half.x : b.half.x,
                            (i & 2) == 0 ? -b.half.y : b.half.y, (i & 4) == 0 ? -b.half.z : b.half.z)).add(b.pos);
                    b.world.spawnParticle(Particle.END_ROD, c.x, c.y, c.z, 1, 0, 0, 0, 0);
                }
            }
            // 鈴付きの聖像: 動いている間は鈴が鳴り、ときどき光って位置がばれる
            if (b.type == BigType.IDOL && b.display != null) {
                boolean moving = b.vel.lengthSquared() > 0.0025 || !b.grabbers.isEmpty();
                if (moving && now % 10 == 0) Sfx.at(b.location(), "idol", 1.2, 0.95 + rnd.nextFloat() * 0.1);
                b.display.setGlowing(moving && now % 60 < 20);
            }
            if (b.pinned && now % 4 == 0) b.world.spawnParticle(Particle.ENCHANTED_HIT, b.location(), 4, b.half.x, b.half.y, b.half.z, 0);
            // 綱引き: 敵味方が同時に掴んで3秒たつと、2秒ごとに張力でひびが入る
            if (sides(b).size() == 2) {
                if (b.tugSince < 0) b.tugSince = now;
                if ((now - b.tugSince) % 40 == 0) Sfx.at(b.location(), "tug", 0.4, 0.95 + rnd.nextDouble() * 0.1);
                if (now - b.tugSince >= 60 && (now - b.tugSince) % 40 == 20 && !match.onOpenPad(b)) {
                    Sfx.at(b.location(), "crack", 0.6, 1);
                    hurt(b, b.hitFraction(), null);
                    if (!bigs.contains(b)) continue;
                }
            } else b.tugSince = -1;
            b.grip = 1;
            // 掴んでいる人ごとに、掴んだ点を目線の先へ引っぱる力
            b.force.zero();
            b.torque.zero();
            for (var en : new ArrayList<>(b.grabbers.entrySet())) {
                Player p = org.bukkit.Bukkit.getPlayer(en.getKey());
                BigLoot.Grab g = en.getValue();
                if (p == null || !p.isOnline() || p.getWorld() != b.world) {
                    release(b, en.getKey());
                    match.onCarryLost(en.getKey());
                    continue;
                }
                Location eye = p.getEyeLocation();
                Vector look = eye.getDirection();
                org.joml.Vector3d r = b.rot.transform(new org.joml.Vector3d(g.local));
                org.joml.Vector3d gp = new org.joml.Vector3d(r).add(b.pos);
                org.joml.Vector3d arm = new org.joml.Vector3d(gp).sub(eye.getX(), eye.getY(), eye.getZ());
                org.joml.Vector3d target = swing(arm, new org.joml.Vector3d(look.getX(), look.getY(), look.getZ())).mul(g.dist)
                        .add(eye.getX(), eye.getY(), eye.getZ());
                org.joml.Vector3d err = new org.joml.Vector3d(target).sub(gp);
                double away = arm.length();
                if (away > g.dist + 1.2 && able(b) >= LIFTS) b.grip = 0.5; // 引っかかった物が抜けやすいように
                match.leash(p, away - g.dist, arm.x, arm.z);
                if (away <= TETHER) g.far = 0;
                else g.far++;
                boolean blocked = g.far >= WALL_TICKS && away <= SNAP && b.world.rayTraceBlocks(eye,
                        new Vector(arm.x, arm.y, arm.z), Math.max(0.1, away - b.radius()), org.bukkit.FluidCollisionMode.NEVER, true) != null;
                if (away > SNAP || g.far >= TETHER_TICKS || blocked) {
                    release(b, en.getKey());
                    match.onCarryLost(en.getKey());
                    Sfx.to(p, "snap", 0.9, 1);
                    continue;
                }
                Vector pv = p.getVelocity();
                org.joml.Vector3d vrel = b.pointVelocity(r).sub(pv.getX(), 0, pv.getZ());
                double share = b.mass / b.grabbers.size();
                org.joml.Vector3d f = err.mul(SPRING * share).fma(-DAMP * share, vrel);
                f.y += BigLoot.G * share; // 重さを打ち消す
                if (f.length() > STRENGTH) f.normalize(STRENGTH);
                b.force.add(f);
                b.torque.add(new org.joml.Vector3d(r).cross(f));
                b.wake();
                Raider holder = match.raider(p);
                grabBeams.show(p, holder == null ? Side.RED : holder.side, target, gp, Math.min(1, f.length() / STRENGTH), b.tugSince >= 0 || now - b.thrashTick < 5 || g.far > 0 && now % 6 < 3, now);
            }

            b.climb = b.held() && able(b) >= LIFTS ? Math.min(able(b), 1) * 0.18 : 0; // 重すぎる物は、人数が足りないと段を上がれない
            b.dragCap = b.held() && able(b) < 1 ? 0.16 * able(b) : 0;
            double impact = b.step();
            double hurt = impact * b.type.fragile;
            if (now < b.graceUntil) {
                // 出てすぐ: 落ち着くまで削らない
            } else if (hurt > 0.3 && now - b.lastDamageTick > 6) {
                b.lastDamageTick = now;
                Sfx.loot(b.location(), "slam", b.type, Math.min(1.5, 0.6 + impact), 1);
                if (!b.isHead() && !match.onOpenPad(b)) Sfx.at(b.location(), "crack", 0.7, 1);
                if (!b.isHead()) hurt(b, b.hitFraction() * (hurt > 0.6 ? 2 : 1), null);
                if (!bigs.contains(b)) continue;
            } else if (impact > 0.1) {
                Sfx.loot(b.location(), "bump", b.type, Math.min(1, impact * 3) * (b.live || b.rolled ? 0.35 : 1), 1);
            }
            bumpPlayers(b, now);
            if (!b.asleep || b.held()) b.sync();
        }
        grabBeams.sweep(now);
        // 大物どうし
        for (int i = 0; i < bigs.size(); i++) {
            for (int k = i + 1; k < bigs.size(); k++) collide(bigs.get(i), bigs.get(k));
        }

        // 飛んでいる矢
        for (var en : new ArrayList<>(arrows.entrySet())) {
            AbstractArrow a = en.getKey();
            if (!a.isValid()) {
                arrows.remove(a);
                continue;
            }
            // 刺さった矢も、刺さるまでに通った最後の区間は調べる（床の頭のような小さい物は、同じ tick に通り抜けて床へ刺さる）
            if (a.isInBlock() || a.isOnGround()) arrows.remove(a);
            Vector from = en.getValue(), to = a.getLocation().toVector();
            Vector d = to.clone().subtract(from);
            double len = d.length();
            en.setValue(to);
            if (len < 1e-4) continue;
            d.multiply(1 / len);
            org.joml.Vector3d o = new org.joml.Vector3d(from.getX(), from.getY(), from.getZ());
            org.joml.Vector3d dir = new org.joml.Vector3d(d.getX(), d.getY(), d.getZ());
            BigLoot hitBig = null;
            double best = Double.MAX_VALUE;
            for (BigLoot b : bigs) {
                if (a.getShooter() instanceof Player sp && b.grabbers.containsKey(sp.getUniqueId())) continue;
                double t = b.ray(o, dir, len, null);
                if (t >= 0 && t < best) {
                    best = t;
                    hitBig = b;
                }
            }
            Arrow type = Arrow.byId(a.getPersistentDataContainer().getOrDefault(K.ARROW, PersistentDataType.STRING, "arrow"));
            if (match.hitBody(a.getShooter() instanceof Player sp ? sp : null, type, a.getPersistentDataContainer().getOrDefault(K.FORCE, PersistentDataType.FLOAT, 1f), from, d, len, best)) {
                a.remove();
                arrows.remove(a);
                continue;
            }
            if (hitBig != null) {
                org.joml.Vector3d hit = new org.joml.Vector3d(o).fma(best, dir);
                Location at = new Location(a.getWorld(), hit.x, hit.y, hit.z);
                a.getWorld().spawnParticle(Particle.BLOCK, at, 12, 0.1, 0.1, 0.1, CLAY);
                Sfx.loot(at, "hit", hitBig.type, 1.2, 1);
                Vector av = a.getVelocity();
                org.joml.Vector3d j = new org.joml.Vector3d(av.getX(), av.getY(), av.getZ()).mul(ARROW_PUSH);
                Player shooter = a.getShooter() instanceof Player sp ? sp : null;
                switch (type) {
                    case IMPACT -> j.mul(5);
                    case PULL -> {
                        if (shooter != null) {
                            Location sl = shooter.getLocation();
                            j.set(sl.getX() - hitBig.pos.x, 0, sl.getZ() - hitBig.pos.z);
                            if (j.lengthSquared() > 1e-6) j.normalize();
                            j.y = 0.35;
                            j.mul(av.length() * ARROW_PUSH * 5);
                        }
                    }
                    case PIN -> {
                        hitBig.pinnedUntil = match.tick() + 80;
                        a.getWorld().playSound(at, Sound.BLOCK_CHAIN_PLACE, 1f, 0.8f);
                        j.zero();
                    }
                    default -> {}
                }
                if (j.lengthSquared() > 0 && !hitBig.pinned) {
                    // 床との摩擦で止まらないよう少し浮かせる
                    j.y += 0.25 * Math.sqrt(j.x * j.x + j.z * j.z);
                    hitBig.impulse(j, hit.sub(hitBig.pos));
                }
                if (shooter != null) hitBig.lastToucher = shooter.getUniqueId();
                double frac = switch (type) {
                    case NORMAL, CUT -> 1;
                    case IMPACT, PULL -> 0.5;
                    default -> 0;
                };
                if (hitBig.live) {
                    float force = a.getPersistentDataContainer().getOrDefault(K.FORCE, PersistentDataType.FLOAT, 1f);
                    match.hurtHead(hitBig.owner, shooter, (type == Arrow.NORMAL ? 7 : 3.5) * force);
                } else if (hitBig.isHead()) {
                    Raider sr = match.raider(shooter);
                    boolean enemy = sr == null || sr.side != hitBig.lastSideOfOwner();
                    if (frac > 0 && enemy && !match.onOpenPad(hitBig) && ++hitBig.headHits >= BigType.HEAD.hp) {
                        breakHead(hitBig);
                    } else hitBig.refresh();
                } else if (frac > 0) hurt(hitBig, hitBig.hitFraction() * frac, at);
                a.remove();
                arrows.remove(a);
            }
        }
    }

    /** 倒れた人の頭を壊す。 */
    public void breakHead(BigLoot b) {
        Location l = b.location();
        l.getWorld().playSound(l, Sound.ENTITY_PLAYER_HURT_SWEET_BERRY_BUSH, 1f, 0.6f);
        l.getWorld().spawnParticle(Particle.SMOKE, l, 20, 0.2, 0.2, 0.2, 0.02);
        remove(b);
        match.headDestroyed(b.owner);
    }

    /** 普通の矢が戦利品を押す強さ（矢の運動量に掛ける。動く量は重さに反比例）。 */
    private static final double ARROW_PUSH = 0.2;

    /** 今掴んでいるチーム。 */
    public java.util.Set<Side> sides(BigLoot b) {
        java.util.Set<Side> out = java.util.EnumSet.noneOf(Side.class);
        for (UUID u : b.grabbers.keySet()) {
            Raider r = match.raider(org.bukkit.Bukkit.getPlayer(u));
            if (r != null) out.add(r.side);
        }
        return out;
    }

    /** そのチームで掴んでいる人数。 */
    public int grabbersOf(BigLoot b, Side side) {
        int n = 0;
        for (UUID u : b.grabbers.keySet()) {
            Raider r = match.raider(org.bukkit.Bukkit.getPlayer(u));
            if (r != null && r.side == side) n++;
        }
        return n;
    }

    private final Map<UUID, Integer> bumpCd = new HashMap<>();

    /** 走ってくる人に押され、飛んできた物は人に当たる。 */
    private void bumpPlayers(BigLoot b, int now) {
        double r = Math.max(b.half.x, Math.max(b.half.y, b.half.z)) * 0.85;
        for (Player p : b.world.getNearbyPlayers(b.location(), r + 1.5)) {
            if (p.getGameMode() == org.bukkit.GameMode.SPECTATOR || b.grabbers.containsKey(p.getUniqueId())) continue;
            Location l = p.getLocation();
            double cy = Math.max(l.getY(), Math.min(l.getY() + 1.8, b.pos.y));
            org.joml.Vector3d n = new org.joml.Vector3d(b.pos.x - l.getX(), b.pos.y - cy, b.pos.z - l.getZ());
            double dist = n.length();
            double reach = r + 0.35;
            if (dist >= reach || dist < 1e-6) continue;
            n.div(dist);
            Vector pv = p.getVelocity();
            double approach = -new org.joml.Vector3d(b.vel).sub(pv.getX(), pv.getY(), pv.getZ()).dot(n);
            double speed = b.vel.length();
            if (speed > 0.32 && approach > 0.2 && now - bumpCd.getOrDefault(p.getUniqueId(), -100) > 10) {
                // 飛んできた物が当たった
                bumpCd.put(p.getUniqueId(), now);
                double dmg = Math.min(8, (speed - 0.25) * 10 * Math.min(2, b.mass / 2));
                Player src = b.lastToucher == null ? null : org.bukkit.Bukkit.getPlayer(b.lastToucher);
                match.hitByObject(p, src, dmg, new Vector(-n.x, 0.25, -n.z).multiply(0.4 + speed));
                b.impulse(new org.joml.Vector3d(n).mul(approach * b.mass * 0.7), new org.joml.Vector3d());
                hurt(b, b.hitFraction(), null);
                return;
            }
            // 人が押す
            b.pos.fma((reach - dist) * 0.4, new org.joml.Vector3d(n.x, 0, n.z));
            double push = Math.max(0, pv.getX() * n.x + pv.getZ() * n.z);
            b.vel.add(n.x * (0.02 + push * 0.6) / Math.max(1, b.mass / 2), 0.0, n.z * (0.02 + push * 0.6) / Math.max(1, b.mass / 2));
            b.wake();
        }
    }

    private void collide(BigLoot a, BigLoot b) {
        if (a.world != b.world) return;
        // 横は円柱、縦は高さで判定する（背の高い物・長い物が離れていても押し合わないように）
        double dy = b.pos.y - a.pos.y;
        double vy = a.half.y + b.half.y - Math.abs(dy);
        if (vy <= 0) return;
        double ra = flatRadius(a.half), rb = flatRadius(b.half);
        org.joml.Vector3d n = new org.joml.Vector3d(b.pos.x - a.pos.x, 0, b.pos.z - a.pos.z);
        double dist = n.length();
        double hz = ra + rb - dist;
        if (hz <= 0) return;
        double depth;
        if (vy < hz && Math.abs(dy) > 1e-3) {
            // 上に乗っている: 縦に押し分ける
            n.set(0, Math.signum(dy), 0);
            depth = vy;
        } else {
            if (dist < 1e-6) n.set(1, 0, 0);
            else n.div(dist);
            depth = hz;
        }
        double wa = a.invMass / (a.invMass + b.invMass), wb = 1 - wa;
        double corr = Math.max(0, depth - 0.01) * 0.5;
        a.pos.fma(-corr * wa, n);
        b.pos.fma(corr * wb, n);
        double vn = new org.joml.Vector3d(b.vel).sub(a.vel).dot(n);
        if (vn < -1e-4) {
            double j = -(1.3) * vn / (a.invMass + b.invMass);
            a.vel.fma(-j * a.invMass, n);
            b.vel.fma(j * b.invMass, n);
            if (-vn > 0.3) {
                Sfx.loot(a.location(), "slam", a.type, 0.9, 1);
            }
        }
        // 少し触れているだけなら起こさない（隣り合う物が眠れるように）
        if (depth > 0.03 || -vn > 0.03) {
            a.wake();
            b.wake();
        }
    }

    private static final org.bukkit.block.data.BlockData CLAY = org.bukkit.Material.TERRACOTTA.createBlockData();

    /** 値段を削る（基本価値に対する割合）。下限まで削れたら壊れて破片になる。開いている搬入口の上では、何をされても削れない。 */
    public void hurt(BigLoot b, double fraction, Location at) {
        if (b.isHead() || b.baseValue <= 0 || match.onOpenPad(b)) return;
        int before = b.value();
        b.cur -= b.baseValue * fraction;
        int lost = before - (int) Math.round(Math.max(b.cur, b.baseValue * BigLoot.FLOOR));
        if (lost > 0) popup((at == null ? b.location().add(0, b.radius() + 0.2, 0) : at), "-$" + lost, NamedTextColor.RED);
        if (b.cur <= b.baseValue * BigLoot.FLOOR + 0.5) {
            shatter(b);
            return;
        }
        b.refresh();
    }

    /** 壊れた: 破片は合計で基本価値の25%（壊れる直前の40%より必ず少ない）。 */
    private void shatter(BigLoot b) {
        Location at = b.location().add(0, 0.4, 0);
        Sfx.loot(at, "break", b.type, 1.6, 1);
        b.world.spawnParticle(Particle.BLOCK, at, 40, 0.3, 0.3, 0.3, CLAY);
        int n = 3 + rnd.nextInt(3);
        int total = (int) Math.round(b.baseValue * 0.25);
        for (int i = 0; i < n; i++) {
            int each = total / n + (i < total % n ? 1 : 0);
            Vector v = new Vector(rnd.nextDouble() - 0.5, 0.35, rnd.nextDouble() - 0.5).multiply(0.4);
            dropShard(at, Math.max(1, each), b.type.name + "の欠片", v);
        }
        remove(b);
    }

    public void clear() {
        for (BigLoot b : bigs) b.remove();
        bigs.clear();
        grabBeams.clear();
        marks().clear();
        for (Entity e : spawned) if (e.isValid()) e.remove();
        spawned.clear();
        arrows.clear();
        unused.clear();
        floor = null;
    }
}

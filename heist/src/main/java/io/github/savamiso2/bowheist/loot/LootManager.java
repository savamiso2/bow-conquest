package io.github.savamiso2.bowheist.loot;

import io.github.savamiso2.bowheist.K;
import io.github.savamiso2.bowheist.game.Match;
import io.github.savamiso2.bowheist.game.Raider;
import io.github.savamiso2.bowheist.pouch.PouchItem;
import io.github.savamiso2.bowheist.world.Dungeon;
import io.github.savamiso2.bowheist.world.Floor;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/** 床の宝・大物・遺品袋・飛んでいる矢を管理する。 */
public final class LootManager {
    private static final double[] FLOOR_MULT = {1.0, 1.3, 1.7};

    private final Match match;
    private final Random rnd = new Random();
    public final List<BigLoot> bigs = new ArrayList<>();
    private final List<Entity> spawned = new ArrayList<>();
    private final Map<UUID, List<PouchItem>> bags = new HashMap<>();
    private final Map<AbstractArrow, Vector> arrows = new HashMap<>();
    private final Map<Long, CacheMenu.Cache> caches = new HashMap<>();

    public LootManager(Match match) {
        this.match = match;
    }

    // ------------------------------------------------------------------ floor setup

    public void populate(Floor f) {
        double mult = FLOOR_MULT[Math.min(f.index, FLOOR_MULT.length - 1)];
        // 大物: 自陣寄りはときどき軽い物、中間は部屋に1つ、中央は2つ
        Map<String, Integer> bigsPerCell = new HashMap<>();
        for (Floor.Spot s : f.spots) {
            String cell = s.col() + "," + s.row();
            int nb = bigsPerCell.getOrDefault(cell, 0);
            switch (s.zone()) {
                case OWN -> {
                    if (nb < 1 && rnd.nextDouble() < 0.35) {
                        bigsPerCell.put(cell, nb + 1);
                        bothBig(f, s, rnd.nextBoolean() ? BigType.POT : BigType.PAINTING, mult * 0.8);
                    }
                }
                case MIDDLE -> {
                    if (nb < 1) {
                        bigsPerCell.put(cell, nb + 1);
                        bothBig(f, s, rnd.nextBoolean() ? BigType.POT : BigType.PAINTING, mult);
                    }
                }
                case CENTER -> {
                    if (nb < 2) {
                        bigsPerCell.put(cell, nb + 1);
                        bothBig(f, s, rnd.nextBoolean() ? BigType.BUST : BigType.CHEST, mult);
                    }
                }
            }
        }
        // 小物: 箱の中。点対称の相方と中身は同じ
        for (Floor.Cache c : f.caches) {
            List<java.util.function.Supplier<PouchItem>> spec = new ArrayList<>();
            switch (c.zone()) {
                case OWN -> {
                    int n = 2 + rnd.nextInt(2);
                    for (int i = 0; i < n; i++) {
                        double x = rnd.nextDouble();
                        if (x < 0.3) spec.add(arrows(LootType.ARROW, 4 + rnd.nextInt(3)));
                        else if (x < 0.42) spec.add(() -> PouchItem.of(LootType.BANDAGE));
                        else spec.add(small(mult, LootType.COIN, LootType.RING, LootType.KEY, LootType.SCROLL));
                    }
                }
                case MIDDLE -> {
                    int n = 3 + rnd.nextInt(2);
                    for (int i = 0; i < n; i++) {
                        double x = rnd.nextDouble();
                        if (x < 0.22) spec.add(arrows(LootType.ARROW, 6));
                        else if (x < 0.3) spec.add(arrows(rnd.nextBoolean() ? LootType.ARROW_SMOKE : LootType.ARROW_SOUND, 1));
                        else if (x < 0.38) spec.add(() -> PouchItem.of(LootType.BANDAGE));
                        else spec.add(small(mult, LootType.RING, LootType.GEM, LootType.CHALICE, LootType.SCROLL, LootType.IDOL));
                    }
                }
                case CENTER -> {
                    int n = 3 + rnd.nextInt(3);
                    for (int i = 0; i < n; i++) {
                        double x = rnd.nextDouble();
                        if (x < 0.15) spec.add(arrows(LootType.ARROW_HEAVY, 1));
                        else spec.add(small(mult, LootType.GEM, LootType.IDOL, LootType.CROWN, LootType.CHALICE));
                    }
                }
            }
            java.util.Collections.shuffle(spec, rnd);
            for (Location at : List.of(c.block(), c.mirror())) {
                CacheMenu.Cache cache = new CacheMenu.Cache(at.toBlockLocation());
                for (var make : spec) cache.items.add(make.get());
                caches.put(key(at), cache);
            }
        }
    }

    private java.util.function.Supplier<PouchItem> arrows(LootType t, int n) {
        return () -> new PouchItem(t, 0, n, null);
    }

    private static long key(Location l) {
        return ((long) l.getBlockX() & 0x3FFFFFL) << 42 | ((long) l.getBlockZ() & 0x3FFFFFL) << 20 | ((long) l.getBlockY() & 0xFFFFFL);
    }

    // ------------------------------------------------------------------ caches (あさる箱)

    public CacheMenu.Cache cacheAt(org.bukkit.block.Block b) {
        return caches.get(key(b.getLocation()));
    }

    /** 開いている箱の中身を少しずつ見せる。離れすぎたら閉じる。 */
    public void tickCaches() {
        for (CacheMenu.Cache c : caches.values()) {
            if (c.viewers.isEmpty()) continue;
            for (CacheMenu m : new ArrayList<>(c.viewers)) {
                Player p = m.raider().player();
                if (p == null || !p.isValid() || !m.raider().inside()
                        || p.getLocation().distanceSquared(c.block.clone().add(0.5, 0.5, 0.5)) > 36) {
                    if (p != null) p.closeInventory();
                    else m.closed();
                }
            }
            if (c.tick()) {
                Location at = c.block.clone().add(0.5, 0.8, 0.5);
                at.getWorld().playSound(at, Sound.ITEM_ARMOR_EQUIP_LEATHER, 0.5f, 1.3f + rnd.nextFloat() * 0.3f);
                for (CacheMenu m : new ArrayList<>(c.viewers)) m.render();
            } else if (!c.done() && c.progress % 5 == 0) {
                Location at = c.block.clone().add(0.5, 0.8, 0.5);
                at.getWorld().playSound(at, Sound.BLOCK_BARREL_OPEN, 0.15f, 1.8f);
            }
        }
    }

    private java.util.function.Supplier<PouchItem> small(double mult, LootType... pool) {
        LootType t = pool[rnd.nextInt(pool.length)];
        int v = (int) Math.round((t.minValue + rnd.nextInt(t.maxValue - t.minValue + 1)) * mult);
        return () -> new PouchItem(t, v, 1, null);
    }

    private void bothBig(Floor f, Floor.Spot s, BigType t, double mult) {
        int v = (int) Math.round((t.minValue + rnd.nextInt(t.maxValue - t.minValue + 1)) * mult);
        Location a = s.loc().clone();
        a.setYaw(rnd.nextInt(4) * 90);
        spawnBig(t, v, a);
        Location b = Dungeon.mirror(f, a);
        b.setYaw(a.getYaw() + 180);
        spawnBig(t, v, b);
    }

    public BigLoot spawnBig(BigType t, int value, Location at) {
        BigLoot b = new BigLoot(t, value, at);
        b.spawn();
        bigs.add(b);
        return b;
    }

    // ------------------------------------------------------------------ small items on the ground

    public Item drop(Location at, PouchItem p, Vector vel) {
        Item it = at.getWorld().dropItem(at, Items.ground(p), e -> {
            e.setUnlimitedLifetime(true);
            e.setCanMobPickup(false);
            e.setPickupDelay(10);
            e.setVelocity(vel);
            e.customName(Component.text(p.display(), Items.GOLD));
            e.setCustomNameVisible(p.type.kind == LootType.Kind.VALUABLE && p.value >= 40);
            e.setPersistent(false);
        });
        spawned.add(it);
        return it;
    }

    public void dropBag(Location at, List<PouchItem> contents, String owner) {
        if (contents.isEmpty()) return;
        UUID id = UUID.randomUUID();
        bags.put(id, new ArrayList<>(contents));
        org.bukkit.inventory.ItemStack st = Items.button("ui/bag", Items.plain(owner + "の遺品袋", Items.GOLD), null, "bag");
        st.editPersistentDataContainer(pdc -> pdc.set(K.BAG, PersistentDataType.STRING, id.toString()));
        Item it = at.getWorld().dropItem(at, st, e -> {
            e.setUnlimitedLifetime(true);
            e.setCanMobPickup(false);
            e.setPickupDelay(20);
            e.customName(Component.text(owner + "の遺品袋", Items.GOLD));
            e.setCustomNameVisible(true);
            e.setPersistent(false);
        });
        spawned.add(it);
    }

    /** 地面の物を拾おうとした。true なら拾い終えて消してよい。 */
    public boolean pickup(Raider r, Item item) {
        var st = item.getItemStack();
        String bag = st.getPersistentDataContainer().get(K.BAG, PersistentDataType.STRING);
        if (bag != null) {
            List<PouchItem> left = bags.get(UUID.fromString(bag));
            if (left == null) return true;
            left.removeIf(p -> r.pouch.add(p) == 0);
            if (left.isEmpty()) {
                bags.remove(UUID.fromString(bag));
                return true;
            }
            return false;
        }
        PouchItem p = Items.read(st);
        if (p == null) return false;
        int left = r.pouch.add(p);
        if (left == 0) return true;
        if (p.type.kind == LootType.Kind.ARROW) {
            PouchItem rest = new PouchItem(p.type, 0, left, null);
            item.setItemStack(Items.ground(rest));
        }
        return false;
    }

    // ------------------------------------------------------------------ grabbing (REPO式: 掴んだ点をばねで引っぱる)

    /** 1人が出せる力の上限。重さ×G がこれを超える物は1人だと持ち上がらず引きずる。 */
    public static final double STRENGTH = 0.15;
    private static final double SPRING = 0.32, DAMP = 0.6, BREAK = 3.6;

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

    public void grab(BigLoot b, Player p, org.joml.Vector3d local, double dist, int now) {
        b.grabbers.put(p.getUniqueId(), new BigLoot.Grab(new org.joml.Vector3d(local), Math.max(1.3, Math.min(2.6, dist)), now));
        b.lastToucher = p.getUniqueId();
        b.wake();
        p.playSound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 0.35f, 1.8f);
    }

    /** 手を離す。勢いはそのまま残る（振りながら離すと飛んでいく）。 */
    public void release(BigLoot b, UUID player) {
        if (b.grabbers.remove(player) == null) return;
        b.wake();
        Player p = org.bukkit.Bukkit.getPlayer(player);
        if (p != null) p.playSound(p.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 0.3f, 1.8f);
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
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.8f, 0.7f);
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
                org.joml.Vector3d target = new org.joml.Vector3d(eye.getX() + look.getX() * g.dist,
                        eye.getY() + look.getY() * g.dist, eye.getZ() + look.getZ() * g.dist);
                org.joml.Vector3d r = b.rot.transform(new org.joml.Vector3d(g.local));
                org.joml.Vector3d gp = new org.joml.Vector3d(r).add(b.pos);
                org.joml.Vector3d err = new org.joml.Vector3d(target).sub(gp);
                if (err.length() > BREAK) {
                    release(b, en.getKey());
                    match.onCarryLost(en.getKey());
                    p.playSound(p.getLocation(), Sound.ENTITY_ITEM_BREAK, 0.5f, 1.4f);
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
                beam(p, gp, now);
            }

            double impact = b.step();
            double hurt = impact * b.type.fragile;
            if (hurt > 0.3 && now - b.lastDamageTick > 6) {
                b.lastDamageTick = now;
                b.world.playSound(b.location(), Sound.BLOCK_DECORATED_POT_HIT, (float) Math.min(1.5, 0.6 + impact), 0.8f);
                damage(b, hurt > 0.6 ? 2 : 1);
                if (!bigs.contains(b)) continue;
            } else if (impact > 0.1) {
                b.world.playSound(b.location(), Sound.BLOCK_WOOD_HIT, (float) Math.min(1, impact * 3), 0.8f);
            }
            bumpPlayers(b, now);
            if (!b.asleep || b.held()) b.sync();
        }
        // 大物どうし
        for (int i = 0; i < bigs.size(); i++) {
            for (int k = i + 1; k < bigs.size(); k++) collide(bigs.get(i), bigs.get(k));
        }

        // 飛んでいる矢
        Iterator<Map.Entry<AbstractArrow, Vector>> it = arrows.entrySet().iterator();
        while (it.hasNext()) {
            var en = it.next();
            AbstractArrow a = en.getKey();
            if (!a.isValid() || a.isInBlock() || a.isOnGround()) {
                it.remove();
                continue;
            }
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
            if (hitBig != null) {
                String type = a.getPersistentDataContainer().get(K.ARROW, PersistentDataType.STRING);
                boolean heavy = LootType.ARROW_HEAVY.id.equals(type);
                org.joml.Vector3d hit = new org.joml.Vector3d(o).fma(best, dir);
                Location at = new Location(a.getWorld(), hit.x, hit.y, hit.z);
                a.getWorld().spawnParticle(Particle.BLOCK, at, 12, 0.1, 0.1, 0.1, Material_CLAY_DATA);
                a.getWorld().playSound(at, Sound.BLOCK_DECORATED_POT_HIT, 1f, 1.2f);
                Vector av = a.getVelocity();
                org.joml.Vector3d j = new org.joml.Vector3d(av.getX(), av.getY(), av.getZ()).mul(heavy ? 0.35 : 0.12);
                hitBig.impulse(j, hit.sub(hitBig.pos));
                if (a.getShooter() instanceof Player sp) hitBig.lastToucher = sp.getUniqueId();
                damage(hitBig, heavy ? 3 : 1);
                a.remove();
                it.remove();
            }
        }
    }

    private void beam(Player p, org.joml.Vector3d to, int now) {
        if (now % 2 != 0) return;
        Location hand = p.getEyeLocation().add(0, -0.35, 0);
        Vector side = hand.getDirection().crossProduct(new Vector(0, 1, 0));
        if (side.lengthSquared() > 1e-6) hand.add(side.normalize().multiply(0.3));
        Raider r = match.raider(p);
        org.bukkit.Color c = r == null ? org.bukkit.Color.WHITE
                : r.side == io.github.savamiso2.bowheist.game.Side.RED ? org.bukkit.Color.fromRGB(0xFF8A8A) : org.bukkit.Color.fromRGB(0x8AC4FF);
        Particle.DustOptions dust = new Particle.DustOptions(c, 0.55f);
        Vector a = hand.toVector(), d = new Vector(to.x, to.y, to.z).subtract(a);
        int n = (int) Math.max(3, d.length() * 4);
        for (int i = 1; i <= n; i++) {
            double t = i / (double) n;
            // 少したわませる
            double sag = Math.sin(Math.PI * t) * -0.12;
            Vector q = a.clone().add(d.clone().multiply(t)).add(new Vector(0, sag, 0));
            p.getWorld().spawnParticle(Particle.DUST, q.getX(), q.getY(), q.getZ(), 1, 0, 0, 0, 0, dust);
        }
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
                damage(b, 1);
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
        double ra = (a.half.x + a.half.y + a.half.z) / 3 * 1.15, rb = (b.half.x + b.half.y + b.half.z) / 3 * 1.15;
        org.joml.Vector3d n = new org.joml.Vector3d(b.pos).sub(a.pos);
        double dist = n.length();
        if (dist >= ra + rb || dist < 1e-6) return;
        n.div(dist);
        double depth = ra + rb - dist;
        double wa = a.invMass / (a.invMass + b.invMass), wb = 1 - wa;
        a.pos.fma(-depth * wa, n);
        b.pos.fma(depth * wb, n);
        double vn = new org.joml.Vector3d(b.vel).sub(a.vel).dot(n);
        if (vn < 0) {
            double j = -(1.3) * vn / (a.invMass + b.invMass);
            a.vel.fma(-j * a.invMass, n);
            b.vel.fma(j * b.invMass, n);
            if (-vn > 0.3) {
                a.world.playSound(a.location(), Sound.BLOCK_DECORATED_POT_HIT, 1f, 1f);
            }
        }
        a.wake();
        b.wake();
    }

    private static final org.bukkit.block.data.BlockData Material_CLAY_DATA = org.bukkit.Material.TERRACOTTA.createBlockData();

    public void damage(BigLoot b, int n) {
        b.hp -= n;
        if (b.hp <= 0) {
            shatter(b);
            return;
        }
        b.refresh();
    }

    private void shatter(BigLoot b) {
        Location at = b.location().add(0, 0.4, 0);
        b.world.playSound(at, Sound.BLOCK_DECORATED_POT_SHATTER, 1.2f, 0.9f);
        b.world.spawnParticle(Particle.BLOCK, at, 40, 0.3, 0.3, 0.3, Material_CLAY_DATA);
        int n = 3 + rnd.nextInt(3);
        int each = Math.max(1, (int) Math.round(b.baseValue * 0.15));
        for (int i = 0; i < n; i++) {
            Vector v = new Vector(rnd.nextDouble() - 0.5, 0.35, rnd.nextDouble() - 0.5).multiply(0.4);
            drop(at, new PouchItem(LootType.SHARD, each, 1, b.type.name + "の欠片"), v);
        }
        remove(b);
    }

    public void clear() {
        for (BigLoot b : bigs) b.remove();
        bigs.clear();
        for (Entity e : spawned) if (e.isValid()) e.remove();
        spawned.clear();
        bags.clear();
        arrows.clear();
        caches.clear();
    }
}

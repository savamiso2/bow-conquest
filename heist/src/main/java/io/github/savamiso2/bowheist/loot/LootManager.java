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

    public LootManager(Match match) {
        this.match = match;
    }

    // ------------------------------------------------------------------ floor setup

    public void populate(Floor f) {
        double mult = FLOOR_MULT[Math.min(f.index, FLOOR_MULT.length - 1)];
        Map<String, Integer> bigsPerCell = new HashMap<>();
        for (Floor.Spot s : f.spots) {
            String cell = s.col() + "," + s.row();
            int nb = bigsPerCell.getOrDefault(cell, 0);
            switch (s.zone()) {
                case OWN -> {
                    if (rnd.nextDouble() < 0.12) both(f, s, () -> new PouchItem(LootType.ARROW, 0, 4, null));
                    else if (rnd.nextDouble() < 0.08) both(f, s, () -> PouchItem.of(LootType.BANDAGE));
                    else if (rnd.nextDouble() < 0.55)
                        both(f, s, small(mult, LootType.COIN, LootType.RING, LootType.KEY, LootType.SCROLL));
                }
                case MIDDLE -> {
                    if (nb < 1) {
                        bigsPerCell.put(cell, nb + 1);
                        bothBig(f, s, rnd.nextBoolean() ? BigType.POT : BigType.PAINTING, mult);
                    } else if (rnd.nextDouble() < 0.15) both(f, s, () -> new PouchItem(LootType.ARROW, 0, 4, null));
                    else if (rnd.nextDouble() < 0.6)
                        both(f, s, small(mult, LootType.RING, LootType.GEM, LootType.CHALICE, LootType.SCROLL, LootType.IDOL));
                }
                case CENTER -> {
                    if (nb < 2) {
                        bigsPerCell.put(cell, nb + 1);
                        bothBig(f, s, rnd.nextBoolean() ? BigType.BUST : BigType.CHEST, mult);
                    } else both(f, s, small(mult, LootType.GEM, LootType.IDOL, LootType.CROWN, LootType.CHALICE));
                }
            }
        }
    }

    private java.util.function.Supplier<PouchItem> small(double mult, LootType... pool) {
        LootType t = pool[rnd.nextInt(pool.length)];
        int v = (int) Math.round((t.minValue + rnd.nextInt(t.maxValue - t.minValue + 1)) * mult);
        return () -> new PouchItem(t, v, 1, null);
    }

    private void both(Floor f, Floor.Spot s, java.util.function.Supplier<PouchItem> make) {
        drop(s.loc(), make.get(), new Vector());
        drop(Dungeon.mirror(f, s.loc()), make.get(), new Vector());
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
        b.onGround = true;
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

    // ------------------------------------------------------------------ carrying

    public BigLoot byEntity(Entity e) {
        for (BigLoot b : bigs) if (b.owns(e)) return b;
        return null;
    }

    public BigLoot carriedBy(UUID player) {
        for (BigLoot b : bigs) if (player.equals(b.carrier)) return b;
        return null;
    }

    public void grab(BigLoot b, Player p) {
        b.carrier = p.getUniqueId();
        b.lastToucher = p.getUniqueId();
        b.thief = null;
        b.onGround = false;
        b.vel.zero();
        p.playSound(p.getLocation(), Sound.ITEM_ARMOR_EQUIP_LEATHER, 1f, 0.8f);
    }

    /** 手を離す。throwVel が null ならそっと置く。 */
    public void release(BigLoot b, Vector throwVel) {
        Player p = b.carrier == null ? null : org.bukkit.Bukkit.getPlayer(b.carrier);
        b.carrier = null;
        if (throwVel != null) b.vel.copy(throwVel);
        else if (p != null) b.vel.copy(p.getVelocity().multiply(0.5));
        if (p != null) {
            // 壁の中に埋まらないよう、ふさがっていたら足元へ
            if (b.blockedAt(b.pos.getX(), b.pos.getY(), b.pos.getZ())) b.pos.copy(p.getLocation().toVector().add(new Vector(0, 0.1, 0)));
            p.playSound(p.getLocation(), Sound.ENTITY_ITEM_FRAME_REMOVE_ITEM, 1f, 0.7f);
        }
    }

    public void remove(BigLoot b) {
        b.remove();
        bigs.remove(b);
    }

    // ------------------------------------------------------------------ arrows vs. big loot

    public void track(AbstractArrow a) {
        arrows.put(a, a.getLocation().toVector());
    }

    // ------------------------------------------------------------------ tick

    public void tick() {
        // 抱えている物を目の前へ
        for (BigLoot b : new ArrayList<>(bigs)) {
            if (b.carrier != null) {
                Player p = org.bukkit.Bukkit.getPlayer(b.carrier);
                if (p == null || !p.isOnline()) {
                    release(b, null);
                    continue;
                }
                Location eye = p.getEyeLocation();
                Vector dir = eye.getDirection().setY(0);
                if (dir.lengthSquared() < 1e-6) dir = new Vector(0, 0, 1);
                dir.normalize();
                Vector target = eye.toVector().add(dir.multiply(1.1)).add(new Vector(0, -1.15, 0));
                if (b.blockedAt(target.getX(), target.getY(), target.getZ())) target = p.getLocation().toVector().add(new Vector(0, 0.9, 0));
                Vector delta = target.clone().subtract(b.pos).multiply(0.55);
                b.vel.copy(delta);
                b.pos.add(delta);
                b.yaw = p.getYaw();
                b.move();
            } else if (b.thief != null) {
                if (!b.thief.isValid() || b.thief.isDead()) {
                    b.thief = null;
                    continue;
                }
                Vector target = b.thief.getLocation().toVector().add(new Vector(0, 1.9, 0));
                b.vel.copy(target.clone().subtract(b.pos));
                b.pos.copy(target);
                b.yaw = b.thief.getYaw();
                b.move();
            } else {
                double impact = b.step();
                if (impact > 0.42) {
                    b.world.playSound(b.location(), Sound.BLOCK_DECORATED_POT_HIT, 1f, 0.8f);
                    match.noise(b.location(), 14);
                    damage(b, 1);
                } else if (impact > 0.15) {
                    b.world.playSound(b.location(), Sound.BLOCK_WOOD_HIT, 0.6f, 0.9f);
                }
                if (!b.onGround || b.vel.lengthSquared() > 1e-6) b.move();
            }
        }

        // 飛んでいる矢が大物に当たったか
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
            BigLoot hitBig = null;
            double best = Double.MAX_VALUE;
            for (BigLoot b : bigs) {
                if (a.getShooter() instanceof Player sp && sp.getUniqueId().equals(b.carrier)) continue;
                RayTraceResult rt = b.box().expand(0.1).rayTrace(from, d, len);
                if (rt != null) {
                    double dist = rt.getHitPosition().distance(from);
                    if (dist < best) {
                        best = dist;
                        hitBig = b;
                    }
                }
            }
            if (hitBig != null) {
                String type = a.getPersistentDataContainer().get(K.ARROW, PersistentDataType.STRING);
                int dmg = LootType.ARROW_HEAVY.id.equals(type) ? 3 : 1;
                Location at = from.clone().add(d.clone().multiply(best)).toLocation(a.getWorld());
                a.getWorld().spawnParticle(Particle.BLOCK, at, 12, 0.1, 0.1, 0.1, Material_CLAY_DATA);
                a.getWorld().playSound(at, Sound.BLOCK_DECORATED_POT_HIT, 1f, 1.2f);
                if (a.getShooter() instanceof Player sp) hitBig.lastToucher = sp.getUniqueId();
                damage(hitBig, dmg);
                a.remove();
                it.remove();
            }
        }
    }

    private static final org.bukkit.block.data.BlockData Material_CLAY_DATA = org.bukkit.Material.TERRACOTTA.createBlockData();

    public void damage(BigLoot b, int n) {
        b.hp -= n;
        if (b.hp <= 0) {
            shatter(b);
            return;
        }
        b.refresh();
        match.noise(b.location(), 12);
    }

    private void shatter(BigLoot b) {
        Location at = b.location().add(0, 0.4, 0);
        b.world.playSound(at, Sound.BLOCK_DECORATED_POT_SHATTER, 1.2f, 0.9f);
        b.world.spawnParticle(Particle.BLOCK, at, 40, 0.3, 0.3, 0.3, Material_CLAY_DATA);
        if (b.carrier != null) match.onCarryLost(b.carrier);
        int n = 3 + rnd.nextInt(3);
        int each = Math.max(1, (int) Math.round(b.baseValue * 0.15));
        for (int i = 0; i < n; i++) {
            Vector v = new Vector(rnd.nextDouble() - 0.5, 0.35, rnd.nextDouble() - 0.5).multiply(0.4);
            drop(at, new PouchItem(LootType.SHARD, each, 1, b.type.name + "の欠片"), v);
        }
        match.noise(at, 18);
        remove(b);
    }

    public void clear() {
        for (BigLoot b : bigs) b.remove();
        bigs.clear();
        for (Entity e : spawned) if (e.isValid()) e.remove();
        spawned.clear();
        bags.clear();
        arrows.clear();
    }
}

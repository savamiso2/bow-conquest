package io.github.savamiso2.bowheist.mob;

import io.github.savamiso2.bowheist.K;
import io.github.savamiso2.bowheist.loot.BigLoot;
import io.github.savamiso2.bowheist.loot.LootManager;
import io.github.savamiso2.bowheist.world.Dungeon;
import io.github.savamiso2.bowheist.world.Floor;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Husk;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Skeleton;
import org.bukkit.entity.Vindicator;
import org.bukkit.entity.Zombie;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * 敵（AI）。番兵（弓・動かない）、巡回兵（近接・音に寄る）、宝の守り手（中央から離れない）、盗人（後半に出て大物を持ち去る）。
 * どのチームの味方もしない。倒しても点にはならない。
 */
public final class MobManager {
    public enum Kind { SENTRY, PATROL, GUARDIAN, THIEF }

    private final LootManager loot;
    private final Random rnd = new Random();
    private final List<Mob> mobs = new ArrayList<>();
    private final Map<Mob, Location> home = new HashMap<>();
    private Floor floor;
    private boolean thievesOut;

    public MobManager(LootManager loot) {
        this.loot = loot;
    }

    public void populate(Floor f) {
        floor = f;
        thievesOut = false;
        int extraGuard = f.index >= 1 ? 1 : 0;
        for (int c = 0; c <= 3; c++) {
            for (int r = 0; r < Dungeon.ROWS; r++) {
                Location center = cell(f, c, r);
                boolean primary = c < 3 || r == 0;
                if (c == 2 && r != 1) pair(f, center, Kind.PATROL);
                if (c == 2 && r == 1) pair(f, center.clone().add(2, 0, 3), Kind.SENTRY);
                if (c == 3 && r == 0) pair(f, center, Kind.PATROL);
                if (c == 3 && r == 1) {
                    spawn(center.clone().add(-3, 0, -2), Kind.GUARDIAN);
                    spawn(center.clone().add(3, 0, 2), Kind.GUARDIAN);
                    if (extraGuard > 0) spawn(center.clone().add(0, 0, 3), Kind.SENTRY);
                }
                if (c == 1 && r != 1 && f.index >= 1 && primary) pair(f, center, Kind.PATROL);
            }
        }
    }

    private Location cell(Floor f, int c, int r) {
        return new Location(f.world, f.ox + c * Dungeon.CELL + 6.5, Dungeon.Y + 1, f.oz + r * Dungeon.CELL + 6.5);
    }

    private void pair(Floor f, Location at, Kind k) {
        spawn(at, k);
        spawn(Dungeon.mirror(f, at), k);
    }

    public Mob spawn(Location at, Kind kind) {
        Mob m = switch (kind) {
            case SENTRY -> at.getWorld().spawn(at, Skeleton.class, s -> {
                s.setShouldBurnInDay(false);
                attr(s, Attribute.MOVEMENT_SPEED, 0.0);
                attr(s, Attribute.MAX_HEALTH, 16);
                s.customName(Component.text("番兵", NamedTextColor.GRAY));
            });
            case PATROL -> at.getWorld().spawn(at, Zombie.class, z -> {
                z.setShouldBurnInDay(false);
                z.setAdult();
                attr(z, Attribute.MAX_HEALTH, 18);
                z.customName(Component.text("巡回兵", NamedTextColor.GRAY));
            });
            case GUARDIAN -> at.getWorld().spawn(at, Vindicator.class, v -> {
                attr(v, Attribute.MAX_HEALTH, 36);
                attr(v, Attribute.ATTACK_DAMAGE, 6);
                v.customName(Component.text("宝の守り手", NamedTextColor.GOLD));
            });
            case THIEF -> at.getWorld().spawn(at, Husk.class, h -> {
                h.setAdult();
                attr(h, Attribute.MAX_HEALTH, 14);
                attr(h, Attribute.MOVEMENT_SPEED, 0.3);
                h.customName(Component.text("盗人", NamedTextColor.DARK_PURPLE));
                EntityEquipment eq = h.getEquipment();
                eq.setHelmet(ItemStack.of(org.bukkit.Material.LEATHER_HELMET));
            });
        };
        m.setPersistent(false);
        m.setCustomNameVisible(false);
        m.setHealth(m.getAttribute(Attribute.MAX_HEALTH).getValue());
        m.getPersistentDataContainer().set(K.MOB, PersistentDataType.STRING, kind.name());
        if (m.getEquipment() != null) {
            m.getEquipment().setHelmetDropChance(0);
            m.getEquipment().setItemInMainHandDropChance(0);
        }
        mobs.add(m);
        home.put(m, at.clone());
        return m;
    }

    private static void attr(LivingEntity e, Attribute a, double v) {
        var inst = e.getAttribute(a);
        if (inst != null) inst.setBaseValue(v);
    }

    public static Kind kind(org.bukkit.entity.Entity e) {
        String s = e.getPersistentDataContainer().get(K.MOB, PersistentDataType.STRING);
        return s == null ? null : Kind.valueOf(s);
    }

    /** 音がした。近くの巡回兵と盗人以外が寄ってくる。 */
    public void noise(Location at, double radius) {
        for (Mob m : mobs) {
            if (!m.isValid() || m.getWorld() != at.getWorld()) continue;
            Kind k = kind(m);
            if (k != Kind.PATROL && k != Kind.GUARDIAN) continue;
            if (m.getLocation().distanceSquared(at) > radius * radius) continue;
            if (m.getTarget() instanceof Player t && t.getLocation().distanceSquared(m.getLocation()) < 36) continue;
            if (k == Kind.GUARDIAN && home.get(m).distanceSquared(at) > 100) continue;
            m.getPathfinder().moveTo(at, 1.15);
        }
    }

    /** 後半になったら盗人を出す。 */
    public void releaseThieves() {
        if (thievesOut || floor == null) return;
        thievesOut = true;
        Location a = cell(floor, 3, 0);
        spawn(a, Kind.THIEF);
        spawn(Dungeon.mirror(floor, a), Kind.THIEF);
    }

    public void tick(int now) {
        mobs.removeIf(m -> !m.isValid() || m.isDead());
        if (now % 10 != 0) return;
        for (Mob m : mobs) {
            Kind k = kind(m);
            if (k == Kind.GUARDIAN) {
                Location h = home.get(m);
                if (m.getLocation().distanceSquared(h) > 64) {
                    m.setTarget(null);
                    m.getPathfinder().moveTo(h, 1.2);
                }
            } else if (k == Kind.THIEF) {
                thief(m);
            }
        }
    }

    private void thief(Mob m) {
        m.setTarget(null);
        BigLoot holding = null;
        for (BigLoot b : loot.bigs) if (b.thief == m) holding = b;
        if (holding != null) {
            // 持ったら出発部屋から遠い角の方へ逃げる
            Location far = home.get(m).clone().add(rnd.nextInt(21) - 10, 0, rnd.nextInt(11) - 5);
            if (m.getPathfinder().getCurrentPath() == null) m.getPathfinder().moveTo(far, 1.0);
            return;
        }
        BigLoot best = null;
        double bd = 24 * 24;
        for (BigLoot b : loot.bigs) {
            if (b.carried() || b.world != m.getWorld()) continue;
            double d = b.location().distanceSquared(m.getLocation());
            if (d < bd) {
                bd = d;
                best = b;
            }
        }
        if (best == null) return;
        if (bd < 2.5) {
            best.thief = m;
            best.onGround = false;
            m.getWorld().playSound(m.getLocation(), org.bukkit.Sound.ENTITY_WITCH_CELEBRATE, 1f, 1.3f);
        } else {
            m.getPathfinder().moveTo(best.location(), 1.1);
        }
    }

    /** 敵が倒れた: 持っていた大物は下ろす。 */
    public void onDeath(Mob m) {
        for (BigLoot b : loot.bigs) {
            if (b.thief == m) {
                b.thief = null;
                b.vel.zero();
            }
        }
        mobs.remove(m);
    }

    public void clear() {
        for (Mob m : mobs) if (m.isValid()) m.remove();
        mobs.clear();
        home.clear();
        floor = null;
    }
}

package io.github.savamiso2.bowheist.loot;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Mob;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.UUID;

/** 抱えて運ぶ大物。見た目はアイテムディスプレイ、当たり判定はインタラクション。揺れや落下は自前の簡単な物理。 */
public final class BigLoot {
    public static final double HALF = 0.45, TALL = 0.9;

    public final BigType type;
    public final int baseValue;
    public int hp;
    public final World world;
    public final Vector pos;          // 底の中心
    public final Vector vel = new Vector();
    public boolean onGround;
    public float yaw;
    public UUID carrier;
    public Mob thief;
    public UUID lastToucher;
    ItemDisplay display;
    Interaction hit;
    TextDisplay label;
    int stage = -1;

    BigLoot(BigType type, int baseValue, Location at) {
        this.type = type;
        this.baseValue = baseValue;
        this.hp = type.hp;
        this.world = at.getWorld();
        this.pos = at.toVector();
        this.yaw = at.getYaw();
    }

    public int value() {
        return (int) Math.round(baseValue * (0.5 + 0.5 * hp / (double) type.hp));
    }

    public int crackStage() {
        if (hp >= type.hp) return 0;
        double f = hp / (double) type.hp;
        return f > 0.6 ? 1 : f > 0.3 ? 2 : 3;
    }

    public boolean carried() {
        return carrier != null || thief != null;
    }

    public BoundingBox box() {
        return new BoundingBox(pos.getX() - HALF, pos.getY(), pos.getZ() - HALF, pos.getX() + HALF, pos.getY() + TALL, pos.getZ() + HALF);
    }

    public Location location() {
        return new Location(world, pos.getX(), pos.getY(), pos.getZ(), yaw, 0);
    }

    public boolean owns(org.bukkit.entity.Entity e) {
        return e != null && (e.equals(hit) || e.equals(display) || e.equals(label));
    }

    void spawn() {
        Location l = location();
        display = world.spawn(l, ItemDisplay.class, d -> {
            d.setItemStack(Items.big(type, 0));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            d.setTransformation(new Transformation(new Vector3f(0, 0.5f, 0), new AxisAngle4f(), new Vector3f(1f), new AxisAngle4f()));
            d.setTeleportDuration(2);
            d.setShadowRadius(0.45f);
            d.setShadowStrength(0.6f);
            d.setPersistent(false);
        });
        hit = world.spawn(l, Interaction.class, i -> {
            i.setInteractionWidth((float) (HALF * 2));
            i.setInteractionHeight((float) TALL);
            i.setResponsive(true);
            i.setPersistent(false);
        });
        label = world.spawn(l.clone().add(0, 1.25, 0), TextDisplay.class, t -> {
            t.setBillboard(Display.Billboard.CENTER);
            t.setTeleportDuration(2);
            t.setShadowed(true);
            t.setBackgroundColor(org.bukkit.Color.fromARGB(110, 20, 14, 20));
            t.setPersistent(false);
        });
        refresh();
    }

    void refresh() {
        int st = crackStage();
        if (st != stage && display != null && display.isValid()) {
            display.setItemStack(Items.big(type, st));
            stage = st;
        }
        if (label != null && label.isValid()) {
            label.text(net.kyori.adventure.text.Component.text(type.name + "  " + value(), Items.GOLD)
                    .append(net.kyori.adventure.text.Component.text("  " + "■".repeat(hp) + "□".repeat(type.hp - hp),
                            hp * 3 <= type.hp ? net.kyori.adventure.text.format.NamedTextColor.RED : Items.MUTED)));
        }
    }

    void move() {
        Location l = location();
        if (display != null && display.isValid()) display.teleport(l);
        if (hit != null && hit.isValid()) hit.teleport(l);
        if (label != null && label.isValid()) label.teleport(l.clone().add(0, carried() ? 1.15 : 1.25, 0));
    }

    void remove() {
        if (display != null) display.remove();
        if (hit != null) hit.remove();
        if (label != null) label.remove();
    }

    // ------------------------------------------------------------------ physics

    static boolean solid(World w, double x, double y, double z) {
        Block b = w.getBlockAt((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
        return b.getType().isSolid() || b.getType() == org.bukkit.Material.BARRIER;
    }

    boolean blockedAt(double x, double y, double z) {
        double r = HALF - 0.05;
        for (double dy : new double[]{0.15, TALL - 0.1}) {
            if (solid(world, x - r, y + dy, z - r) || solid(world, x + r, y + dy, z - r)
                    || solid(world, x - r, y + dy, z + r) || solid(world, x + r, y + dy, z + r)) return true;
        }
        return false;
    }

    boolean floorAt(double x, double y, double z) {
        double r = HALF - 0.1;
        return solid(world, x, y - 0.01, z) || solid(world, x - r, y - 0.01, z - r) || solid(world, x + r, y - 0.01, z + r)
                || solid(world, x - r, y - 0.01, z + r) || solid(world, x + r, y - 0.01, z - r);
    }

    /** 1tick進める。戻り値はぶつかった強さ（0なら衝突なし）。 */
    double step() {
        double impact = 0;
        if (onGround && !floorAt(pos.getX(), pos.getY(), pos.getZ())) onGround = false;
        if (onGround && vel.lengthSquared() < 1e-4) {
            vel.zero();
            return 0;
        }
        if (!onGround) vel.setY(vel.getY() - 0.06);
        double nx = pos.getX() + vel.getX();
        if (blockedAt(nx, pos.getY(), pos.getZ())) {
            impact = Math.max(impact, Math.abs(vel.getX()));
            vel.setX(-vel.getX() * 0.25);
        } else pos.setX(nx);
        double nz = pos.getZ() + vel.getZ();
        if (blockedAt(pos.getX(), pos.getY(), nz)) {
            impact = Math.max(impact, Math.abs(vel.getZ()));
            vel.setZ(-vel.getZ() * 0.25);
        } else pos.setZ(nz);
        double ny = pos.getY() + vel.getY();
        if (vel.getY() <= 0 && floorAt(pos.getX(), ny, pos.getZ())) {
            impact = Math.max(impact, -vel.getY());
            pos.setY(Math.floor(ny - 0.01) + 1);
            vel.setY(0);
            if (!onGround) {
                vel.setX(vel.getX() * 0.5);
                vel.setZ(vel.getZ() * 0.5);
            }
            onGround = true;
        } else if (vel.getY() > 0 && blockedAt(pos.getX(), ny, pos.getZ())) {
            impact = Math.max(impact, vel.getY());
            vel.setY(0);
        } else {
            pos.setY(ny);
            onGround = false;
        }
        if (onGround) {
            vel.setX(vel.getX() * 0.55);
            vel.setZ(vel.getZ() * 0.55);
            yaw += (float) (vel.length() * 40);
        }
        vel.multiply(0.98);
        if (pos.getY() < -10) pos.setY(-10);
        return impact;
    }
}

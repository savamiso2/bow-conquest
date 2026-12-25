package io.github.savamiso2.bowheist.loot;

import io.github.savamiso2.bowheist.game.Side;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 掴んでいる人の手元から戦利品へ伸びる光の線（REPO式）。手元からは狙っている向きに出て、掴んだ点へ曲がりこむ。
 * 物が遅れるほど、振り回すほど大きく曲がる。綱引き中は白く震える。
 */
final class GrabBeams {
    /** 1本を何個の帯でつなぐか。光の粒の模様は4個で1周する。 */
    private static final int PARTS = 8, PHASES = 4;

    private static final class Beam {
        final ItemDisplay[] d = new ItemDisplay[PARTS];
        final Vector3d bend = new Vector3d();
        String model;
        int seen;

        void remove() {
            for (ItemDisplay e : d) if (e != null) e.remove();
        }
    }

    private final Map<UUID, Beam> beams = new HashMap<>();

    /** aim は狙っている点、to は掴んだ点。strain は 0〜1（出している力）。 */
    void show(Player p, Side side, Vector3d aim, Vector3d to, double strain, boolean tug, int now) {
        Location hand = p.getEyeLocation();
        Vector look = hand.getDirection();
        Vector right = look.clone().crossProduct(new Vector(0, 1, 0));
        if (right.lengthSquared() > 1e-6) hand.add(right.normalize().multiply(0.32));
        hand.add(look.multiply(0.45)).add(0, -0.38, 0);
        hand.setYaw(0);
        hand.setPitch(0);

        Beam b = beams.computeIfAbsent(p.getUniqueId(), u -> new Beam());
        boolean fresh = b.d[0] == null || !b.d[0].isValid() || b.d[0].getWorld() != p.getWorld();
        // 曲がる所は狙いに少し遅れてついてくる（振るとしなる）
        if (fresh) b.bend.set(aim);
        else b.bend.lerp(aim, 0.45);
        b.seen = now;

        Vector3d end = new Vector3d(to).sub(hand.getX(), hand.getY(), hand.getZ());
        Vector3d mid = new Vector3d(b.bend).sub(hand.getX(), hand.getY(), hand.getZ());
        mid.y -= 0.05 * end.length(); // まっすぐ持っていても、わずかにたるむ
        ThreadLocalRandom r = ThreadLocalRandom.current();
        if (tug && now % 3 == 0) p.getWorld().spawnParticle(Particle.CRIT, to.x, to.y, to.z, 3, 0.1, 0.1, 0.1, 0.25);
        String model = (side == Side.BLUE ? "blue" : "red") + (tug ? "_tug" : "");
        boolean recolor = !model.equals(b.model);
        b.model = model;
        if (fresh) b.remove();

        Vector3d a = new Vector3d();
        for (int i = 0; i < PARTS; i++) {
            Vector3d z = curve(mid, end, (i + 1) / (double) PARTS);
            if (tug && i < PARTS - 1) z.add(r.nextDouble(-0.09, 0.09), r.nextDouble(-0.09, 0.09), r.nextDouble(-0.09, 0.09));
            float width = 0.07f + 0.04f * i / PARTS + 0.06f * (float) strain;
            if (tug) width = 0.18f + r.nextFloat() * 0.10f;
            Transformation t = part(a, z, width);
            a = z;
            ItemStack item = Items.band(model + "_" + i % PHASES);
            if (fresh) {
                b.d[i] = p.getWorld().spawn(hand, ItemDisplay.class, d -> {
                    d.setItemStack(item);
                    d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                    d.setBrightness(new Display.Brightness(15, 15));
                    d.setTeleportDuration(2);
                    d.setInterpolationDuration(2);
                    d.setViewRange(2f);
                    d.setPersistent(false);
                    d.setTransformation(t);
                });
                continue;
            }
            ItemDisplay d = b.d[i];
            if (recolor) d.setItemStack(item);
            d.teleport(hand);
            d.setInterpolationDelay(0);
            d.setTransformation(t);
        }
    }

    /** 手元（原点）から mid に引かれながら end へ向かう曲線。 */
    static Vector3d curve(Vector3d mid, Vector3d end, double t) {
        return new Vector3d(mid).mul(2 * t * (1 - t)).fma(t * t, end);
    }

    /** a から b までの帯。ねじれないよう、左右と上下の向きだけで回す。 */
    private static Transformation part(Vector3d a, Vector3d b, float width) {
        Vector3f dir = new Vector3f((float) (b.x - a.x), (float) (b.y - a.y), (float) (b.z - a.z));
        float len = Math.max(0.01f, dir.length()), flat = (float) Math.hypot(dir.x, dir.z);
        Quaternionf q = new Quaternionf().rotateY((float) Math.atan2(dir.x, dir.z)).rotateX((float) -Math.atan2(dir.y, flat));
        Vector3f at = new Vector3f((float) (a.x + b.x) / 2, (float) (a.y + b.y) / 2, (float) (a.z + b.z) / 2);
        return new Transformation(at, q, new Vector3f(width, width, len * 1.03f), new Quaternionf());
    }

    /** このtickに掴んでいなかった人の線を消す。 */
    void sweep(int now) {
        for (Iterator<Beam> it = beams.values().iterator(); it.hasNext(); ) {
            Beam b = it.next();
            if (b.seen == now) continue;
            b.remove();
            it.remove();
        }
    }

    void clear() {
        for (Beam b : beams.values()) b.remove();
        beams.clear();
    }
}

package io.github.savamiso2.bowheist.loot;

import io.github.savamiso2.bowheist.game.Side;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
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

/** 掴んでいる人の手元から戦利品へ伸びる光の帯。力がかかるほど太く、綱引き中は白く震える。 */
final class GrabBeams {
    private static final class Band {
        ItemDisplay d;
        String model;
        int seen;
    }

    private final Map<UUID, Band> bands = new HashMap<>();

    /** strain は 0〜1（出している力）。 */
    void show(Player p, Side side, Vector3d to, double strain, boolean tug, int now) {
        Location hand = p.getEyeLocation();
        Vector look = hand.getDirection();
        Vector right = look.clone().crossProduct(new Vector(0, 1, 0));
        if (right.lengthSquared() > 1e-6) hand.add(right.normalize().multiply(0.32));
        hand.add(look.multiply(0.45)).add(0, -0.38, 0);
        hand.setYaw(0);
        hand.setPitch(0);
        Vector3f dir = new Vector3f((float) (to.x - hand.getX()), (float) (to.y - hand.getY()), (float) (to.z - hand.getZ()));
        float width = 0.10f + 0.06f * (float) strain;
        if (tug) {
            ThreadLocalRandom r = ThreadLocalRandom.current();
            dir.add((r.nextFloat() - 0.5f) * 0.22f, (r.nextFloat() - 0.5f) * 0.22f, (r.nextFloat() - 0.5f) * 0.22f);
            width = 0.22f + r.nextFloat() * 0.10f;
            if (now % 3 == 0) p.getWorld().spawnParticle(Particle.CRIT, to.x, to.y, to.z, 3, 0.1, 0.1, 0.1, 0.25);
        }
        float len = Math.max(0.05f, dir.length());
        Quaternionf q = new Quaternionf().rotationTo(new Vector3f(0, 0, 1), new Vector3f(dir).div(len));
        Transformation t = new Transformation(new Vector3f(dir).mul(0.5f), q, new Vector3f(width, width, len), new Quaternionf());
        String model = (side == Side.BLUE ? "blue" : "red") + (tug ? "_tug" : "");

        Band b = bands.computeIfAbsent(p.getUniqueId(), u -> new Band());
        b.seen = now;
        if (b.d == null || !b.d.isValid() || b.d.getWorld() != p.getWorld()) {
            if (b.d != null) b.d.remove();
            b.model = model;
            b.d = p.getWorld().spawn(hand, ItemDisplay.class, d -> {
                d.setItemStack(Items.band(model));
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                d.setBrightness(new Display.Brightness(15, 15));
                d.setTeleportDuration(2);
                d.setInterpolationDuration(2);
                d.setViewRange(2f);
                d.setPersistent(false);
                d.setTransformation(t);
            });
            return;
        }
        if (!model.equals(b.model)) {
            b.model = model;
            b.d.setItemStack(Items.band(model));
        }
        b.d.teleport(hand);
        b.d.setInterpolationDelay(0);
        b.d.setTransformation(t);
    }

    /** このtickに掴んでいなかった人の帯を消す。 */
    void sweep(int now) {
        for (Iterator<Band> it = bands.values().iterator(); it.hasNext(); ) {
            Band b = it.next();
            if (b.seen == now) continue;
            b.d.remove();
            it.remove();
        }
    }

    void clear() {
        for (Band b : bands.values()) b.d.remove();
        bands.clear();
    }
}

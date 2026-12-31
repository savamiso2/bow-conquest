package io.github.savamiso2.bowheist.game;

import io.github.savamiso2.bowheist.hud.Sfx;
import io.github.savamiso2.bowheist.loot.BigType;
import io.github.savamiso2.bowheist.loot.Items;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.function.IntConsumer;

/** 結果画面で、運び込んだ戦利品を1つずつ落として山に積む。 */
final class LootPile {
    /** 運び込んだ1つ。stage はひびの段階。 */
    record Take(BigType type, int stage, int value) {}

    /** 山の中の場所（山の中心の床からの相対。y は底）。 */
    record Slot(Take take, double x, double y, double z, float yaw) {}

    private static final double CELL = 0.2, WIDE = 3.6, DEEP = 2.2;
    private static final int MAX = 60;

    private LootPile() {}

    /** 山の土台（金の段）の高さ。x, z は山の中心からのブロック。 */
    static double mound(int x, int z) {
        double cx = Math.abs(x + 0.5), cz = Math.abs(z + 0.5);
        if (cx > 3 || cz > 2 || cx > 2 && cz > 1) return 0;
        if (cx > 2 || cz > 1) return 0.5;
        return cx < 1 && z == 0 ? 1.5 : 1;
    }

    /** 大きい物を下に、めり込まないように積む場所を決める。正面は北（-z）。 */
    static List<Slot> pack(List<Take> takes, long seed) {
        Random rnd = new Random(seed);
        List<Take> order = new ArrayList<>(takes);
        if (order.size() > MAX) { // 多すぎる時は高い物を残す
            order.sort(Comparator.comparingInt((Take t) -> -t.value));
            order = new ArrayList<>(order.subList(0, MAX));
        }
        // 球の上には物が乗らないので、最後に置く
        order.sort(Comparator.comparing((Take t) -> t.type == BigType.ORB).thenComparingDouble(t -> -t.type.hx * t.type.hz * t.type.hy));
        int nx = (int) (WIDE * 2 / CELL), nz = (int) (DEEP * 2 / CELL);
        double[][] ground = new double[nx][nz], top = new double[nx][nz];
        for (int x = 0; x < nx; x++)
            for (int z = 0; z < nz; z++) top[x][z] = ground[x][z] = mound((int) Math.floor((x + 0.5) * CELL - WIDE), (int) Math.floor((z + 0.5) * CELL - DEEP));
        List<Slot> out = new ArrayList<>();
        for (Take t : order) {
            float jitter = (rnd.nextFloat() - 0.5f) * 0.7f;
            double c = Math.abs(Math.cos(jitter)), s = Math.abs(Math.sin(jitter));
            int hx = (int) Math.ceil((t.type.hx * c + t.type.hz * s) / CELL), hz = (int) Math.ceil((t.type.hx * s + t.type.hz * c) / CELL);
            double back = t.type.hy > 0.7 ? 0.9 : -0.3; // 背の高い物は奥
            double best = Double.MAX_VALUE, by = 0;
            int bx = nx / 2, bz = nz / 2;
            for (int x = hx; x <= nx - hx; x++) {
                for (int z = hz; z <= nz - hz; z++) {
                    double hi = 0, lo = 99, floor = 0;
                    for (int i = x - hx; i < x + hx; i++)
                        for (int k = z - hz; k < z + hz; k++) {
                            hi = Math.max(hi, top[i][k]);
                            lo = Math.min(lo, top[i][k]);
                            floor = Math.max(floor, ground[i][k]);
                        }
                    double dx = x * CELL - WIDE, dz = z * CELL - DEEP - back;
                    double score = (hi - floor) * 1.3 + (hi - lo) * 1.1 + Math.hypot(dx * 0.8, dz) * 0.6 + rnd.nextDouble() * 0.05;
                    if (score < best) {
                        best = score;
                        by = hi;
                        bx = x;
                        bz = z;
                    }
                }
            }
            for (int i = bx - hx; i < bx + hx; i++) for (int k = bz - hz; k < bz + hz; k++) top[i][k] = by + t.type.hy * 2;
            out.add(new Slot(t, bx * CELL - WIDE, by, bz * CELL - DEEP, (float) Math.PI + jitter));
        }
        return out;
    }

    private static int gap(int n) {
        return Math.max(2, Math.min(8, 140 / Math.max(1, n)));
    }

    /** n 個を落とし終わるまでの tick。 */
    static int length(int n) {
        return 38 + (n - 1) * gap(n);
    }

    /** 落としていく。出した物は out に入れる。landed は積まれた数（1〜）。 */
    static void drop(Plugin plugin, Location base, List<Slot> slots, List<Entity> out, java.util.function.BooleanSupplier alive, IntConsumer landed) {
        int gap = gap(slots.size());
        for (int i = 0; i < slots.size(); i++) {
            Slot s = slots.get(i);
            int n = i + 1;
            Location at = base.clone().add(s.x, s.y + s.take.type.hy, s.z);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!alive.getAsBoolean()) return;
                ItemDisplay d = at.getWorld().spawn(at, ItemDisplay.class, e -> {
                    e.setItemStack(Items.big(s.take.type, s.take.stage));
                    e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                    e.setBrightness(new Display.Brightness(14, 14));
                    e.setPersistent(false);
                    e.setTransformation(pose(s, 7));
                });
                out.add(d);
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    d.setInterpolationDelay(0);
                    d.setInterpolationDuration(6);
                    d.setTransformation(pose(s, 0));
                }, 2L);
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (!d.isValid()) return;
                    Sfx.loot(at, "bump", s.take.type, 0.9, 1);
                    landed.accept(n);
                }, 8L);
            }, 30L + (long) i * gap);
        }
    }

    private static Transformation pose(Slot s, float up) {
        return new Transformation(new Vector3f(0, up, 0), new AxisAngle4f(s.yaw, 0, 1, 0), new Vector3f(1), new AxisAngle4f());
    }
}

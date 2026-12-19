package io.github.savamiso2.bowconquest.util;

import io.github.savamiso2.bowconquest.BowConquestPlugin;
import org.bukkit.Axis;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Orientable;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;

/**
 * ブロックディスプレイで作る演出（予告の円、柱、光線、鎖、ドーム、衝撃波）。
 * どれも寿命付きで、試合が終わると clear() でまとめて消える。
 * 動きは interpolation（補間）に任せて、毎tickのテレポートはしない。
 */
public final class Vfx {
    private final BowConquestPlugin plugin;
    private final List<Piece> pieces = new ArrayList<>();

    /** 1つの演出部品。age が life を超えると消える。 */
    public static final class Piece {
        public final BlockDisplay d;
        int age;
        final int life;
        Consumer<Piece> onTick;

        Piece(BlockDisplay d, int life) {
            this.d = d;
            this.life = life;
        }

        public boolean alive() {
            return d.isValid() && age <= life;
        }

        public int age() {
            return age;
        }
    }

    public Vfx(BowConquestPlugin plugin) {
        this.plugin = plugin;
    }

    public static BlockData chain(Axis axis) {
        BlockData bd = Material.IRON_CHAIN.createBlockData();
        if (bd instanceof Orientable o) o.setAxis(axis);
        return bd;
    }

    // ------------------------------------------------------------------ 基本

    /** 箱を1つ出す。tf は Display の変形、viewers が null なら全員に見える。 */
    public Piece box(Location at, BlockData look, Transformation tf, int life, Color glow, Collection<Player> viewers) {
        Location base = at.clone();
        base.setYaw(0);
        base.setPitch(0);
        BlockDisplay d = base.getWorld().spawn(base, BlockDisplay.class, e -> {
            e.setBlock(look);
            e.setPersistent(false);
            e.setBrightness(new Display.Brightness(15, 15));
            e.setShadowRadius(0);
            e.setViewRange(4f);
            e.setTransformation(tf);
            if (glow != null) {
                e.setGlowing(true);
                e.setGlowColorOverride(glow);
            }
            if (viewers != null) e.setVisibleByDefault(false);
        });
        if (viewers != null) for (Player p : viewers) p.showEntity(plugin, d);
        Piece pc = new Piece(d, life);
        pieces.add(pc);
        return pc;
    }

    public Piece box(Location at, Material m, Transformation tf, int life) {
        return box(at, m.createBlockData(), tf, life, null, null);
    }

    /** 補間で次の形に動かす。 */
    public static void morph(Piece p, Transformation tf, int ticks) {
        if (!p.d.isValid()) return;
        p.d.setInterpolationDelay(0);
        p.d.setInterpolationDuration(ticks);
        p.d.setTransformation(tf);
    }

    public static Transformation tf(Vector3f translation, Quaternionf rot, Vector3f scale) {
        return new Transformation(translation, rot, scale, new Quaternionf());
    }

    /** 中心が原点に来る箱の変形（size は各辺、rot で回す）。 */
    public static Transformation centered(Vector3f size, Quaternionf rot, Vector3f offset) {
        Vector3f half = new Vector3f(size).mul(-0.5f);
        rot.transform(half);
        return tf(half.add(offset), rot, size);
    }

    // ------------------------------------------------------------------ 形

    /** from から to へ伸びる角棒（光線・鎖・線）。 */
    public Piece beam(Location from, Location to, BlockData look, float thick, int life, Color glow, Collection<Player> viewers) {
        Vector d = to.toVector().subtract(from.toVector());
        float len = (float) d.length();
        return box(from, look, beamTf(d, thick, len), life, glow, viewers);
    }

    public static Transformation beamTf(Vector dir, float thick, float len) {
        Vector3f z = new Vector3f((float) dir.getX(), (float) dir.getY(), (float) dir.getZ());
        if (z.lengthSquared() < 1e-6) z.set(0, 0, 1);
        z.normalize();
        Quaternionf q = new Quaternionf().rotationTo(new Vector3f(0, 0, 1), z);
        Vector3f off = new Vector3f(-thick / 2, -thick / 2, 0);
        q.transform(off);
        return tf(off, q, new Vector3f(thick, thick, Math.max(0.01f, len)));
    }

    /** 角棒の向きと長さを付け直す（追従する光線・鎖）。 */
    public void aim(Piece p, Location from, Location to, float thick) {
        if (!p.d.isValid()) return;
        Location f = from.clone();
        f.setYaw(0);
        f.setPitch(0);
        p.d.setTeleportDuration(1);
        p.d.teleport(f);
        Vector d = to.toVector().subtract(from.toVector());
        p.d.setInterpolationDelay(0);
        p.d.setInterpolationDuration(1);
        p.d.setTransformation(beamTf(d, thick, (float) d.length()));
    }

    /** 地面に平たい輪。segments 個の板を並べる。grow>0 なら 0 から radius へ広がる。 */
    public List<Piece> ring(Location center, double radius, BlockData look, int life, int grow, Color glow, Collection<Player> viewers) {
        List<Piece> out = new ArrayList<>();
        int segs = Math.max(12, (int) (radius * 6));
        float segLen = (float) (2 * Math.PI * radius / segs) * 1.08f;
        for (int i = 0; i < segs; i++) {
            double a = Math.PI * 2 * i / segs;
            Transformation full = ringSeg(a, radius, segLen, 0.08f, 0.14f);
            Transformation start = grow > 0 ? ringSeg(a, 0.05, segLen * 0.05f, 0.08f, 0.14f) : full;
            Piece p = box(center.clone().add(0, 0.06, 0), look, start, life, glow, viewers);
            if (grow > 0) {
                Transformation target = full;
                later(p, 2, () -> morph(p, target, grow));
            }
            out.add(p);
        }
        return out;
    }

    private static Transformation ringSeg(double a, double r, float len, float h, float w) {
        Quaternionf q = new Quaternionf().rotationY((float) (-a + Math.PI / 2));
        Vector3f size = new Vector3f(len, h, w);
        return centered(size, q, new Vector3f((float) (Math.cos(a) * r), h / 2, (float) (Math.sin(a) * r)));
    }

    /** 縦の柱（ビーコンの光のような目印）。 */
    public Piece pillar(Location base, BlockData look, float width, float height, int life, Color glow) {
        Piece p = box(base, look, centered(new Vector3f(width, 0.01f, width), new Quaternionf(), new Vector3f(0, 0, 0)), life, glow, null);
        later(p, 1, () -> morph(p, centered(new Vector3f(width, height, width), new Quaternionf(), new Vector3f(0, height / 2, 0)), 4));
        return p;
    }

    /** 地面から岩が突き出して沈む衝撃波。 */
    public void shockwave(Location center, double radius, BlockData look) {
        int n = Math.max(10, (int) (radius * 5));
        for (int ring = 1; ring <= 2; ring++) {
            double r = radius * ring / 2.0;
            for (int i = 0; i < n; i++) {
                double a = Math.PI * 2 * i / n + ring * 0.3;
                float s = 0.35f + (float) Math.random() * 0.25f;
                Quaternionf q = new Quaternionf().rotationXYZ((float) (Math.random() - 0.5), (float) (Math.random() * 6), (float) (Math.random() - 0.5));
                Vector3f pos = new Vector3f((float) (Math.cos(a) * r), -0.5f, (float) (Math.sin(a) * r));
                Piece p = box(center, look, centered(new Vector3f(s, s, s), q, pos), 16, null, null);
                int delay = ring * 2;
                later(p, delay, () -> morph(p, centered(new Vector3f(s, s, s), q, new Vector3f(pos.x, 0.35f + s / 2, pos.z)), 3));
                later(p, delay + 8, () -> morph(p, centered(new Vector3f(0.01f, 0.01f, 0.01f), q, new Vector3f(pos.x, -0.2f, pos.z)), 6));
            }
        }
    }

    /** 半球のドーム（緯度ごとの輪を板で組む）。 */
    public List<Piece> dome(Location center, double radius, BlockData look, int life, Color glow) {
        List<Piece> out = new ArrayList<>();
        int rows = Math.max(4, (int) (radius / 1.2));
        for (int row = 0; row < rows; row++) {
            double phi = (Math.PI / 2) * (row + 0.5) / rows;
            double rr = radius * Math.cos(phi), y = radius * Math.sin(phi);
            int segs = Math.max(6, (int) (rr * 2 * Math.PI / 1.4));
            float segLen = (float) (2 * Math.PI * rr / segs) * 1.05f;
            float segH = (float) (Math.PI / 2 * radius / rows) * 1.05f;
            for (int i = 0; i < segs; i++) {
                double a = Math.PI * 2 * i / segs;
                Quaternionf q = new Quaternionf().rotationY((float) (-a + Math.PI / 2)).rotateX((float) -phi);
                Vector3f size = new Vector3f(segLen, segH, 0.06f);
                Vector3f pos = new Vector3f((float) (Math.cos(a) * rr), (float) y, (float) (Math.sin(a) * rr));
                Piece p = box(center, look, centered(new Vector3f(size).mul(0.01f), q, pos), life, glow, null);
                later(p, 1 + row, () -> morph(p, centered(size, q, pos), 5));
                out.add(p);
            }
        }
        return out;
    }

    /** 毎tick呼ばれる処理を付ける（追従など）。 */
    public void onTick(Piece p, Consumer<Piece> step) {
        Consumer<Piece> prev = p.onTick;
        p.onTick = prev == null ? step : prev.andThen(step);
    }

    /** age==ticks のときに一度だけ実行。 */
    public void later(Piece p, int ticks, Runnable r) {
        int at = p.age + ticks;
        onTick(p, pc -> { if (pc.age == at) r.run(); });
    }

    public void kill(Piece p) {
        p.d.remove();
    }

    public void kill(Collection<Piece> ps) {
        for (Piece p : ps) p.d.remove();
    }

    /** 小さくしてから消す。 */
    public void fade(Collection<Piece> ps, int ticks) {
        for (Piece p : ps) {
            Transformation t = p.d.getTransformation();
            Vector3f s = new Vector3f(t.getScale());
            Vector3f c = new Vector3f(s).mul(0.5f);
            t.getLeftRotation().transform(c);
            c.add(t.getTranslation());
            morph(p, new Transformation(c, t.getLeftRotation(), new Vector3f(0.001f), t.getRightRotation()), ticks);
        }
    }

    public void tick() {
        for (Piece p : new ArrayList<>(pieces)) {
            if (!p.d.isValid()) continue;
            if (p.onTick != null) p.onTick.accept(p);
            p.age++;
            if (p.age > p.life) p.d.remove();
        }
        pieces.removeIf(p -> !p.d.isValid());
    }

    public void clear() {
        for (Piece p : pieces) p.d.remove();
        pieces.clear();
    }
}

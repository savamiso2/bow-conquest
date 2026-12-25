package io.github.savamiso2.bowheist.loot;

import io.github.savamiso2.bowheist.game.Side;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * 掴んでいる人の手元から戦利品へ伸びる光の線（REPO式）。手元からは狙っている向きに出て、掴んだ点へ曲がりこむ。
 * 物が遅れるほど、振り回すほど大きく曲がる。
 * 1本は短い区切りをつないだもので、区切りごとに文字を1つ置く。絵はシェーダー（tools/shaders/text.*）が描く。
 */
final class GrabBeams {
    /** 1本を何個の区切りでつなぐか（tools/hud_art.py と text.vsh も同じ数）。力は 0〜7 の8段階。 */
    private static final int PARTS = 10, FORCES = 8;
    private static final Key FONT = Key.key("bowheist", "beam");
    /** 線の文字だという目印の不透明度。 */
    static final byte MARK = (byte) 250;
    /** 文字の板の左端の x と幅（ブロック）。幅2px・送り3px の文字を1つ置いたとき。 */
    private static final float LEFT = -0.0125f, WIDTH = 0.05f;

    private static final class Beam {
        final TextDisplay[] d = new TextDisplay[PARTS];
        final Quaternionf[] turn = new Quaternionf[PARTS];
        final Vector3d bend = new Vector3d();
        int seen;

        void remove() {
            for (TextDisplay e : d) if (e != null) e.remove();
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
        if (tug && now % 3 == 0) p.getWorld().spawnParticle(Particle.CRIT, to.x, to.y, to.z, 3, 0.1, 0.1, 0.1, 0.25);
        if (fresh) b.remove();

        int row = (tug ? 2 : 0) + (side == Side.BLUE ? 1 : 0);
        int force = (int) Math.round(Math.clamp(strain, 0, 1) * (FORCES - 1));
        Vector3d a = new Vector3d();
        int in = heading(mid, end, 0);
        for (int i = 0; i < PARTS; i++) {
            double t = (i + 1) / (double) PARTS;
            Vector3d z = curve(mid, end, t);
            int out = heading(mid, end, t);
            if (fresh) b.turn[i] = new Quaternionf();
            Transformation shape = part(a, z, b.turn[i]);
            Component text = Component.text((char) (0xE000 + (row * FORCES + force) * PARTS + i), TextColor.color(in << 12 | out)).font(FONT);
            a = z;
            in = out;
            if (fresh) {
                b.d[i] = p.getWorld().spawn(hand, TextDisplay.class, d -> {
                    d.text(text);
                    d.setTextOpacity(MARK);
                    d.setBackgroundColor(Color.fromARGB(0));
                    d.setBrightness(new Display.Brightness(15, 15));
                    d.setTeleportDuration(2);
                    d.setInterpolationDuration(2);
                    d.setViewRange(2f);
                    d.setPersistent(false);
                    d.setTransformation(shape);
                });
                continue;
            }
            TextDisplay d = b.d[i];
            d.text(text);
            d.teleport(hand);
            d.setInterpolationDelay(0);
            d.setTransformation(shape);
        }
    }

    /** 手元（原点）から mid に引かれながら end へ向かう曲線。 */
    static Vector3d curve(Vector3d mid, Vector3d end, double t) {
        return new Vector3d(mid).mul(2 * t * (1 - t)).fma(t * t, end);
    }

    /** 曲線の t での向きを12bitに詰めたもの（八面体に広げて 6bit × 2）。隣り合う区切りは同じ値を使うので、継ぎ目が開かない。 */
    static int heading(Vector3d mid, Vector3d end, double t) {
        Vector3d v = new Vector3d(mid).mul(2 - 4 * t).fma(2 * t, end);
        double sum = Math.abs(v.x) + Math.abs(v.y) + Math.abs(v.z);
        if (sum < 1e-6) return 0;
        double x = v.x / sum, y = v.y / sum;
        if (v.z < 0) {
            double fold = (1 - Math.abs(y)) * (x < 0 ? -1 : 1);
            y = (1 - Math.abs(x)) * (y < 0 ? -1 : 1);
            x = fold;
        }
        return (int) Math.round((x + 1) * 31.5) << 6 | (int) Math.round((y + 1) * 31.5);
    }

    /** 文字の板の左端を a、右端を b に合わせる。高さはほぼ0で、太さはシェーダーが見る人の方へ広げる。turn は前の向き（ねじれないよう引き継ぐ）。 */
    private static Transformation part(Vector3d a, Vector3d b, Quaternionf turn) {
        Vector3f dir = new Vector3f((float) (b.x - a.x), (float) (b.y - a.y), (float) (b.z - a.z));
        float len = Math.max(0.001f, dir.length());
        if (dir.lengthSquared() > 1e-8f) new Quaternionf().rotationTo(turn.transform(new Vector3f(1, 0, 0)), dir).mul(turn, turn).normalize();
        float stretch = len / WIDTH;
        Vector3f at = new Vector3f((float) a.x, (float) a.y, (float) a.z).sub(turn.transform(new Vector3f(LEFT * stretch, 0, 0)));
        return new Transformation(at, new Quaternionf(turn), new Vector3f(stretch, 0.001f, 1), new Quaternionf());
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

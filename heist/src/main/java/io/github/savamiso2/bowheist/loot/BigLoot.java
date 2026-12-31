package io.github.savamiso2.bowheist.loot;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Transformation;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 抱えて運ぶ大物。直方体の剛体として、位置・速度・向き（四元数）・角速度を持つ。
 * 角・辺・面の点をブロックとの接触点にして、反発と摩擦の撃力で解く（1tickを4分割）。
 * 見た目はアイテムディスプレイ1体。毎tick位置と向きを補間つきで送る。
 */
public final class BigLoot {
    /** 重さの強さ。無重力の間だけ小さくなる（GRAVITY × 0.15）。 */
    public static final double GRAVITY = 0.045;
    public static double G = GRAVITY;          // ブロック/tick²
    private static final int SUB = 4;
    private static final double RESTITUTION = 0.28, FRICTION = 0.55;

    public final BigType type;
    public final int baseValue;
    /** 今の値段（REPO式。ぶつけたり撃たれたりで削れる）。 */
    public double cur;
    /** 頭: 倒れた人。頭が受けた矢の数。 */
    public java.util.UUID owner;
    public int headHits;
    /** 固定矢でこの tick まで止まる。 */
    public int pinnedUntil = -1;
    boolean pinned;
    /** 最後に掴んでいたチーム（搬入の行き先）。 */
    public io.github.savamiso2.bowheist.game.Side lastSide;
    /** 賞金首の宝（貼り紙が付き、壁ごしに光る）。 */
    private boolean wanted;
    private static final net.kyori.adventure.key.Key POSTER = net.kyori.adventure.key.Key.key("bowheist", "wanted");

    /** 賞金首にする。両チームのどこからでも見える。 */
    public void markWanted() {
        wanted = true;
        if (display != null && display.isValid()) {
            display.setGlowing(true);
            display.setGlowColorOverride(org.bukkit.Color.fromRGB(0xFFD75E));
        }
        if (label != null && label.isValid()) {
            label.setSeeThrough(true);
            label.setShadowed(false);
            label.setBackgroundColor(org.bukkit.Color.fromARGB(0, 0, 0, 0));
            label.setBrightness(new Display.Brightness(15, 15));
            label.setViewRange(4);
        }
        refresh();
    }

    /** 停電・宝の雨の間の光。賞金首と聖像は自分で光るので触らない。 */
    public void glow(boolean on) {
        if (wanted || type == BigType.IDOL || display == null || !display.isValid() || display.isGlowing() == on) return;
        display.setGlowColorOverride(org.bukkit.Color.fromRGB(0xFFC83C));
        display.setGlowing(on);
    }

    public void unmarkWanted() {
        wanted = false;
        if (display != null && display.isValid()) display.setGlowing(false);
        if (label != null && label.isValid()) label.setSeeThrough(false);
        refresh();
    }

    /** 倒れた人が自分で転がした頭（誰かがつかむと消える）。 */
    public boolean rolled;
    /** 頭が最後に暴れた tick と、抜けた後つかめるようになる tick。 */
    int thrashTick = -100;
    public int slipUntil = -100;
    /** 敵味方が同時に掴み始めた tick（綱引き）。 */
    public int tugSince = -1;
    public final World world;
    public final Vector3d pos = new Vector3d();      // 中心
    public final Vector3d vel = new Vector3d();      // ブロック/tick
    public final Vector3d ang = new Vector3d();      // ラジアン/tick（ワールド座標）
    public final Quaterniond rot = new Quaterniond();
    public final Vector3d half;
    public final double mass, invMass;
    private final Vector3d invInertia;               // ローカル座標の慣性の逆数
    private final List<Vector3d> samples = new ArrayList<>();

    /** 掴んでいる人ごとの、掴んだ点（ローカル）と腕の長さ。 */
    public final Map<UUID, Grab> grabbers = new LinkedHashMap<>();
    public UUID lastToucher;
    public int padTicks;
    int sleepTicks;
    boolean asleep;
    int lastDamageTick = -100;
    /** 出てすぐは床に落ち着くまで、ぶつかりで値段が削れない。 */
    int graceUntil = -1;
    /** 最後のサブステップで上向きの接触がいくつあったか。 */
    private int lastUp;
    /** このtickに外から加える力（掴み）。 */
    final Vector3d force = new Vector3d(), torque = new Vector3d();
    /** 引っぱられて段差に当たったとき、段を上がる速さ（0なら上がらない）。 */
    double climb;
    /** 持ち上がらない物を引きずる速さの上限（ブロック/tick）。0なら上限なし。 */
    double dragCap;
    /** 床とのこすれやすさの倍率。ぴんと引っぱられている間は小さくして、引っかかったままにしない。 */
    double grip = 1;
    /** 上がれる段差の高さ。 */
    private static final double LEDGE = 1.05;

    ItemDisplay display;
    TextDisplay label;
    int stage = -1;

    public static final class Grab {
        public final Vector3d local;
        public double dist;
        public int since;
        /** 離れすぎている時間（tick）。 */
        int far;

        Grab(Vector3d local, double dist, int since) {
            this.local = local;
            this.dist = dist;
            this.since = since;
        }
    }

    BigLoot(BigType type, int baseValue, Location at, java.util.UUID owner) {
        this.owner = owner;
        this.type = type;
        this.baseValue = baseValue;
        this.cur = baseValue;
        this.world = at.getWorld();
        this.half = new Vector3d(type.hx, type.hy, type.hz);
        this.pos.set(at.getX(), at.getY() + type.hy + 0.01, at.getZ());
        this.rot.rotationY(Math.toRadians(-at.getYaw()));
        this.mass = type.mass;
        this.invMass = 1 / mass;
        double a = half.x * 2, b = half.y * 2, c = half.z * 2;
        this.invInertia = type.sphere
                ? new Vector3d(1 / (0.4 * mass * type.hx * type.hx))
                : new Vector3d(12 / (mass * (b * b + c * c)), 12 / (mass * (a * a + c * c)), 12 / (mass * (a * a + b * b)));
        for (int x = -1; x <= 1; x++)
            for (int y = -1; y <= 1; y++)
                for (int z = -1; z <= 1; z++)
                    if (x != 0 || y != 0 || z != 0) samples.add(new Vector3d(x * half.x, y * half.y, z * half.z));
    }

    // ------------------------------------------------------------------ queries

    /** 値段の下限。ここまで削れると壊れる。 */
    public static final double FLOOR = 0.4;

    public int value() {
        return (int) Math.round(cur);
    }

    public boolean isHead() {
        return type == BigType.HEAD;
    }

    /** 値段の残り（0〜1、下限で0）。 */
    public double condition() {
        if (isHead()) return 1 - headHits / (double) type.hp;
        if (baseValue <= 0) return 1;
        return Math.max(0, (cur / baseValue - FLOOR) / (1 - FLOOR));
    }

    public int crackStage() {
        double f = condition();
        if (f >= 0.999) return 0;
        return f > 0.66 ? 1 : f > 0.33 ? 2 : 3;
    }

    /** 普通の矢1本ぶんの削れ（基本価値に対する割合）。 */
    public double hitFraction() {
        return (1 - FLOOR) / type.hp;
    }

    /** 生きている人がスニークで頭になっている。名札は出さず、矢は本人の体力に効く。 */
    public boolean live;

    /** 最後に水につかってからの tick。 */
    int dryTicks = 1000;

    boolean wet() {
        return dryTicks == 0;
    }

    /** 水に浮いているか。波で上下したり、水から跳ねたりした直後も含む。 */
    public boolean afloat() {
        return dryTicks < 12 && !grounded();
    }

    /** 床などに乗っているか。 */
    public boolean grounded() {
        return asleep || lastUp > 0;
    }

    /** 頭の持ち主のチーム（頭を出したときに決まる）。 */
    public io.github.savamiso2.bowheist.game.Side ownerSide;

    public io.github.savamiso2.bowheist.game.Side lastSideOfOwner() {
        return ownerSide;
    }

    public boolean pinned() {
        return pinned;
    }

    public boolean held() {
        return !grabbers.isEmpty();
    }

    public double radius() {
        return type.sphere ? half.x : half.length();
    }

    public Location location() {
        return new Location(world, pos.x, pos.y, pos.z);
    }

    public Vector3d toWorld(Vector3d local) {
        return rot.transform(new Vector3d(local)).add(pos);
    }

    public BoundingBox bounds() {
        double r = radius();
        return new BoundingBox(pos.x - r, pos.y - r, pos.z - r, pos.x + r, pos.y + r, pos.z + r);
    }

    /** 光線が当たる距離（当たらなければ -1）。hitLocal に当たった点（ローカル）を入れる。 */
    public double ray(Vector3d origin, Vector3d dir, double maxLen, Vector3d hitLocal) {
        if (type.sphere) {
            Vector3d oc = new Vector3d(origin).sub(pos);
            double bq = oc.dot(dir), cq = oc.lengthSquared() - half.x * half.x;
            double disc = bq * bq - cq;
            if (disc < 0) return -1;
            double t = -bq - Math.sqrt(disc);
            if (t < 0) t = 0;
            if (t > maxLen) return -1;
            if (hitLocal != null) hitLocal.set(new Quaterniond(rot).conjugate().transform(new Vector3d(oc).fma(t, dir)));
            return t;
        }
        Quaterniond inv = new Quaterniond(rot).conjugate();
        Vector3d o = inv.transform(new Vector3d(origin).sub(pos));
        Vector3d d = inv.transform(new Vector3d(dir));
        double tmin = 0, tmax = maxLen;
        double[] oo = {o.x, o.y, o.z}, dd = {d.x, d.y, d.z}, hh = {half.x, half.y, half.z};
        for (int i = 0; i < 3; i++) {
            if (Math.abs(dd[i]) < 1e-9) {
                if (Math.abs(oo[i]) > hh[i]) return -1;
            } else {
                double t1 = (-hh[i] - oo[i]) / dd[i], t2 = (hh[i] - oo[i]) / dd[i];
                if (t1 > t2) {
                    double t = t1;
                    t1 = t2;
                    t2 = t;
                }
                tmin = Math.max(tmin, t1);
                tmax = Math.min(tmax, t2);
                if (tmin > tmax) return -1;
            }
        }
        if (hitLocal != null) hitLocal.set(o).fma(tmin, d);
        return tmin;
    }

    // ------------------------------------------------------------------ dynamics

    Vector3d applyInvInertia(Vector3d worldVec) {
        Vector3d l = new Quaterniond(rot).conjugate().transform(new Vector3d(worldVec));
        l.mul(invInertia);
        return rot.transform(l);
    }

    /** 点 r（中心からの相対、ワールド）に撃力 J を加える。 */
    public void impulse(Vector3d j, Vector3d r) {
        vel.fma(invMass, j);
        ang.add(applyInvInertia(new Vector3d(r).cross(j)));
        wake();
    }

    public Vector3d pointVelocity(Vector3d r) {
        return new Vector3d(ang).cross(r).add(vel);
    }

    /** 生きていた頭が倒れた: 名札を出し、矢で壊せる頭になる。 */
    void deaden() {
        live = false;
        if (label != null && label.isValid()) label.setBackgroundColor(org.bukkit.Color.fromARGB(110, 20, 14, 20));
        refresh();
        wake();
    }

    public void wake() {
        asleep = false;
        sleepTicks = 0;
    }

    /** 近道の隙間に置く見えない壁。人は通れるが戦利品は通さない。 */
    static boolean lootWall(Block b) {
        return b.getType() == org.bukkit.Material.STRUCTURE_VOID;
    }

    private static boolean solid(Block b) {
        return lootWall(b) || !b.isPassable();
    }

    private static BoundingBox box(Block b) {
        return lootWall(b) ? BoundingBox.of(b) : b.getBoundingBox();
    }

    /** (x,y,z) をふくむ当たり判定の箱。階段だけは段の形どおりに見る。なければ null。 */
    private static BoundingBox boxAt(Block b, double x, double y, double z) {
        if (!org.bukkit.Tag.STAIRS.isTagged(b.getType())) {
            BoundingBox bb = box(b);
            return bb.contains(x, y, z) ? bb : null;
        }
        for (BoundingBox part : b.getCollisionShape().getBoundingBoxes()) {
            BoundingBox bb = part.shift(b.getX(), b.getY(), b.getZ());
            if (bb.contains(x, y, z)) return bb;
        }
        return null;
    }

    private boolean filled(double x, double y, double z) {
        Block b = world.getBlockAt((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
        return solid(b) && boxAt(b, x, y, z) != null;
    }

    /** 真上へ出るまでの高さ。上に階段などが重なっていれば、その上に出るまで数える。 */
    private double rise(Vector3d w, double up) {
        for (int i = 0; i < 3 && up < LEDGE; i++) {
            double y = w.y + up + 0.03;
            Block b = world.getBlockAt((int) Math.floor(w.x), (int) Math.floor(y), (int) Math.floor(w.z));
            BoundingBox bb = solid(b) && !lootWall(b) ? boxAt(b, w.x, y, w.z) : null;
            if (bb == null) break;
            up = bb.getMaxY() - w.y;
        }
        return up;
    }

    /** 一番低い所の高さ。 */
    private double bottom() {
        if (type.sphere) return pos.y - half.x;
        double low = Double.MAX_VALUE;
        for (Vector3d c : samples) low = Math.min(low, rot.transform(new Vector3d(c)).y);
        return pos.y + low;
    }

    /**
     * 横から当たっている所が、上がれる高さの段差か（見えない壁や、上がふさがった所は上がれない）。
     * 物の底から LEDGE まで。傾いて何段かにまたがっている時のために、当たった点から0.6までも上がれる。
     */
    private boolean ledge(double[] ct, double bottom) {
        double x = ct[0] - ct[3] * 0.06, z = ct[2] - ct[5] * 0.06;
        if (lootWall(world.getBlockAt((int) Math.floor(x), (int) Math.floor(ct[1]), (int) Math.floor(z)))) return false;
        double top = Math.min(Math.max(bottom + LEDGE, ct[1] + 0.6), bottom + 1.6); // 2ブロックの壁は上がれない
        for (double y = ct[1]; y <= top + 0.05; y += 0.1) {
            if (!filled(x, y, z)) return !filled(x, y + 0.4, z);
        }
        return false;
    }

    /** 床と壁の境目とみなす、めり込みの深さ。 */
    private static final double SEAM = 0.08;

    /** 床の高さまで上げてから、横へ少し動かすだけで外に出られるか（壁のすそにかかっているだけか）。 */
    private boolean seam(Vector3d w, double[][] faces, double up) {
        double y = w.y + up + 0.03;
        if (!filled(w.x, y, w.z)) return false;
        for (int i : new int[]{0, 1, 4, 5}) {
            double[] f = faces[i];
            if (f[0] < SEAM && !filled(w.x + f[1] * (f[0] + 0.03), y, w.z + f[3] * (f[0] + 0.03))) return true;
        }
        return false;
    }

    /** ブロックにめり込んでいたら深さを返し、normal に押し出す向きを入れる。 */
    private double penetration(Vector3d w, Vector3d normal) {
        Block b = world.getBlockAt((int) Math.floor(w.x), (int) Math.floor(w.y), (int) Math.floor(w.z));
        if (!solid(b)) return -1;
        BoundingBox bb = boxAt(b, w.x, w.y, w.z);
        if (bb == null) return -1;
        double[][] faces = {
                {w.x - bb.getMinX(), -1, 0, 0}, {bb.getMaxX() - w.x, 1, 0, 0},
                {w.y - bb.getMinY(), 0, -1, 0}, {bb.getMaxY() - w.y, 0, 1, 0},
                {w.z - bb.getMinZ(), 0, 0, -1}, {bb.getMaxZ() - w.z, 0, 0, 1}};
        double best = Double.MAX_VALUE;
        double[] pick = null;
        for (double[] f : faces) {
            if (f == faces[3]) {
                // 床に少し沈んだ角が、壁のすそにも少し入っている: 床から浮かせるだけ（壁の上まで持ち上げると、跳ね続ける）
                if (f[0] < SEAM && seam(w, faces, f[0])) {
                    normal.set(0, 1, 0);
                    return f[0];
                }
                f[0] = rise(w, f[0]);
            }
            // 押し出した先も固いブロックなら、その面からは出られない
            double ex = w.x + f[1] * (f[0] + 0.03), ey = w.y + f[2] * (f[0] + 0.03), ez = w.z + f[3] * (f[0] + 0.03);
            boolean blocked = filled(ex, ey, ez);
            double score = f[0] + (blocked ? 10 : 0);
            if (score < best) {
                best = score;
                pick = f;
            }
        }
        if (pick == null) return -1;
        normal.set(pick[1], pick[2], pick[3]);
        return pick[0];
    }

    /** 今ぶつかっている点: {点x,y,z, 法線x,y,z, めり込み}。 */
    private List<double[]> contacts() {
        List<double[]> out = new ArrayList<>();
        Vector3d n = new Vector3d();
        if (!type.sphere) {
            for (Vector3d c : samples) {
                Vector3d wp = rot.transform(new Vector3d(c)).add(pos);
                double depth = penetration(wp, n);
                if (depth >= 0) out.add(new double[]{wp.x, wp.y, wp.z, n.x, n.y, n.z, depth});
            }
            return out;
        }
        // 球: ブロックの形（階段・ハーフブロックも）の一番近い点で押し返すので、段差の角では斜めに押されて転がって越えられる
        double r = half.x;
        for (int x = (int) Math.floor(pos.x - r); x <= (int) Math.floor(pos.x + r); x++)
            for (int y = (int) Math.floor(pos.y - r); y <= (int) Math.floor(pos.y + r); y++)
                for (int z = (int) Math.floor(pos.z - r); z <= (int) Math.floor(pos.z + r); z++) {
                    Block b = world.getBlockAt(x, y, z);
                    if (!solid(b)) continue;
                    for (BoundingBox bb : lootWall(b) ? List.of(new BoundingBox(0, 0, 0, 1, 1, 1)) : b.getCollisionShape().getBoundingBoxes()) {
                        double cx = Math.max(x + bb.getMinX(), Math.min(pos.x, x + bb.getMaxX()));
                        double cy = Math.max(y + bb.getMinY(), Math.min(pos.y, y + bb.getMaxY()));
                        double cz = Math.max(z + bb.getMinZ(), Math.min(pos.z, z + bb.getMaxZ()));
                        n.set(pos.x - cx, pos.y - cy, pos.z - cz);
                        double d = n.length();
                        if (d >= r) continue;
                        if (d < 1e-6) n.set(0, 1, 0);
                        else n.div(d);
                        out.add(new double[]{cx, cy, cz, n.x, n.y, n.z, r - d});
                    }
                }
        return out;
    }

    private static boolean water(Block b) {
        return switch (b.getType()) {
            case WATER, SEAGRASS, TALL_SEAGRASS, KELP, KELP_PLANT, BUBBLE_COLUMN -> true;
            default -> b.getBlockData() instanceof org.bukkit.block.data.Waterlogged w && w.isWaterlogged();
        };
    }

    /** 1tick進める。戻り値はこのtickで一番強かったぶつかりの速さ。 */
    double step() {
        if (asleep && force.lengthSquared() == 0) return 0;
        if (pinned) {
            vel.zero();
            ang.zero();
            return 0;
        }
        // 水に落ちた物は沈まずに浮く（拾いに行けるように）
        int wet = 0;
        for (int i = -1; i <= 1; i++) {
            if (water(world.getBlockAt((int) Math.floor(pos.x), (int) Math.floor(pos.y + i * half.y), (int) Math.floor(pos.z)))) wet++;
        }
        dryTicks = wet > 0 ? 0 : Math.min(dryTicks + 1, 1000);
        if (wet > 0) {
            force.y += G * mass * 0.6 * wet;
            vel.mul(1 - 0.06 * wet);
            ang.mul(1 - 0.06 * wet);
        }
        double dt = 1.0 / SUB, impact = 0;
        double flat = Math.hypot(vel.x, vel.z);
        if (dragCap > 0 && lastUp > 0 && flat > dragCap) {
            vel.x *= dragCap / flat;
            vel.z *= dragCap / flat;
        }
        int contactsTotal = 0;
        Vector3d n = new Vector3d();
        for (int s = 0; s < SUB; s++) {
            vel.y -= G * dt;
            vel.fma(invMass * dt, force);
            ang.add(applyInvInertia(new Vector3d(torque)).mul(dt));
            pos.fma(dt, vel);
            double w = ang.length();
            if (w > 1e-9) {
                Quaterniond dq = new Quaterniond().fromAxisAngleRad(ang.x / w, ang.y / w, ang.z / w, w * dt);
                rot.premul(dq).normalize();
            }
            // 接触をまとめて解く: 先に全部の点と法線を固定し、法線の力を累積・クランプしながら数回くり返す。
            // （1点ずつ順に押し戻すと、底の9点ぶん重なって跳ね上がり、回転も余計に付いて眠れなかった）
            List<double[]> cts = contacts();
            int contacts = cts.size();
            int up = 0;
            if (contacts > 0) {
                Vector3d[] R = new Vector3d[contacts], N = new Vector3d[contacts];
                boolean[] smooth = new boolean[contacts]; // 上がっている段の側面はこすれない
                if (climb > 0) {
                    double low = bottom();
                    for (int c = 0; c < contacts; c++) {
                        double[] ct = cts.get(c);
                        if (Math.abs(ct[4]) > 0.8 || type.sphere && ct[4] < 0 || ct[3] * force.x + ct[5] * force.z > -1e-4) continue;
                        if (ledge(ct, low)) smooth[c] = true;
                    }
                    for (boolean on : smooth) if (on) vel.y = Math.max(vel.y, climb);
                }
                double[] K = new double[contacts], target = new double[contacts], jn = new double[contacts];
                for (int c = 0; c < contacts; c++) {
                    double[] ct = cts.get(c);
                    R[c] = new Vector3d(ct[0], ct[1], ct[2]).sub(pos);
                    N[c] = new Vector3d(ct[3], ct[4], ct[5]);
                    if (N[c].y > 0.5) up++;
                    Vector3d rn = new Vector3d(R[c]).cross(N[c]);
                    K[c] = invMass + N[c].dot(applyInvInertia(rn).cross(R[c]));
                    double vn = pointVelocity(R[c]).dot(N[c]);
                    if (vn < 0) impact = Math.max(impact, smooth[c] ? -vn * 0.5 : -vn); // 段を上がる時の当たりは軽くすむ
                    target[c] = -vn > 0.12 ? -vn * RESTITUTION : 0;
                }
                for (int it = 0; it < 8; it++) {
                    for (int c = 0; c < contacts; c++) {
                        Vector3d vp = pointVelocity(R[c]);
                        double vn = vp.dot(N[c]);
                        double nj = Math.max(0, jn[c] + (target[c] - vn) / K[c]);
                        double dj = nj - jn[c];
                        jn[c] = nj;
                        Vector3d jv = new Vector3d(N[c]).mul(dj);
                        // 摩擦（今の法線の力に比例した上限）
                        Vector3d vt = new Vector3d(vp).fma(-vn, N[c]);
                        double vtl = vt.length();
                        if (vtl > 1e-6 && !smooth[c]) {
                            Vector3d t = vt.div(vtl);
                            Vector3d rt = new Vector3d(R[c]).cross(t);
                            double kt = invMass + t.dot(applyInvInertia(rt).cross(R[c]));
                            double jt = Math.min(vtl / kt, FRICTION * grip * jn[c] / 8);
                            jv.fma(-jt, t);
                        }
                        vel.fma(invMass, jv);
                        ang.add(applyInvInertia(new Vector3d(R[c]).cross(jv)));
                    }
                }
                // めり込みの押し戻しは、全部の点を合わせて1回ぶんだけ
                Vector3d moved = new Vector3d();
                for (int c = 0; c < contacts; c++) {
                    double d = Math.min(cts.get(c)[6], 0.25) - 0.004 - moved.dot(N[c]);
                    if (d > 0) moved.fma(d * 0.5, N[c]);
                }
                pos.add(moved);
            }
            lastUp = up;
            if (contacts > 0) ang.mul(type.sphere ? 0.999 : 0.985); // 球はよく転がる
            contactsTotal += contacts;
        }
        ang.mul(held() ? 0.9 : type.sphere ? 0.999 : 0.995);
        vel.mul(0.995);
        if (pos.y < -20) pos.y = -20;
        boolean resting = type.sphere ? lastUp >= 1 : lastUp >= 3; // 傾いたまま固まらないよう、底が床に着いている時だけ眠る
        if (!held() && contactsTotal > 0 && resting && vel.length() < 0.012 && ang.length() < 0.02) {
            if (++sleepTicks > 10) {
                asleep = true;
                vel.zero();
                ang.zero();
            }
        } else sleepTicks = 0;
        return impact;
    }

    // ------------------------------------------------------------------ entities

    void spawn() {
        Location l = location();
        display = world.spawn(l, ItemDisplay.class, d -> {
            d.setItemStack(isHead() ? Items.head(owner) : Items.big(type, 0));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            d.setTransformation(transform());
            d.setTeleportDuration(2);
            d.setInterpolationDuration(2);
            d.setShadowRadius((float) Math.max(half.x, half.z));
            d.setShadowStrength(0.7f);
            d.setPersistent(false);
        });
        label = world.spawn(l.clone().add(0, radius() + 0.35, 0), TextDisplay.class, t -> {
            t.setBillboard(Display.Billboard.CENTER);
            t.setTeleportDuration(2);
            t.setShadowed(true);
            t.setBackgroundColor(org.bukkit.Color.fromARGB(live ? 0 : 110, 20, 14, 20));
            t.setPersistent(false);
        });
        refresh();
    }

    /** 頭の持ち主 p の画面に、自分の頭を出すかどうか。頭の上の文字は目の前に来るので、いつも出さない。 */
    public void showOwner(org.bukkit.plugin.Plugin plugin, org.bukkit.entity.Player p, boolean show) {
        if (display != null && p.canSee(display) != show) {
            if (show) p.showEntity(plugin, display);
            else p.hideEntity(plugin, display);
        }
        if (label != null && p.canSee(label)) p.hideEntity(plugin, label);
    }

    private Transformation transform() {
        Quaternionf q = new Quaternionf((float) rot.x, (float) rot.y, (float) rot.z, (float) rot.w);
        return new Transformation(new Vector3f(), q, new Vector3f(1f), new Quaternionf());
    }

    void refresh() {
        int st = crackStage();
        if (st != stage && display != null && display.isValid() && !isHead()) {
            display.setItemStack(Items.big(type, st));
            stage = st;
        }
        if (label != null && label.isValid()) {
            if (live) label.text(Component.empty());
            else if (isHead()) {
                String name = owner == null ? null : org.bukkit.Bukkit.getOfflinePlayer(owner).getName(); // テストとチュートリアルで出した頭は持ち主なし
                label.text(Component.text(name == null ? "" : name, NamedTextColor.WHITE));
            } else {
                double f = condition();
                Component price = Component.text("$" + value(), f > 0.66 ? Items.GOLD : f > 0.33 ? NamedTextColor.YELLOW : NamedTextColor.RED);
                label.text(!wanted ? price : Component.text().append(Component.text("\uE000", NamedTextColor.WHITE).font(POSTER)).append(Component.newline()).append(price).build());
            }
        }
    }

    /** 見た目を物理の位置・向きに合わせる。 */
    void sync() {
        if (display != null && display.isValid()) {
            display.teleport(location());
            display.setInterpolationDelay(0);
            display.setTransformation(transform());
        }
        if (label != null && label.isValid()) label.teleport(location().add(0, radius() + 0.35, 0));
    }

    /** 名札だけ消して、見た目を渡す（搬入の演出用）。 */
    ItemDisplay detach() {
        if (label != null) label.remove();
        return display;
    }

    void remove() {
        if (display != null) display.remove();
        if (label != null) label.remove();
    }

    public boolean owns(org.bukkit.entity.Entity e) {
        return e != null && (e.equals(display) || e.equals(label));
    }
}

package io.github.savamiso2.bowconquest.map;

import org.bukkit.block.BlockFace;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** マップの設計（サーバーに触らない純粋な計算。テストしやすいよう分けてある）。 */
public final class MapDesigner {
    private static final BlockFace[] CARDINAL = MapGenerator.CARDINAL;
    private final double radius;

    public MapDesigner(double radius) {
        this.radius = radius;
    }

    // ------------------------------------------------------------------ 設計

    Plan design(int hx, int hz, int pointCount, Random rnd, List<int[]> pointCells) {
        Plan p = new Plan(hx, hz);
        double R = radius;

        // 自陣（赤）。青は点対称で自動的にできる
        int bx0 = -hx + 1, bx1 = -hx + 11;
        for (int x = bx0; x <= bx1; x++) for (int z = -9; z <= 9; z++) { p.setH(x, z, 1, Plan.BASE); p.reserve(x, z); }
        for (int x = bx0; x <= bx1 + 1; x++) for (int z = -10; z <= 10; z++) p.reserve(x, z);
        for (int z = -9; z <= 9; z++) wallColumn(p, bx0, z, 2, 4, "cover");
        for (int x = bx0; x <= bx1; x++) { wallColumn(p, x, -9, 2, 4, "cover"); wallColumn(p, x, 9, 2, 4, "cover"); }
        int[][] gaps = {{-7, -5}, {-1, 1}, {5, 7}};
        for (int z = -9; z <= 9; z++) {
            boolean gap = false;
            for (int[] g : gaps) if (z >= g[0] && z <= g[1]) gap = true;
            if (!gap) wallColumn(p, bx1, z, 2, 3, "cover");
        }
        // 陣地の屋根（半分）：上から撃ち下ろされにくくする
        for (int x = bx0; x <= bx0 + 4; x++) for (int z = -9; z <= 9; z++) p.prop(x, 5, z, "roof", null);

        // 拠点の配置
        List<double[]> pts = new ArrayList<>();
        int L = hx * 2;
        if (pointCount >= 5) {
            double z1 = (rnd.nextDouble() * 0.5 - 0.25) * hz;
            double z2 = -Math.signum(z1 == 0 ? 1 : z1) * (0.2 + rnd.nextDouble() * 0.25) * hz;
            pts.add(new double[]{-0.34 * L, z1, 0});
            pts.add(new double[]{-0.17 * L, z2, 3});
            pts.add(new double[]{0, 0, 6});
            pts.add(new double[]{0.17 * L, -z2, 3});
            pts.add(new double[]{0.34 * L, -z1, 0});
        } else {
            double zA = (rnd.nextDouble() * 0.56 - 0.28) * hz;
            pts.add(new double[]{-0.27 * L, zA, 0});
            pts.add(new double[]{0, 0, 6});
            pts.add(new double[]{0.27 * L, -zA, 0});
        }
        for (double[] pt : pts) pointCells.add(new int[]{(int) Math.round(pt[0]), (int) Math.round(pt[1])});

        // 射線レーン：拠点どうしを結ぶ直線（背の高い物を置かない）
        for (int i = 0; i + 1 < pointCells.size(); i++) {
            int[] a = pointCells.get(i), b = pointCells.get(i + 1);
            int steps = (int) Math.ceil(Math.hypot(b[0] - a[0], b[1] - a[1]) * 2);
            for (int s = 0; s <= steps; s++) {
                double t = s / (double) steps;
                double x = a[0] + (b[0] - a[0]) * t, z = a[1] + (b[1] - a[1]) * t;
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) p.markLane((int) Math.round(x) + dx, (int) Math.round(z) + dz);
            }
        }

        // 中央の高台（真ん中の拠点）
        int rx = (int) Math.ceil(R) + 3 + rnd.nextInt(3);
        int rz = (int) Math.ceil(R) + 2 + rnd.nextInt(3);
        int H = 6;
        for (int x = -rx; x <= rx; x++) for (int z = -rz; z <= rz; z++) {
            int cx = Math.max(0, Math.abs(x) - (rx - 2)), cz = Math.max(0, Math.abs(z) - (rz - 2));
            if (cx * cx + cz * cz > 5) continue;
            p.setH(x, z, H, Plan.HIGH);
            p.reserve(x, z);
        }
        // 高台に登る道：西（赤側）からの坂、北か南からの坂、それに中段の張り出し
        int zw = rnd.nextInt(Math.max(1, rz * 2 - 5)) - (rz - 3);
        rampOut(p, -rx, zw, BlockFace.WEST, H, 0, 3);
        boolean north = rnd.nextBoolean();
        int xs = -rnd.nextInt(Math.max(1, rx - 3)) - 2;
        rampOut(p, xs, north ? -rz : rz, north ? BlockFace.NORTH : BlockFace.SOUTH, H, 0, 3);
        // 中段の張り出し（反対側）：地上→中段→高台
        int ledgeZ = north ? rz : -rz;
        BlockFace out = north ? BlockFace.SOUTH : BlockFace.NORTH;
        int dirZ = out == BlockFace.SOUTH ? 1 : -1;
        int lx0 = -rx + 1, lx1 = -2;
        for (int x = lx0; x <= lx1; x++) for (int k = 1; k <= 4; k++) { p.setH(x, ledgeZ + dirZ * k, 3, Plan.MID); p.reserve(x, ledgeZ + dirZ * k); }
        // 中段から高台へ（張り出しの中で2段）
        int sx = lx0 + 1 + rnd.nextInt(Math.max(1, lx1 - lx0 - 2));
        for (int w = 0; w < 2; w++) {
            p.ramp(sx + w, ledgeZ + dirZ, 5, out.getOppositeFace());
            p.ramp(sx + w, ledgeZ + dirZ * 2, 4, out.getOppositeFace());
        }
        // 中段から地上へ（張り出しの外側に2段）
        int gx = lx0 + rnd.nextInt(Math.max(1, lx1 - lx0 - 1));
        for (int w = 0; w < 2; w++) {
            p.ramp(gx + w, ledgeZ + dirZ * 5, 2, out.getOppositeFace());
            p.ramp(gx + w, ledgeZ + dirZ * 6, 1, out.getOppositeFace());
            p.reserve(gx + w, ledgeZ + dirZ * 5);
            p.reserve(gx + w, ledgeZ + dirZ * 6);
        }
        for (int x = lx0; x <= lx1; x++) if (x < gx || x > gx + 1) p.prop(x, 4, ledgeZ + dirZ * 4, "cover-low", null);
        // 高台の縁に低い遮蔽（坂の口は空ける）
        for (int x = -rx; x <= rx; x++) for (int z = -rz; z <= rz; z++) {
            if (p.kind(x, z) != Plan.HIGH || x > 0) continue;
            boolean edge = false;
            for (BlockFace f : CARDINAL) {
                int nx = x + f.getModX(), nz = z + f.getModZ();
                if (!p.in(nx, nz) || p.kind(nx, nz) != Plan.HIGH) edge = true;
                if (p.in(nx, nz) && p.kind(nx, nz) == Plan.RAMP) { edge = false; break; }
            }
            if (edge && rnd.nextInt(3) != 0 && Math.hypot(x, z) > R + 1.5) p.prop(x, H + 1, z, "cover-low", null);
        }

        // 拠点の床と縁
        for (int i = 0; i < pointCells.size(); i++) {
            int[] pc = pointCells.get(i);
            int ph = (int) pts.get(i)[2];
            if (pc[0] > 0) continue; // 青側はミラー
            if (ph == 3) midPlatformAround(p, pc[0], pc[1], R, rnd);
            for (int x = (int) -Math.ceil(R + 2); x <= Math.ceil(R + 2); x++) for (int z = (int) -Math.ceil(R + 2); z <= Math.ceil(R + 2); z++) {
                double d = Math.hypot(x, z);
                int ax = pc[0] + x, az = pc[1] + z;
                if (!p.in(ax, az)) continue;
                if (d <= R + 2.2) p.reserve(ax, az);
                if (d <= R + 0.6) {
                    if (p.kind(ax, az) != Plan.RAMP) p.setH(ax, az, ph, Plan.POINT);
                    if (d >= R - 0.5) p.markRing(ax, az);
                }
            }
        }

        // 狙撃塔（端の拠点の近く）
        int[] A = pointCells.getFirst();
        for (int tries = 0; tries < 20; tries++) {
            double ang = rnd.nextDouble() * Math.PI * 2;
            int tx = A[0] + (int) Math.round(Math.cos(ang) * (R + 6)), tz = A[1] + (int) Math.round(Math.sin(ang) * (R + 6));
            if (tx > -6 || !freeRect(p, tx - 2, tz - 2, tx + 2, tz + 2, 2) || p.lane(tx, tz)) continue;
            for (int x = tx - 1; x <= tx + 1; x++) for (int z = tz - 1; z <= tz + 1; z++) { p.setH(x, z, 5, Plan.HIGH); p.reserve(x, z); }
            BlockFace lf = CARDINAL[rnd.nextInt(4)];
            int lx = tx + lf.getModX() * 2, lz = tz + lf.getModZ() * 2;
            for (int y = 1; y <= 5; y++) p.prop(lx, y, lz, "ladder", lf);
            p.reserve(lx, lz);
            for (int x = tx - 1; x <= tx + 1; x++) for (int z = tz - 1; z <= tz + 1; z++) {
                boolean rim = Math.abs(x - tx) == 1 || Math.abs(z - tz) == 1;
                boolean ladderSide = (x - tx) == lf.getModX() && lf.getModX() != 0 || (z - tz) == lf.getModZ() && lf.getModZ() != 0;
                if (rim && !ladderSide) p.prop(x, 6, z, "cover-low", null);
            }
            break;
        }

        // 中段の台（2〜4個）
        int mids = 2 + rnd.nextInt(3);
        for (int i = 0, tries = 0; i < mids && tries < 80; tries++) {
            int w = 5 + rnd.nextInt(5), d = 4 + rnd.nextInt(4);
            int cx = -hx + 16 + rnd.nextInt(Math.max(1, hx - 22)), cz = -hz + 5 + rnd.nextInt(Math.max(1, hz * 2 - 10));
            int x0 = cx - w / 2, z0 = cz - d / 2, x1 = x0 + w - 1, z1 = z0 + d - 1;
            if (x1 > -4 || !freeRect(p, x0, z0, x1, z1, 3)) continue;
            if (laneOverlap(p, x0, z0, x1, z1)) continue;
            for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) { p.setH(x, z, 3, Plan.MID); p.reserve(x, z); }
            BlockFace rf = CARDINAL[rnd.nextInt(4)];
            boolean placed = rampFromRect(p, x0, z0, x1, z1, rf, 3, rnd);
            if (!placed) for (BlockFace f : CARDINAL) if (rampFromRect(p, x0, z0, x1, z1, f, 3, rnd)) { rf = f; placed = true; break; }
            // はしごでも登れる（坂と反対側）
            BlockFace lf = rf.getOppositeFace();
            int lx = lf.getModX() > 0 ? x1 + 1 : lf.getModX() < 0 ? x0 - 1 : (x0 + x1) / 2;
            int lz = lf.getModZ() > 0 ? z1 + 1 : lf.getModZ() < 0 ? z0 - 1 : (z0 + z1) / 2;
            if (p.inside(lx, lz, 2) && p.kind(lx, lz) == Plan.GROUND && p.h(lx, lz) == 0) {
                for (int y = 1; y <= 3; y++) p.prop(lx, y, lz, "ladder", lf);
                p.reserve(lx, lz);
            }
            // 縁の一部に低い遮蔽
            for (int x = x0; x <= x1; x++) {
                if (rnd.nextInt(3) == 0) continue;
                if (rf != BlockFace.NORTH && lf != BlockFace.NORTH) p.prop(x, 4, z0, "cover-low", null);
                if (rf != BlockFace.SOUTH && lf != BlockFace.SOUTH) p.prop(x, 4, z1, "cover-low", null);
            }
            i++;
        }

        // 小さな起伏
        int hills = 3 + rnd.nextInt(4);
        for (int i = 0; i < hills; i++) {
            int cx = -hx + 14 + rnd.nextInt(Math.max(1, hx - 16)), cz = -hz + 4 + rnd.nextInt(Math.max(1, hz * 2 - 8));
            double ra = 2.5 + rnd.nextDouble() * 3, rb = 2 + rnd.nextDouble() * 2.5;
            for (int x = (int) (cx - ra); x <= cx + ra; x++) for (int z = (int) (cz - rb); z <= cz + rb; z++) {
                if (x > -2 || !p.inside(x, z, 2) || p.reserved(x, z) || p.kind(x, z) != Plan.GROUND) continue;
                double e = Math.pow((x - cx) / ra, 2) + Math.pow((z - cz) / rb, 2);
                if (e <= 1) p.setH(x, z, 1, Plan.GROUND);
            }
        }

        // 建物（1〜2軒）
        int houses = 1 + rnd.nextInt(2);
        for (int i = 0, tries = 0; i < houses && tries < 60; tries++) {
            boolean alongX = rnd.nextBoolean();
            int w = alongX ? 7 : 5, d = alongX ? 5 : 7;
            int x0 = -hx + 14 + rnd.nextInt(Math.max(1, hx - 20)), z0 = -hz + 3 + rnd.nextInt(Math.max(1, hz * 2 - d - 5));
            int x1 = x0 + w - 1, z1 = z0 + d - 1;
            if (x1 > -3 || !freeRect(p, x0, z0, x1, z1, 2) || laneOverlap(p, x0 - 1, z0 - 1, x1 + 1, z1 + 1) || !flat(p, x0, z0, x1, z1)) continue;
            house(p, x0, z0, x1, z1, alongX, rnd);
            i++;
        }

        // 壁・柱・箱
        scatter(p, rnd, 7 + rnd.nextInt(6), "wall");
        scatter(p, rnd, 4 + rnd.nextInt(5), "pillar");
        scatter(p, rnd, 10 + rnd.nextInt(8), "crate");
        // 端の拠点のまわりに低い遮蔽を3つ
        for (int[] pc : pointCells) {
            if (pc[0] > 0) continue;
            for (int k = 0, tries = 0; k < 3 && tries < 30; tries++) {
                double ang = rnd.nextDouble() * Math.PI * 2, rr = R + 2.8 + rnd.nextDouble() * 1.5;
                int x = pc[0] + (int) Math.round(Math.cos(ang) * rr), z = pc[1] + (int) Math.round(Math.sin(ang) * rr);
                if (x > -2 || !p.inside(x, z, 2) || p.propH(x, z) > 0 || p.kind(x, z) == Plan.RAMP || p.ladder[x + p.hx][z + p.hz]) continue;
                if (p.reserved(x, z) && Math.hypot(x - pc[0], z - pc[1]) <= R + 2.2) continue;
                BlockFace f = CARDINAL[rnd.nextInt(4)];
                for (int s = 0; s < 2; s++) {
                    int ax = x + (f.getModZ() != 0 ? s : 0), az = z + (f.getModX() != 0 ? s : 0);
                    if (p.inside(ax, az, 2) && p.propH(ax, az) == 0) p.prop(ax, p.h(ax, az) + 1, az, "cover", null);
                }
                k++;
            }
        }
        return p;
    }

    private void wallColumn(Plan p, int x, int z, int fromY, int toY, String key) {
        for (int y = fromY; y <= toY; y++) p.prop(x, y, z, key, null);
    }

    /** 台の端 (edge) から外向き dir に坂を下ろす。width は坂の幅。 */
    private void rampOut(Plan p, int edgeX, int edgeZ, BlockFace dir, int topH, int bottomH, int width) {
        BlockFace up = dir.getOppositeFace();
        int sideX = dir.getModZ() != 0 ? 1 : 0, sideZ = dir.getModX() != 0 ? 1 : 0;
        for (int wv = -(width / 2); wv < width - width / 2; wv++) {
            for (int k = 1; k < topH - bottomH; k++) {
                int x = edgeX + dir.getModX() * k + sideX * wv, z = edgeZ + dir.getModZ() * k + sideZ * wv;
                if (!p.in(x, z)) continue;
                p.ramp(x, z, topH - k, up);
                p.reserve(x, z);
            }
            // 坂の下に1マス余白
            int x = edgeX + dir.getModX() * (topH - bottomH) + sideX * wv, z = edgeZ + dir.getModZ() * (topH - bottomH) + sideZ * wv;
            p.reserve(x, z);
        }
    }

    private boolean rampFromRect(Plan p, int x0, int z0, int x1, int z1, BlockFace f, int topH, Random rnd) {
        int len = topH; // 段数+余白
        int ex, ez;
        if (f == BlockFace.NORTH || f == BlockFace.SOUTH) {
            ex = x0 + rnd.nextInt(Math.max(1, x1 - x0 - 1));
            ez = f == BlockFace.NORTH ? z0 : z1;
        } else {
            ez = z0 + rnd.nextInt(Math.max(1, z1 - z0 - 1));
            ex = f == BlockFace.WEST ? x0 : x1;
        }
        for (int k = 1; k <= len; k++) for (int w = 0; w < 2; w++) {
            int x = ex + f.getModX() * k + (f.getModZ() != 0 ? w : 0), z = ez + f.getModZ() * k + (f.getModX() != 0 ? w : 0);
            if (!p.inside(x, z, 2) || x > -2 || p.reserved(x, z) || p.kind(x, z) != Plan.GROUND || p.h(x, z) != 0) return false;
        }
        for (int w = 0; w < 2; w++) {
            int sx = f.getModZ() != 0 ? w : 0, sz = f.getModX() != 0 ? w : 0;
            for (int k = 1; k < topH; k++) {
                int x = ex + f.getModX() * k + sx, z = ez + f.getModZ() * k + sz;
                p.ramp(x, z, topH - k, f.getOppositeFace());
                p.reserve(x, z);
            }
            p.reserve(ex + f.getModX() * topH + sx, ez + f.getModZ() * topH + sz);
        }
        return true;
    }

    /** 5拠点のときの B/D：中段の台の上の拠点。 */
    private void midPlatformAround(Plan p, int cx, int cz, double R, Random rnd) {
        int r = (int) Math.ceil(R + 2.5);
        for (int x = cx - r; x <= cx + r; x++) for (int z = cz - r; z <= cz + r; z++) {
            if (Math.hypot(x - cx, z - cz) > r + 0.3 || !p.inside(x, z, 2)) continue;
            p.setH(x, z, 3, Plan.MID);
            p.reserve(x, z);
        }
        BlockFace[] dirs = {BlockFace.WEST, rnd.nextBoolean() ? BlockFace.NORTH : BlockFace.SOUTH, BlockFace.EAST};
        for (BlockFace f : dirs) {
            int ex = cx + f.getModX() * r, ez = cz + f.getModZ() * r;
            if (ex + f.getModX() * 3 > -2) continue;
            rampOut(p, ex, ez, f, 3, 0, 3);
        }
    }

    private boolean freeRect(Plan p, int x0, int z0, int x1, int z1, int margin) {
        for (int x = x0 - margin; x <= x1 + margin; x++) for (int z = z0 - margin; z <= z1 + margin; z++) {
            if (!p.inside(x, z, 2) || p.reserved(x, z) || p.kind(x, z) != Plan.GROUND || p.propH(x, z) > 0) return false;
        }
        return true;
    }

    private boolean laneOverlap(Plan p, int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) if (p.in(x, z) && p.lane(x, z)) return true;
        return false;
    }

    private boolean flat(Plan p, int x0, int z0, int x1, int z1) {
        int h = p.h(x0, z0);
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) if (p.h(x, z) != h) return false;
        return true;
    }

    /** 窓とドアのある小屋。中のはしごで屋上に出られる。 */
    private void house(Plan p, int x0, int z0, int x1, int z1, boolean alongX, Random rnd) {
        int g = p.h(x0, z0);
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            p.reserve(x, z);
            boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
            boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
            if (edge) for (int y = g + 1; y <= g + 4; y++) p.prop(x, y, z, corner ? "building-frame" : "building-wall", null);
            p.prop(x, g + 5, z, "building-roof", null);
        }
        // ドア（短い辺の真ん中、2段）と窓（長い辺、目線の高さ）
        if (alongX) {
            int mz = (z0 + z1) / 2;
            for (int y = g + 1; y <= g + 2; y++) { p.clearProp(x0, y, mz); p.clearProp(x1, y, mz); }
            p.setPropH(x0, mz, 0);
            p.setPropH(x1, mz, 0);
            for (int x = x0 + 2; x <= x1 - 2; x += 2) { p.clearProp(x, g + 2, z0); p.clearProp(x, g + 2, z1); }
        } else {
            int mx = (x0 + x1) / 2;
            for (int y = g + 1; y <= g + 2; y++) { p.clearProp(mx, y, z0); p.clearProp(mx, y, z1); }
            p.setPropH(mx, z0, 0);
            p.setPropH(mx, z1, 0);
            for (int z = z0 + 2; z <= z1 - 2; z += 2) { p.clearProp(x0, g + 2, z); p.clearProp(x1, g + 2, z); }
        }
        // 中のはしご（屋根に穴）
        int lx = x0 + 1, lz = z0 + 1;
        BlockFace face = alongX ? BlockFace.SOUTH : BlockFace.EAST; // 壁を背にした向き
        for (int y = g + 1; y <= g + 5; y++) p.prop(lx, y, lz, "ladder", face);
        // 屋上の縁
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
            if (edge && rnd.nextInt(2) == 0) p.prop(x, g + 6, z, "cover-low", null);
        }
        // 屋根の穴の上の縁は外す
        p.clearProp(lx, g + 6, lz);
    }

    private void scatter(Plan p, Random rnd, int count, String type) {
        for (int i = 0, tries = 0; i < count && tries < count * 25; tries++) {
            int x = -p.hx + 13 + rnd.nextInt(Math.max(1, p.hx - 14)), z = -p.hz + 3 + rnd.nextInt(Math.max(1, p.hz * 2 - 5));
            if (x > -2) continue;
            switch (type) {
                case "wall" -> {
                    BlockFace f = CARDINAL[rnd.nextInt(4)];
                    int len = 3 + rnd.nextInt(4);
                    List<int[]> cells = new ArrayList<>();
                    for (int k = 0; k < len; k++) cells.add(new int[]{x + f.getModX() * k, z + f.getModZ() * k});
                    if (!cellsFree(p, cells, true)) continue;
                    for (int[] c : cells) { int g = p.h(c[0], c[1]); p.prop(c[0], g + 1, c[1], "cover", null); p.prop(c[0], g + 2, c[1], "cover", null); }
                }
                case "pillar" -> {
                    int s = rnd.nextBoolean() ? 1 : 2, hgt = 3 + rnd.nextInt(3);
                    List<int[]> cells = new ArrayList<>();
                    for (int a = 0; a < s; a++) for (int b = 0; b < s; b++) cells.add(new int[]{x + a, z + b});
                    if (!cellsFree(p, cells, true)) continue;
                    for (int[] c : cells) { int g = p.h(c[0], c[1]); for (int y = 1; y <= hgt; y++) p.prop(c[0], g + y, c[1], "pillar", null); }
                }
                default -> {
                    List<int[]> cells = new ArrayList<>();
                    cells.add(new int[]{x, z});
                    if (rnd.nextBoolean()) cells.add(new int[]{x + (rnd.nextBoolean() ? 1 : 0), z + 1});
                    if (!cellsFree(p, cells, false)) continue;
                    for (int[] c : cells) p.prop(c[0], p.h(c[0], c[1]) + 1, c[1], "cover", null);
                }
            }
            i++;
        }
    }

    private boolean cellsFree(Plan p, List<int[]> cells, boolean tall) {
        Integer g = null;
        for (int[] c : cells) {
            int x = c[0], z = c[1];
            if (x > -2 || !p.inside(x, z, 3) || p.reserved(x, z) || p.propH(x, z) > 0) return false;
            if (tall && p.lane(x, z)) return false;
            byte k = p.kind(x, z);
            if (k == Plan.RAMP || k == Plan.POINT || k == Plan.BASE || p.ladder[x + p.hx][z + p.hz]) return false;
            if (g == null) g = p.h(x, z);
            else if (g != p.h(x, z)) return false;
            // 周り1マスにはしご・坂があれば置かない（道をふさがない）
            for (BlockFace f : CARDINAL) {
                int nx = x + f.getModX(), nz = z + f.getModZ();
                if (p.in(nx, nz) && (p.kind(nx, nz) == Plan.RAMP || p.ladder[nx + p.hx][nz + p.hz])) return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ 通れるか確認

    boolean reachable(Plan p, List<int[]> targets) {
        int sx = p.sizeX, sz = p.sizeZ;
        boolean[][] seen = new boolean[sx][sz];
        ArrayDeque<int[]> q = new ArrayDeque<>();
        int startX = -p.hx + 5, startZ = 0;
        q.add(new int[]{startX, startZ});
        seen[startX + p.hx][startZ + p.hz] = true;
        while (!q.isEmpty()) {
            int[] c = q.poll();
            int x = c[0], z = c[1];
            int s = surface(p, x, z);
            boolean lad = p.ladder[x + p.hx][z + p.hz];
            for (BlockFace f : CARDINAL) {
                int nx = x + f.getModX(), nz = z + f.getModZ();
                if (!p.inside(nx, nz, 1) || seen[nx + p.hx][nz + p.hz]) continue;
                if (p.propH(nx, nz) >= 99) continue;
                int ns = surface(p, nx, nz);
                boolean nlad = p.ladder[nx + p.hx][nz + p.hz];
                boolean ok = ns - s <= 1 || ((lad || nlad) && ns - s <= 7);
                if (!ok) continue;
                seen[nx + p.hx][nz + p.hz] = true;
                q.add(new int[]{nx, nz});
            }
        }
        for (int[] t : targets) if (!seen[t[0] + p.hx][t[1] + p.hz]) return false;
        return seen[p.hx - 5 + p.hx][p.hz];
    }

    private int surface(Plan p, int x, int z) {
        int ph = p.propH(x, z);
        return p.h(x, z) + (ph > 0 && ph < 99 ? ph : 0);
    }

}

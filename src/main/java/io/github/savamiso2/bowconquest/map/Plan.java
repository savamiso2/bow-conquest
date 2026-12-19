package io.github.savamiso2.bowconquest.map;

import org.bukkit.block.BlockFace;

import java.util.HashMap;
import java.util.Map;

/**
 * マップの設計図（2Dの高さ＋その上の置き物）。書き込みは必ず原点について点対称にコピーされるので、
 * 赤側（x<0）を作れば青側は自動で同じ形になる。
 */
final class Plan {
    static final byte GROUND = 0, MID = 1, HIGH = 2, RAMP = 3, POINT = 4, BASE = 5;

    /** 置き物1個。key はパレット名、face は向き（階段・はしご）。 */
    record Place(String key, BlockFace face) {}

    final int hx, hz, sizeX, sizeZ;
    final int[][] h;
    final byte[][] kind;
    final BlockFace[][] rampFace;
    final boolean[][] reserved;   // 置き物を置かない
    final boolean[][] lane;       // 背の高い置き物を置かない（射線レーン）
    final boolean[][] ring;       // 拠点の縁
    final boolean[][] ladder;
    final int[][] propH;          // 地面より上に積んだ高さ（歩けるか判定用、99=壁）
    final Map<Long, Place> props = new HashMap<>();

    Plan(int hx, int hz) {
        this.hx = hx;
        this.hz = hz;
        sizeX = hx * 2 + 1;
        sizeZ = hz * 2 + 1;
        h = new int[sizeX][sizeZ];
        kind = new byte[sizeX][sizeZ];
        rampFace = new BlockFace[sizeX][sizeZ];
        reserved = new boolean[sizeX][sizeZ];
        lane = new boolean[sizeX][sizeZ];
        ring = new boolean[sizeX][sizeZ];
        ladder = new boolean[sizeX][sizeZ];
        propH = new int[sizeX][sizeZ];
    }

    boolean in(int x, int z) {
        return x >= -hx && x <= hx && z >= -hz && z <= hz;
    }

    /** 外周の壁から margin 以上内側か。 */
    boolean inside(int x, int z, int margin) {
        return x >= -hx + margin && x <= hx - margin && z >= -hz + margin && z <= hz - margin;
    }

    int h(int x, int z) { return h[x + hx][z + hz]; }
    byte kind(int x, int z) { return kind[x + hx][z + hz]; }
    boolean reserved(int x, int z) { return reserved[x + hx][z + hz]; }
    boolean lane(int x, int z) { return lane[x + hx][z + hz]; }
    int propH(int x, int z) { return propH[x + hx][z + hz]; }

    void setH(int x, int z, int v, byte k) {
        if (!in(x, z)) return;
        h[x + hx][z + hz] = v;
        kind[x + hx][z + hz] = k;
        rampFace[x + hx][z + hz] = null;
        h[-x + hx][-z + hz] = v;
        kind[-x + hx][-z + hz] = k;
        rampFace[-x + hx][-z + hz] = null;
    }

    void ramp(int x, int z, int v, BlockFace up) {
        if (!in(x, z)) return;
        h[x + hx][z + hz] = v;
        kind[x + hx][z + hz] = RAMP;
        rampFace[x + hx][z + hz] = up;
        h[-x + hx][-z + hz] = v;
        kind[-x + hx][-z + hz] = RAMP;
        rampFace[-x + hx][-z + hz] = up.getOppositeFace();
    }

    void reserve(int x, int z) {
        if (!in(x, z)) return;
        reserved[x + hx][z + hz] = true;
        reserved[-x + hx][-z + hz] = true;
    }

    void markLane(int x, int z) {
        if (!in(x, z)) return;
        lane[x + hx][z + hz] = true;
        lane[-x + hx][-z + hz] = true;
    }

    void markRing(int x, int z) {
        if (!in(x, z)) return;
        ring[x + hx][z + hz] = true;
        ring[-x + hx][-z + hz] = true;
    }

    /** y は地面からではなく base-y からの高さ。 */
    void prop(int x, int y, int z, String key, BlockFace face) {
        if (!in(x, z)) return;
        props.put(pack(x, y, z), new Place(key, face));
        props.put(pack(-x, y, -z), new Place(key, face == null ? null : face.getOppositeFace()));
        int above = y - h(x, z);
        // 足元+1段は段差、+2段は壁、+3段より上は頭上（屋根など）なので通れる
        int ph = "ladder".equals(key) || above >= 3 || above <= 0 ? 0 : above == 2 ? 99 : 1;
        if ("ladder".equals(key)) {
            ladder[x + hx][z + hz] = true;
            ladder[-x + hx][-z + hz] = true;
        }
        propH[x + hx][z + hz] = Math.max(propH[x + hx][z + hz], ph);
        propH[-x + hx][-z + hz] = Math.max(propH[-x + hx][-z + hz], ph);
    }

    /** 窓・ドア用：置き物を消す（歩ける高さの計算は呼び出し側で直す）。 */
    void clearProp(int x, int y, int z) {
        props.remove(pack(x, y, z));
        props.remove(pack(-x, y, -z));
    }

    void setPropH(int x, int z, int v) {
        if (!in(x, z)) return;
        propH[x + hx][z + hz] = v;
        propH[-x + hx][-z + hz] = v;
    }

    static long pack(int x, int y, int z) {
        return ((long) (x & 0x3FFFFF) << 42) | ((long) (y & 0xFFFFF) << 22) | (z & 0x3FFFFF);
    }

    static int ux(long p) { return (int) (p >> 42) << 10 >> 10; }
    static int uy(long p) { return (int) ((p >> 22) & 0xFFFFF) << 12 >> 12; }
    static int uz(long p) { return (int) (p & 0x3FFFFF) << 10 >> 10; }
}

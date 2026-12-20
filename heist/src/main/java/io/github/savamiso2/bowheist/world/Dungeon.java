package io.github.savamiso2.bowheist.world;

import io.github.savamiso2.bowheist.game.Side;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.type.Lantern;
import org.bukkit.block.data.type.Stairs;
import org.bukkit.util.BoundingBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 点対称の部屋グリッド（7列×3段、1部屋 12×12、天井高8）を組み立てる。
 * 部屋ごとに形を選ぶ: 平ら / 片側の高台 / 中二階の回廊 / くぼみ / 吹き抜けの橋。高台や回廊の下はくぐれる。
 * 左端の真ん中が赤の出発部屋、右端の真ん中が青。1・2階は各チームの角2部屋が出口、3階は中央の部屋だけが出口。
 * 半分を作ると同時に点対称の位置にも同じブロックを置くので、両チームの条件は同じになる。
 */
public final class Dungeon {
    public static final int COLS = 7, ROWS = 3, CELL = 13, Y = 64, HEIGHT = 8, DEPTH = 4;
    public static final int W = COLS * CELL + 1, D = ROWS * CELL + 1;
    public static final int FLOOR_GAP = 120;
    /** 高台・回廊の床の高さ（Y からの段数）。扉（3段）の上を通るので下をくぐれる。 */
    private static final int DECK = 4;

    public enum RoomType { FLAT, PLATFORM, MEZZANINE, PIT, BRIDGE }

    private record Palette(Material floor, Material floor2, Material wall, Material wall2, Material trim,
                           Material deck, Material stairs, Material rail, Material cover) {}

    private static final Palette[] PALETTES = {
            new Palette(Material.STONE_BRICKS, Material.MOSSY_STONE_BRICKS, Material.STONE_BRICKS, Material.CRACKED_STONE_BRICKS,
                    Material.SPRUCE_PLANKS, Material.SPRUCE_PLANKS, Material.SPRUCE_STAIRS, Material.SPRUCE_FENCE, Material.STRIPPED_SPRUCE_LOG),
            new Palette(Material.DEEPSLATE_TILES, Material.POLISHED_DEEPSLATE, Material.DEEPSLATE_BRICKS, Material.CRACKED_DEEPSLATE_BRICKS,
                    Material.DARK_OAK_PLANKS, Material.DARK_OAK_PLANKS, Material.DEEPSLATE_BRICK_STAIRS, Material.DEEPSLATE_BRICK_WALL, Material.POLISHED_DEEPSLATE),
            new Palette(Material.POLISHED_BLACKSTONE_BRICKS, Material.GILDED_BLACKSTONE, Material.POLISHED_BLACKSTONE_BRICKS, Material.CRACKED_POLISHED_BLACKSTONE_BRICKS,
                    Material.CRIMSON_PLANKS, Material.CRIMSON_PLANKS, Material.POLISHED_BLACKSTONE_BRICK_STAIRS, Material.POLISHED_BLACKSTONE_BRICK_WALL, Material.CHISELED_POLISHED_BLACKSTONE),
    };

    private final World world;
    private final Random rnd;
    private Floor f;
    private Palette p;

    public Dungeon(World world, long seed) {
        this.world = world;
        this.rnd = new Random(seed);
    }

    public Floor build(int index) {
        placed.clear();
        int ox = 0, oz = index * FLOOR_GAP;
        f = new Floor(index, world, ox, oz);
        p = PALETTES[Math.min(index, PALETTES.length - 1)];

        fill(ox - 1, Y - DEPTH - 1, oz - 1, ox + W, Y + HEIGHT + 1, oz + D, Material.AIR);
        for (int x = 0; x < W; x++) {
            for (int z = 0; z < D; z++) {
                set(ox + x, Y, oz + z, (x * 7 + z * 3) % 5 == 0 ? p.floor2 : p.floor);
                set(ox + x, Y + HEIGHT, oz + z, p.wall);
                set(ox + x, Y - DEPTH - 1, oz + z, Material.BEDROCK);
                boolean wallX = x % CELL == 0, wallZ = z % CELL == 0;
                if (wallX || wallZ) {
                    for (int y = -DEPTH; y < HEIGHT; y++) {
                        Material m = y == 1 && (wallX && wallZ) ? p.trim : ((x + z + y) % 7 == 0 ? p.wall2 : p.wall);
                        set(ox + x, Y + y, oz + z, m);
                    }
                }
            }
        }

        // 扉: 真ん中の段の横はすべて、上下の段への縦はすべて。上下の段の横は対称に7割ほど
        for (int c = 0; c < COLS - 1; c++) {
            for (int r = 0; r < ROWS; r++) {
                int mc = COLS - 2 - c, mr = ROWS - 1 - r;
                boolean primary = c * 10 + r <= mc * 10 + mr;
                if (!primary) continue;
                if (r == 1 || rnd.nextDouble() < 0.7) {
                    door(ox + (c + 1) * CELL, oz + r * CELL + 6, true);
                    door(ox + (mc + 1) * CELL, oz + mr * CELL + 6, true);
                }
            }
        }
        for (int c = 0; c < COLS; c++) {
            for (int r = 0; r < ROWS - 1; r++) door(ox + c * CELL + 6, oz + (r + 1) * CELL, false);
        }

        // 部屋の形。半分（＋中央）を決めて、置くときに点対称へ写す
        for (int c = 0; c < COLS; c++) {
            for (int r = 0; r < ROWS; r++) {
                boolean primary = c < 3 || (c == 3 && r <= 1);
                if (!primary) continue;
                boolean special = ((c == 0) && (r == 1)) || (index < 2 && c == 0) || (index == 2 && c == 3 && r == 1);
                RoomType t = special ? RoomType.FLAT : pick(c, r);
                room(c, r, t);
            }
        }

        // 出発部屋と出口
        for (Side s : Side.values()) {
            int c = s == Side.RED ? 0 : COLS - 1;
            Location sp = new Location(world, ox + c * CELL + 6.5, Y + 1, oz + CELL + 6.5);
            sp.setYaw(s == Side.RED ? -90 : 90);
            f.spawn.put(s, sp);
            int gx = s == Side.RED ? ox + CELL : ox + (COLS - 1) * CELL;
            f.gates.add(new BoundingBox(gx, Y + 1, oz + CELL + 5, gx + 1, Y + 4, oz + CELL + 8));
            int cx = ox + c * CELL + 5;
            f.gates.add(new BoundingBox(cx, Y + 1, oz + CELL, cx + 3, Y + 4, oz + CELL + 1));
            f.gates.add(new BoundingBox(cx, Y + 1, oz + 2 * CELL, cx + 3, Y + 4, oz + 2 * CELL + 1));
            Material wool = s == Side.RED ? Material.RED_WOOL : Material.BLUE_WOOL;
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) set(sp.getBlockX() + dx, Y, sp.getBlockZ() + dz, wool);
        }
        if (index < 2) {
            // 赤の角2部屋に出口、青はその点対称の位置
            for (int r : new int[]{0, 2}) {
                int x0 = ox + 5, z0 = oz + r * CELL + 5;
                exit(Side.RED, x0, z0, 3);
                exit(Side.BLUE, ox + (W - 1) - (x0 + 2 - ox), oz + (D - 1) - (z0 + 2 - oz), 3);
            }
        } else {
            exit(null, ox + 3 * CELL + 5, oz + CELL + 5, 4); // 中央の部屋のちょうど真ん中（4×4）
        }

        // 大物の置き場所（立てる面ならどの高さでも）
        for (int c = 0; c < COLS; c++) {
            for (int r = 0; r < ROWS; r++) {
                if ((c == 0 || c == COLS - 1) && r == 1) continue;
                if (!(c < 3 || (c == 3 && r <= 1))) continue;
                Floor.Zone z = c <= 1 ? Floor.Zone.OWN : c == 2 ? Floor.Zone.MIDDLE : Floor.Zone.CENTER;
                for (int i = 0; i < 4; i++) {
                    int x = ox + c * CELL + 2 + rnd.nextInt(9), zz = oz + r * CELL + 2 + rnd.nextInt(9);
                    if (c == 3 && r == 1 && x > ox + c * CELL + 6) continue; // 中央は半分だけ（相方が反対側）
                    Integer y = stand(x, zz);
                    if (y == null) continue;
                    f.spots.add(new Floor.Spot(new Location(world, x + 0.5, y, zz + 0.5), z, c, r, false));
                }
            }
        }
        return f;
    }

    private RoomType pick(int c, int r) {
        double x = rnd.nextDouble();
        // 中央は自分自身と点対称になるので、回廊（手すりが階段の出口をふさぐ）は使わない
        if (c == 3 && r == 1) return x < 0.4 ? RoomType.PIT : x < 0.7 ? RoomType.BRIDGE : RoomType.PLATFORM;
        if (x < 0.22) return RoomType.FLAT;
        if (x < 0.47) return RoomType.PLATFORM;
        if (x < 0.67) return RoomType.MEZZANINE;
        if (x < 0.85) return RoomType.PIT;
        return RoomType.BRIDGE;
    }

    // ------------------------------------------------------------------ rooms

    /** 部屋の中の座標。u は壁からの奥行き、v は壁沿い（どちらも 0〜11）。 */
    private int[] at(int bx, int bz, BlockFace side, int u, int v) {
        return switch (side) {
            case WEST -> new int[]{bx + 1 + u, bz + 1 + v};
            case EAST -> new int[]{bx + 12 - u, bz + 12 - v};
            case NORTH -> new int[]{bx + 12 - v, bz + 1 + u};
            default -> new int[]{bx + 1 + v, bz + 12 - u};
        };
    }

    /** v が減る向き（階段の上り方向）。 */
    private BlockFace minusV(BlockFace side) {
        return switch (side) {
            case WEST -> BlockFace.NORTH;
            case EAST -> BlockFace.SOUTH;
            case NORTH -> BlockFace.EAST;
            default -> BlockFace.WEST;
        };
    }

    private void room(int c, int r, RoomType t) {
        int bx = f.ox + c * CELL, bz = f.oz + r * CELL;
        lights(bx, bz);
        BlockFace[] sides = {BlockFace.WEST, BlockFace.EAST, BlockFace.NORTH, BlockFace.SOUTH};
        BlockFace side = sides[rnd.nextInt(4)];
        switch (t) {
            case FLAT -> cover(bx, bz, 2 + rnd.nextInt(3));
            case PLATFORM -> {
                platform(bx, bz, side, 4);
                cover(bx, bz, 1 + rnd.nextInt(2));
            }
            case MEZZANINE -> mezzanine(bx, bz, side);
            case PIT -> pit(bx, bz, side, false);
            case BRIDGE -> pit(bx, bz, side, true);
        }
        boolean isSpawnOrExit = (c == 0 && r == 1) || (f.index < 2 && c == 0) || (f.index == 2 && c == 3 && r == 1);
        if (!isSpawnOrExit) caches(bx, bz, c, r, 1 + rnd.nextInt(2));
    }

    /** 壁際の高台（下はくぐれる）。端に階段、縁に手すり。 */
    private void platform(int bx, int bz, BlockFace side, int depth) {
        for (int u = 0; u < depth; u++) {
            for (int v = 0; v < 12; v++) {
                int[] q = at(bx, bz, side, u, v);
                put(q[0], Y + DECK, q[1], p.deck.createBlockData());
            }
        }
        // 柱
        for (int v : new int[]{2, 9}) {
            int[] q = at(bx, bz, side, depth - 1, v);
            for (int y = 1; y < DECK; y++) put(q[0], Y + y, q[1], p.cover.createBlockData());
        }
        // 縁の手すり（階段の上り口は空ける）
        for (int v = 0; v < 7; v++) {
            int[] q = at(bx, bz, side, depth - 1, v);
            put(q[0], Y + DECK + 1, q[1], p.rail.createBlockData());
        }
        // 階段: 高台のすぐ外を、v=11 → v=8 へ上る
        stairsRun(bx, bz, side, depth, 11, DECK);
    }

    /** 階段を v0 から v が減る向きに n 段。下は埋める。 */
    private void stairsRun(int bx, int bz, BlockFace side, int u, int v0, int n) {
        BlockFace up = minusV(side);
        for (int i = 0; i < n; i++) {
            int[] q = at(bx, bz, side, u, v0 - i);
            Stairs st = (Stairs) p.stairs.createBlockData();
            st.setFacing(up);
            put(q[0], Y + 1 + i, q[1], st);
            for (int y = 1; y < 1 + i; y++) put(q[0], Y + y, q[1], p.wall.createBlockData());
            for (int y = 2 + i; y <= Math.min(DECK, 1 + i + 3); y++) put(q[0], Y + y, q[1], Material.AIR.createBlockData());
        }
    }

    /** 3方の壁沿いに幅2の回廊。真ん中は吹き抜け。 */
    private void mezzanine(int bx, int bz, BlockFace side) {
        for (int u = 0; u < 12; u++) {
            for (int v = 0; v < 12; v++) {
                boolean ring = u < 2 || v < 2 || v > 9;
                if (!ring) continue;
                int[] q = at(bx, bz, side, u, v);
                put(q[0], Y + DECK, q[1], p.deck.createBlockData());
            }
        }
        // 内側の縁に手すり、角に柱
        for (int u = 2; u < 12; u++) {
            for (int v : new int[]{1, 10}) {
                int[] q = at(bx, bz, side, u, v);
                if (v == 10 && u >= 6 && u <= 7) continue; // 階段の上り口
                put(q[0], Y + DECK + 1, q[1], p.rail.createBlockData());
            }
        }
        for (int v = 2; v < 10; v++) {
            int[] q = at(bx, bz, side, 1, v);
            put(q[0], Y + DECK + 1, q[1], p.rail.createBlockData());
        }
        for (int[] uv : new int[][]{{1, 1}, {1, 10}, {11, 1}}) {
            int[] q = at(bx, bz, side, uv[0], uv[1]);
            for (int y = 1; y < DECK; y++) put(q[0], Y + y, q[1], p.cover.createBlockData());
        }
        // 階段: 奥の右側 u=11 から回廊へ
        BlockFace up = side;
        for (int i = 0; i < DECK; i++) {
            int[] q = at(bx, bz, side, 6 + (DECK - 1 - i), 9);
            Stairs st = (Stairs) p.stairs.createBlockData();
            st.setFacing(up);
            put(q[0], Y + 1 + i, q[1], st);
            for (int y = 1; y < 1 + i; y++) put(q[0], Y + y, q[1], p.wall.createBlockData());
        }
        cover(bx, bz, 1);
    }

    /** 真ん中が深さ3のくぼみ。bridge なら部屋全体を掘って、縁の足場と真ん中に橋を残す。 */
    private void pit(int bx, int bz, BlockFace side, boolean bridge) {
        int lo = bridge ? 2 : 3, hi = bridge ? 9 : 8, depth = 3;
        for (int u = lo - 1; u <= hi + 1; u++) {
            for (int v = lo - 1; v <= hi + 1; v++) {
                int[] q = at(bx, bz, side, u, v);
                boolean inside = u >= lo && u <= hi && v >= lo && v <= hi;
                boolean bridgeBand = bridge && v >= 5 && v <= 6;
                for (int y = -depth; y <= 0; y++) {
                    if (inside && !bridgeBand) {
                        put(q[0], Y + y, q[1], (y == -depth ? p.floor2 : Material.AIR).createBlockData());
                    } else if (y < 0) {
                        put(q[0], Y + y, q[1], p.wall.createBlockData());
                    }
                }
                if (bridgeBand && inside) {
                    put(q[0], Y, q[1], p.deck.createBlockData());
                    for (int y = -depth; y < 0; y++) put(q[0], Y + y, q[1], Material.AIR.createBlockData());
                }
            }
        }
        // 降りる階段（くぼみの角、縁から底まで）
        for (int i = 0; i < depth; i++) {
            int[] q = at(bx, bz, side, lo, lo + i);
            Stairs st = (Stairs) p.stairs.createBlockData();
            st.setFacing(minusV(side));
            put(q[0], Y - i, q[1], st);
            for (int y = -depth + 1; y < -i; y++) put(q[0], Y + y, q[1], p.wall.createBlockData());
        }
        // くぼみの底に遮蔽物
        int[] c = at(bx, bz, side, (lo + hi) / 2, bridge ? 3 : (lo + hi) / 2);
        put(c[0], Y - depth + 1, c[1], p.cover.createBlockData());
    }

    private void cover(int bx, int bz, int n) {
        for (int i = 0; i < n; i++) {
            int kind = rnd.nextInt(3);
            int x = bx + 3 + rnd.nextInt(7), z = bz + 3 + rnd.nextInt(7);
            if (Math.abs(x - (bx + 6)) <= 1 && Math.abs(z - (bz + 6)) <= 1) continue;
            if (!air(x, Y + 1, z) || !full(x, Y, z)) continue;
            switch (kind) {
                case 0 -> {
                    for (int y = 1; y < DECK; y++) {
                        if (!air(x, Y + y, z)) break;
                        put(x, Y + y, z, p.wall2.createBlockData());
                    }
                }
                case 1 -> {
                    boolean along = rnd.nextBoolean();
                    for (int d = 0; d < 3; d++) {
                        int xx = along ? x + d : x, zz = along ? z : z + d;
                        if (!air(xx, Y + 1, zz)) continue;
                        put(xx, Y + 1, zz, p.wall.createBlockData());
                        put(xx, Y + 2, zz, p.trim.createBlockData());
                    }
                }
                default -> {
                    put(x, Y + 1, z, Material.HAY_BLOCK.createBlockData());
                    if (rnd.nextBoolean()) put(x, Y + 2, z, Material.HAY_BLOCK.createBlockData());
                }
            }
        }
    }

    /** あされる箱を壁際に置く（扉の前は避ける）。上の階があればそこにも。 */
    private void caches(int bx, int bz, int c, int r, int n) {
        Floor.Zone zone = c <= 1 ? Floor.Zone.OWN : c == 2 ? Floor.Zone.MIDDLE : Floor.Zone.CENTER;
        for (int i = 0, tries = 0; i < n && tries < 30; tries++) {
            BlockFace side = new BlockFace[]{BlockFace.WEST, BlockFace.EAST, BlockFace.NORTH, BlockFace.SOUTH}[rnd.nextInt(4)];
            int v = rnd.nextInt(12);
            if (v >= 3 && v <= 8) continue; // 扉の前
            int[] q = at(bx, bz, side, 0, v);
            Integer y = stand(q[0], q[1]);
            if (y == null) continue;
            if (c == 3 && r == 1 && q[0] > bx + 6) continue;
            Material m = rnd.nextBoolean() ? Material.CHEST : Material.BARREL;
            BlockData data = m.createBlockData();
            if (data instanceof Directional d) d.setFacing(side.getOppositeFace());
            if (m == Material.BARREL && data instanceof Directional d) d.setFacing(BlockFace.UP);
            put(q[0], y, q[1], data);
            Location a = new Location(world, q[0], y, q[1]);
            Location b = new Location(world, f.ox + (W - 1) - (q[0] - f.ox), y, f.oz + (D - 1) - (q[1] - f.oz));
            f.caches.add(new Floor.Cache(a, b, zone));
            i++;
        }
    }

    private void lights(int bx, int bz) {
        Lantern lantern = (Lantern) Material.LANTERN.createBlockData();
        lantern.setHanging(true);
        put(bx + 6, Y + HEIGHT - 1, bz + 6, lantern);
        put(bx + 3, Y + HEIGHT, bz + 3, Material.SHROOMLIGHT.createBlockData());
        put(bx + 9, Y + HEIGHT, bz + 9, Material.SHROOMLIGHT.createBlockData());
        put(bx + 3, Y + HEIGHT, bz + 9, Material.SHROOMLIGHT.createBlockData());
        put(bx + 9, Y + HEIGHT, bz + 3, Material.SHROOMLIGHT.createBlockData());
    }

    /** その柱で立てる高さ（足元の y）を下から探して、どれか1つを返す。 */
    private Integer stand(int x, int z) {
        List<Integer> ys = new ArrayList<>();
        for (int y = Y - DEPTH + 1; y < Y + HEIGHT - 1; y++) {
            boolean below = full(x, y - 1, z);
            boolean free = air(x, y, z) && air(x, y + 1, z);
            boolean level = y == Y + 1 || y == Y + DECK + 1 || y == Y - 2; // 床・高台・くぼみの底（遮蔽物の上は除く）
            if (below && free && level) ys.add(y);
        }
        return ys.isEmpty() ? null : ys.get(rnd.nextInt(ys.size()));
    }

    private void door(int x, int z, boolean wallAlongZ) {
        for (int d = -1; d <= 1; d++) {
            for (int y = 1; y <= 3; y++) {
                if (wallAlongZ) set(x, Y + y, z + d, Material.AIR);
                else set(x + d, Y + y, z, Material.AIR);
            }
        }
    }

    private void exit(Side side, int x0, int z0, int size) {
        for (int x = -1; x <= size; x++) for (int z = -1; z <= size; z++) for (int y = 1; y < DECK; y++) set(x0 + x, Y + y, z0 + z, Material.AIR);
        for (int x = 0; x < size; x++) for (int z = 0; z < size; z++) set(x0 + x, Y, z0 + z, Material.GRAY_CONCRETE);
        BoundingBox pad = new BoundingBox(x0, Y + 1, z0, x0 + size, Y + 3, z0 + size);
        f.exits.add(new Floor.Exit(side, pad, new Location(world, x0 + size / 2.0, Y + 1, z0 + size / 2.0)));
    }

    /** 出口が開いたら床の色を変える。 */
    public static void paintExit(Floor.Exit e, boolean open) {
        Material m = !open ? Material.GRAY_CONCRETE
                : e.side() == null ? Material.GOLD_BLOCK
                : e.side() == Side.RED ? Material.RED_CONCRETE : Material.BLUE_CONCRETE;
        World w = e.center().getWorld();
        for (int x = (int) e.pad().getMinX(); x < e.pad().getMaxX(); x++)
            for (int z = (int) e.pad().getMinZ(); z < e.pad().getMaxZ(); z++) w.getBlockAt(x, Y, z).setType(m, false);
    }

    public static void gates(Floor f, boolean closed) {
        for (BoundingBox b : f.gates) {
            for (int x = (int) b.getMinX(); x < b.getMaxX(); x++)
                for (int y = (int) b.getMinY(); y < b.getMaxY(); y++)
                    for (int z = (int) b.getMinZ(); z < b.getMaxZ(); z++)
                        f.world.getBlockAt(x, y, z).setType(closed ? Material.BARRIER : Material.AIR, false);
        }
    }

    /** 置いたブロックの控え（ワールドを読み返さずに形を判断するため）。 */
    private final java.util.Map<Long, Material> placed = new java.util.HashMap<>();

    private static long key(int x, int y, int z) {
        return ((long) x & 0x3FFFFFL) << 42 | ((long) z & 0x3FFFFFL) << 20 | ((long) y & 0xFFFFFL);
    }

    private Material type(int x, int y, int z) {
        return placed.getOrDefault(key(x, y, z), Material.AIR);
    }

    private boolean air(int x, int y, int z) {
        return type(x, y, z) == Material.AIR;
    }

    /** 上に乗れる普通の四角いブロック（階段・柵・箱などは除く）。 */
    private boolean full(int x, int y, int z) {
        Material m = type(x, y, z);
        if (m == Material.AIR || m == Material.LANTERN || m == Material.CHEST || m == Material.BARREL) return false;
        String n = m.name();
        return !(n.endsWith("_STAIRS") || n.endsWith("_FENCE") || n.endsWith("_WALL") || n.endsWith("_SLAB"));
    }

    /** 点対称の位置にも同じブロックを置く。 */
    private void put(int x, int y, int z, BlockData data) {
        world.getBlockAt(x, y, z).setBlockData(data, false);
        placed.put(key(x, y, z), data.getMaterial());
        int mx = f.ox + (W - 1) - (x - f.ox), mz = f.oz + (D - 1) - (z - f.oz);
        BlockData m = data.clone();
        if (m instanceof Directional d && d.getFacing().isCartesian() && d.getFacing().getModY() == 0) d.setFacing(d.getFacing().getOppositeFace());
        world.getBlockAt(mx, y, mz).setBlockData(m, false);
        placed.put(key(mx, y, mz), m.getMaterial());
    }

    private void set(int x, int y, int z, Material m) {
        world.getBlockAt(x, y, z).setType(m, false);
        if (m == Material.AIR) placed.remove(key(x, y, z));
        else placed.put(key(x, y, z), m);
    }

    private void fill(int x0, int y0, int z0, int x1, int y1, int z1, Material m) {
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) set(x, y, z, m);
    }

    /** 点対称の位置。 */
    public static Location mirror(Floor f, Location l) {
        double mx = f.ox + W - (l.getX() - f.ox), mz = f.oz + D - (l.getZ() - f.oz);
        Location m = l.clone();
        m.setX(mx);
        m.setZ(mz);
        return m;
    }
}

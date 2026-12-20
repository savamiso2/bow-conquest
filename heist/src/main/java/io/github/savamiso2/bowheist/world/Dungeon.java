package io.github.savamiso2.bowheist.world;

import io.github.savamiso2.bowheist.game.Side;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Lantern;
import org.bukkit.util.BoundingBox;

import java.util.Random;

/**
 * 点対称の部屋グリッド（7列×3段、1部屋 12×12、天井高5）を組み立てる。
 * 左端の真ん中が赤の出発部屋、右端の真ん中が青。1・2階は各チームの角2部屋が出口、3階は中央の部屋だけが出口。
 */
public final class Dungeon {
    public static final int COLS = 7, ROWS = 3, CELL = 13, Y = 64, HEIGHT = 6;
    public static final int W = COLS * CELL + 1, D = ROWS * CELL + 1;
    public static final int FLOOR_GAP = 120;

    private record Palette(Material floor, Material floor2, Material wall, Material wall2, Material trim, Material cover) {}

    private static final Palette[] PALETTES = {
            new Palette(Material.STONE_BRICKS, Material.MOSSY_STONE_BRICKS, Material.STONE_BRICKS, Material.CRACKED_STONE_BRICKS, Material.SPRUCE_PLANKS, Material.BARREL),
            new Palette(Material.DEEPSLATE_TILES, Material.POLISHED_DEEPSLATE, Material.DEEPSLATE_BRICKS, Material.CRACKED_DEEPSLATE_BRICKS, Material.DARK_OAK_PLANKS, Material.CHISELED_DEEPSLATE),
            new Palette(Material.POLISHED_BLACKSTONE_BRICKS, Material.GILDED_BLACKSTONE, Material.POLISHED_BLACKSTONE_BRICKS, Material.CRACKED_POLISHED_BLACKSTONE_BRICKS, Material.CRIMSON_PLANKS, Material.CHISELED_POLISHED_BLACKSTONE),
    };

    private final World world;
    private final Random rnd;

    public Dungeon(World world, long seed) {
        this.world = world;
        this.rnd = new Random(seed);
    }

    public Floor build(int index) {
        int ox = 0, oz = index * FLOOR_GAP;
        Floor f = new Floor(index, world, ox, oz);
        Palette p = PALETTES[Math.min(index, PALETTES.length - 1)];

        // 外枠ごと空気で掃除してから床・天井・壁
        fill(ox - 1, Y - 1, oz - 1, ox + W, Y + HEIGHT + 1, oz + D, Material.AIR);
        for (int x = 0; x < W; x++) {
            for (int z = 0; z < D; z++) {
                set(ox + x, Y, oz + z, (x * 7 + z * 3) % 5 == 0 ? p.floor2 : p.floor);
                set(ox + x, Y + HEIGHT, oz + z, p.wall);
                set(ox + x, Y - 1, oz + z, Material.BEDROCK);
                boolean wallX = x % CELL == 0, wallZ = z % CELL == 0;
                if (wallX || wallZ) {
                    for (int y = 1; y < HEIGHT; y++) {
                        Material m = y == 1 && (wallX && wallZ) ? p.trim : ((x + z + y) % 7 == 0 ? p.wall2 : p.wall);
                        set(ox + x, Y + y, oz + z, m);
                    }
                }
            }
        }

        // 扉: 真ん中の段の横はすべて、上下の段への縦はすべて開ける。上下の段の横は対称に7割ほど
        for (int c = 0; c < COLS - 1; c++) {
            for (int r = 0; r < ROWS; r++) {
                boolean open = r == 1 || mirroredChance(c, r, 0.7);
                if (open) door(ox + (c + 1) * CELL, oz + r * CELL + 6, true);
            }
        }
        for (int c = 0; c < COLS; c++) {
            for (int r = 0; r < ROWS - 1; r++) door(ox + c * CELL + 6, oz + (r + 1) * CELL, false);
        }

        // 部屋の中身（遮蔽物と明かり）。半分を作って点対称に写す
        for (int c = 0; c < COLS; c++) {
            for (int r = 0; r < ROWS; r++) {
                boolean primary = c < 3 || (c == 3 && r == 0);
                boolean center = c == 3 && r == 1;
                if (!primary && !center) continue;
                decorate(f, p, c, r, center);
            }
        }

        // 出発部屋と出口
        Side[] sides = {Side.RED, Side.BLUE};
        for (Side s : sides) {
            int c = s == Side.RED ? 0 : COLS - 1;
            Location sp = new Location(world, ox + c * CELL + 6.5, Y + 1, oz + CELL + 6.5);
            sp.setYaw(s == Side.RED ? -90 : 90);
            f.spawn.put(s, sp);
            clearCell(ox, oz, c, 1);
            int gx = s == Side.RED ? ox + CELL : ox + (COLS - 1) * CELL;
            f.gates.add(new BoundingBox(gx, Y + 1, oz + CELL + 5, gx + 1, Y + 4, oz + CELL + 8));
            int cx = ox + c * CELL + 5;
            f.gates.add(new BoundingBox(cx, Y + 1, oz + CELL, cx + 3, Y + 4, oz + CELL + 1));
            f.gates.add(new BoundingBox(cx, Y + 1, oz + 2 * CELL, cx + 3, Y + 4, oz + 2 * CELL + 1));
            banner(sp, s);
        }
        if (index < 2) {
            exit(f, Side.RED, 0, 0);
            exit(f, Side.RED, 0, 2);
            exit(f, Side.BLUE, COLS - 1, 0);
            exit(f, Side.BLUE, COLS - 1, 2);
        } else {
            exit(f, null, 3, 1);
        }

        // 宝と敵の置き場所（ゾーン付き）。半分だけ作って、使う側で対称に置く
        for (int c = 0; c < COLS; c++) {
            for (int r = 0; r < ROWS; r++) {
                if ((c == 0 || c == COLS - 1) && r == 1) continue;
                if (!(c < 3 || (c == 3 && r == 0) || (c == 3 && r == 1))) continue;
                Floor.Zone z = c <= 1 ? Floor.Zone.OWN : c == 2 ? Floor.Zone.MIDDLE : Floor.Zone.CENTER;
                for (int i = 0; i < 4; i++) {
                    int x = ox + c * CELL + 2 + rnd.nextInt(9), zz = oz + r * CELL + 2 + rnd.nextInt(9);
                    if (world.getBlockAt(x, Y + 1, zz).getType().isSolid()) continue;
                    if (c == 3 && r == 1 && x > ox + c * CELL + 6) continue; // 中央は半分だけ
                    f.spots.add(new Floor.Spot(new Location(world, x + 0.5, Y + 1, zz + 0.5), z, c, r, false));
                }
            }
        }
        return f;
    }

    // ------------------------------------------------------------------ helpers

    private boolean mirroredChance(int c, int r, double p) {
        // (c,r) の扉と (COLS-2-c, ROWS-1-r) の扉は同じ結果に
        long key = Math.min(c * 10L + r, (COLS - 2 - c) * 10L + (ROWS - 1 - r));
        return new Random(key * 31 + rnd.hashCode() % 7).nextDouble() < p;
    }

    private void door(int x, int z, boolean wallAlongZ) {
        for (int d = -1; d <= 1; d++) {
            for (int y = 1; y <= 3; y++) {
                if (wallAlongZ) set(x, Y + y, z + d, Material.AIR);
                else set(x + d, Y + y, z, Material.AIR);
            }
        }
    }

    private void decorate(Floor f, Palette p, int c, int r, boolean center) {
        int bx = f.ox + c * CELL, bz = f.oz + r * CELL;
        // 天井の明かり
        Lantern lantern = (Lantern) Material.LANTERN.createBlockData();
        lantern.setHanging(true);
        setMirror(f, bx + 6, Y + HEIGHT - 1, bz + 6, lantern);
        setMirror(f, bx + 3, Y + HEIGHT, bz + 3, Material.SHROOMLIGHT.createBlockData());
        setMirror(f, bx + 9, Y + HEIGHT, bz + 9, Material.SHROOMLIGHT.createBlockData());
        if ((c == 0 || c == COLS - 1) && r == 1) return;
        int n = 2 + rnd.nextInt(3);
        for (int i = 0; i < n; i++) {
            int kind = rnd.nextInt(3);
            int x = bx + 2 + rnd.nextInt(9), z = bz + 2 + rnd.nextInt(9);
            if (Math.abs(x - (bx + 6)) <= 1 && Math.abs(z - (bz + 6)) <= 1) continue;
            if (center && x > bx + 6) continue;
            switch (kind) {
                case 0 -> { // 柱
                    for (int y = 1; y < HEIGHT; y++) setMirror(f, x, Y + y, z, p.wall2.createBlockData());
                }
                case 1 -> { // 低い壁
                    boolean along = rnd.nextBoolean();
                    for (int d = 0; d < 3; d++) {
                        int xx = along ? x + d : x, zz = along ? z : z + d;
                        if (xx >= bx + CELL - 1 || zz >= bz + CELL - 1) continue;
                        for (int y = 1; y <= 2; y++) setMirror(f, xx, Y + y, zz, (y == 2 ? p.trim : p.wall).createBlockData());
                    }
                }
                default -> { // 樽・箱
                    setMirror(f, x, Y + 1, z, p.cover.createBlockData());
                    if (rnd.nextBoolean()) setMirror(f, x, Y + 2, z, p.cover.createBlockData());
                }
            }
        }
    }

    private void clearCell(int ox, int oz, int c, int r) {
        for (int x = 1; x < CELL; x++)
            for (int z = 1; z < CELL; z++)
                for (int y = 1; y < HEIGHT - 1; y++) set(ox + c * CELL + x, Y + y, oz + r * CELL + z, Material.AIR);
    }

    private void exit(Floor f, Side side, int c, int r) {
        clearCell(f.ox, f.oz, c, r);
        int x0 = f.ox + c * CELL + 5, z0 = f.oz + r * CELL + 5;
        for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) set(x0 + x, Y, z0 + z, Material.GRAY_CONCRETE);
        BoundingBox pad = new BoundingBox(x0, Y + 1, z0, x0 + 3, Y + 3, z0 + 3);
        f.exits.add(new Floor.Exit(side, pad, new Location(world, x0 + 1.5, Y + 1, z0 + 1.5)));
    }

    /** 出口が開いたら床の色を変える。 */
    public static void paintExit(Floor.Exit e, boolean open) {
        Material m = !open ? Material.GRAY_CONCRETE
                : e.side() == null ? Material.GOLD_BLOCK
                : e.side() == Side.RED ? Material.RED_CONCRETE : Material.BLUE_CONCRETE;
        World w = e.center().getWorld();
        int x0 = (int) e.pad().getMinX(), z0 = (int) e.pad().getMinZ();
        for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) w.getBlockAt(x0 + x, Y, z0 + z).setType(m, false);
    }

    public static void gates(Floor f, boolean closed) {
        for (BoundingBox b : f.gates) {
            for (int x = (int) b.getMinX(); x < b.getMaxX(); x++)
                for (int y = (int) b.getMinY(); y < b.getMaxY(); y++)
                    for (int z = (int) b.getMinZ(); z < b.getMaxZ(); z++)
                        f.world.getBlockAt(x, y, z).setType(closed ? Material.BARRIER : Material.AIR, false);
        }
    }

    private void banner(Location sp, Side s) {
        Material wool = s == Side.RED ? Material.RED_WOOL : Material.BLUE_WOOL;
        int x = sp.getBlockX(), z = sp.getBlockZ();
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) set(x + dx, Y, z + dz, wool);
    }

    private void setMirror(Floor f, int x, int y, int z, BlockData data) {
        world.getBlockAt(x, y, z).setBlockData(data, false);
        int mx = f.ox + (W - 1) - (x - f.ox), mz = f.oz + (D - 1) - (z - f.oz);
        world.getBlockAt(mx, y, mz).setBlockData(data, false);
    }

    private void set(int x, int y, int z, Material m) {
        world.getBlockAt(x, y, z).setType(m, false);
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

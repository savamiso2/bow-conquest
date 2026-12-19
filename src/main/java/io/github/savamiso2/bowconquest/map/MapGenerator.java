package io.github.savamiso2.bowconquest.map;

import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.Settings;
import io.github.savamiso2.bowconquest.game.Team;
import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.type.Slab;
import org.bukkit.util.BoundingBox;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;

/**
 * 拠点占領戦マップの自動生成。
 * <ul>
 *   <li>点対称（赤は -X、青は +X）で有利不利なし</li>
 *   <li>拠点は A・B・C（17人以上は A〜E）。真ん中は高台で一番の取り合い</li>
 *   <li>高さは最低3段（地上・中段・高台）、高台への道は複数</li>
 *   <li>拠点どうしを結ぶ遠距離レーン＋拠点まわりの遮蔽・建物で近距離</li>
 *   <li>生成後に「自陣から全拠点と敵陣まで歩いて行けるか」を確かめ、ダメならシードを変えて作り直す</li>
 * </ul>
 */
public final class MapGenerator {
    private final BowConquestPlugin plugin;
    private BoundingBox lastBounds;
    private boolean busy;

    static final BlockFace[] CARDINAL = {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST};

    public MapGenerator(BowConquestPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean busy() {
        return busy;
    }

    // ================================================================== 世界

    public World world() {
        Settings c = plugin.settings();
        World w = Bukkit.getWorld(c.worldName);
        if (w != null) return w;
        w = new WorldCreator(c.worldName).generator(new VoidGenerator()).generateStructures(false).createWorld();
        if (w == null) return null;
        setupWorld(w);
        return w;
    }

    private void setupWorld(World w) {
        w.setDifficulty(Difficulty.NORMAL);
        w.setTime(6000);
        w.setStorm(false);
        w.setThundering(false);
        w.setClearWeatherDuration(Integer.MAX_VALUE / 2);
        w.setAutoSave(false);
        w.setGameRule(GameRules.ADVANCE_TIME, false);
        w.setGameRule(GameRules.ADVANCE_WEATHER, false);
        w.setGameRule(GameRules.SPAWN_MOBS, false);
        w.setGameRule(GameRules.SPAWN_MONSTERS, false);
        w.setGameRule(GameRules.NATURAL_HEALTH_REGENERATION, false);
        w.setGameRule(GameRules.SHOW_ADVANCEMENT_MESSAGES, false);
        w.setGameRule(GameRules.SHOW_DEATH_MESSAGES, false);
        w.setGameRule(GameRules.KEEP_INVENTORY, true);
        w.setGameRule(GameRules.IMMEDIATE_RESPAWN, true);
        w.setGameRule(GameRules.FALL_DAMAGE, true);
        w.setGameRule(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER, 0);
        w.setGameRule(GameRules.MOB_GRIEFING, false);
        w.setGameRule(GameRules.LOCATOR_BAR, false);
    }

    // ================================================================== 生成

    public void generate(String sizeName, int pointCount, long seed, Consumer<Arena> done) {
        if (busy) {
            done.accept(null);
            return;
        }
        World w = world();
        if (w == null) {
            done.accept(null);
            return;
        }
        Settings c = plugin.settings();
        Settings.MapSize size = c.size(sizeName);
        MapDesigner designer = new MapDesigner(c.captureRadius);
        Plan plan = null;
        long used = seed;
        List<int[]> pointCells = new ArrayList<>();
        for (int attempt = 0; attempt < 12; attempt++) {
            used = seed + attempt * 7919L;
            pointCells.clear();
            Plan p = designer.design(size.length() / 2, size.width() / 2, pointCount, new Random(used), pointCells);
            if (designer.reachable(p, pointCells)) { plan = p; break; }
            plugin.getLogger().info("マップ " + used + " は通れない場所があったので作り直します");
        }
        if (plan == null) {
            done.accept(null);
            return;
        }
        busy = true;
        Plan fp = plan;
        long fs = used;
        List<Job> jobs = new ArrayList<>();
        int baseY = c.baseY;
        if (lastBounds != null) jobs.add(new ClearJob(w, lastBounds));
        BoundingBox bounds = new BoundingBox(-fp.hx - 1, baseY - 5, -fp.hz - 1, fp.hx + 2, baseY + 28, fp.hz + 2);
        jobs.add(new ClearJob(w, bounds));
        jobs.add(new BuildJob(w, fp, baseY, c));
        lastBounds = bounds;
        runJobs(jobs, () -> {
            busy = false;
            done.accept(toArena(w, fp, fs, sizeName, pointCount, pointCells, baseY, bounds));
        });
    }

    private Arena toArena(World w, Plan p, long seed, String sizeName, int pointCount, List<int[]> pointCells, int baseY, BoundingBox bounds) {
        Arena a = new Arena(w, seed, sizeName, pointCount, bounds);
        String names = "ABCDE";
        for (int i = 0; i < pointCells.size(); i++) {
            int[] pc = pointCells.get(i);
            Location center = new Location(w, pc[0] + 0.5, baseY + p.h(pc[0], pc[1]) + 1, pc[1] + 0.5);
            List<Block> ring = new ArrayList<>();
            for (int x = -p.hx; x <= p.hx; x++) for (int z = -p.hz; z <= p.hz; z++) {
                if (!p.ring[x + p.hx][z + p.hz]) continue;
                double d = Math.hypot(x - pc[0], z - pc[1]);
                if (d > plugin.settings().captureRadius + 2) continue;
                ring.add(w.getBlockAt(x, baseY + p.h(x, z), z));
            }
            a.points.add(new Arena.PointSpec(String.valueOf(names.charAt(i)), center, ring));
        }
        int sx = -p.hx + 5;
        Location red = new Location(w, sx + 0.5, baseY + p.h(sx, 0) + 1, 0.5, -90, 0);
        Location blue = new Location(w, -sx + 0.5, baseY + p.h(-sx, 0) + 1, 0.5, 90, 0);
        a.spawns.put(Team.RED, red);
        a.spawns.put(Team.BLUE, blue);
        a.baseZones.put(Team.RED, new BoundingBox(-p.hx - 1, baseY - 6, -11, -p.hx + 12, baseY + 30, 12));
        a.baseZones.put(Team.BLUE, new BoundingBox(p.hx - 11, baseY - 6, -11, p.hx + 2, baseY + 30, 12));
        a.spectatorSpot = new Location(w, 0.5, baseY + 24, -p.hz + 2, 0, 45);
        w.setSpawnLocation(red);
        return a;
    }

    // ------------------------------------------------------------------ ブロックを置く

    private interface Job {
        /** budget 個まで進める。終わったら true。 */
        boolean step(int budget);
    }

    private static final class ClearJob implements Job {
        final World w;
        final int x0, y0, z0, x1, y1, z1;
        int x, y, z;

        ClearJob(World w, BoundingBox b) {
            this.w = w;
            x0 = (int) Math.floor(b.getMinX());
            y0 = (int) Math.floor(b.getMinY());
            z0 = (int) Math.floor(b.getMinZ());
            x1 = (int) Math.ceil(b.getMaxX());
            y1 = (int) Math.ceil(b.getMaxY());
            z1 = (int) Math.ceil(b.getMaxZ());
            x = x0;
            y = y0;
            z = z0;
        }

        @Override
        public boolean step(int budget) {
            int n = 0;
            while (n < budget) {
                if (x > x1) return true;
                Block b = w.getBlockAt(x, y, z);
                if (!b.getType().isAir()) { b.setType(Material.AIR, false); n += 4; } else n++;
                if (++y > y1) { y = y0; if (++z > z1) { z = z0; x++; } }
            }
            return false;
        }
    }

    private final class BuildJob implements Job {
        final World w;
        final Plan p;
        final int baseY;
        final Settings c;
        final List<long[]> list = new ArrayList<>();
        final List<BlockData> data = new ArrayList<>();
        int i;

        BuildJob(World w, Plan p, int baseY, Settings c) {
            this.w = w;
            this.p = p;
            this.baseY = baseY;
            this.c = c;
            compile();
        }

        void add(int x, int y, int z, BlockData d) {
            list.add(new long[]{x, y, z});
            data.add(d);
        }

        BlockData pal(String key, Material fb) {
            return c.block(key, fb);
        }

        BlockData faced(String key, Material fb, BlockFace f) {
            BlockData d = pal(key, fb);
            if (f != null && d instanceof Directional dir && dir.getFaces().contains(f)) dir.setFacing(f);
            return d;
        }

        void compile() {
            BlockData foundation = pal("foundation", Material.STONE), cliff = pal("cliff", Material.STONE_BRICKS);
            BlockData groundTop = pal("ground-top", Material.GRASS_BLOCK), midTop = pal("mid-top", Material.SMOOTH_STONE),
                    highTop = pal("high-top", Material.POLISHED_ANDESITE), pointFloor = pal("point-floor", Material.SMOOTH_QUARTZ),
                    ring = pal("point-neutral", Material.WHITE_CONCRETE), border = pal("border", Material.DEEPSLATE_TILES);
            for (int x = -p.hx; x <= p.hx; x++) for (int z = -p.hz; z <= p.hz; z++) {
                int h = p.h(x, z);
                byte k = p.kind(x, z);
                boolean rampCell = k == Plan.RAMP;
                int top = baseY + h;
                for (int y = baseY - 3; y < top; y++) add(x, y, z, y >= baseY && exposed(x, z, y - baseY) ? cliff : foundation);
                BlockData t;
                if (rampCell) t = faced("ramp", Material.STONE_BRICK_STAIRS, p.rampFace[x + p.hx][z + p.hz]);
                else if (p.ring[x + p.hx][z + p.hz]) t = ring;
                else t = switch (k) {
                    case Plan.POINT -> pointFloor;
                    case Plan.MID -> midTop;
                    case Plan.HIGH -> highTop;
                    case Plan.BASE -> x < 0 ? pal("base-red", Material.RED_TERRACOTTA) : pal("base-blue", Material.BLUE_TERRACOTTA);
                    default -> h > 0 ? groundTop : groundTop;
                };
                add(x, top, z, t);
            }
            for (Map.Entry<Long, Plan.Place> e : p.props.entrySet()) {
                long pk = e.getKey();
                int x = Plan.ux(pk), y = Plan.uy(pk), z = Plan.uz(pk);
                Plan.Place pl = e.getValue();
                BlockData d = switch (pl.key()) {
                    case "ladder" -> faced("ladder", Material.LADDER, pl.face());
                    case "roof" -> slab("building-roof");
                    case "building-roof" -> slab("building-roof");
                    case "cover-low" -> pal("cover-low", Material.MOSSY_COBBLESTONE_WALL);
                    case "pillar" -> pal("pillar", Material.DEEPSLATE_BRICKS);
                    case "building-wall" -> pal("building-wall", Material.OAK_PLANKS);
                    case "building-frame" -> pal("building-frame", Material.STRIPPED_OAK_LOG);
                    default -> pal("cover", Material.MOSSY_COBBLESTONE);
                };
                add(x, baseY + y, z, d);
            }
            // 外周の壁と見えない天井
            BlockData barrier = Material.BARRIER.createBlockData();
            for (int x = -p.hx - 1; x <= p.hx + 1; x++) for (int z = -p.hz - 1; z <= p.hz + 1; z++) {
                boolean rim = x == -p.hx - 1 || x == p.hx + 1 || z == -p.hz - 1 || z == p.hz + 1;
                if (rim) {
                    for (int y = baseY - 3; y <= baseY + 14; y++) add(x, y, z, border);
                    for (int y = baseY + 15; y <= baseY + 26; y++) add(x, y, z, barrier);
                } else {
                    add(x, baseY + 26, z, barrier);
                }
            }
        }

        BlockData slab(String key) {
            BlockData d = pal(key, Material.SPRUCE_SLAB);
            if (d instanceof Slab s) s.setType(Slab.Type.BOTTOM);
            return d;
        }

        boolean exposed(int x, int z, int relY) {
            for (BlockFace f : CARDINAL) {
                int nx = x + f.getModX(), nz = z + f.getModZ();
                if (!p.in(nx, nz)) continue;
                if (p.h(nx, nz) < relY) return true;
            }
            return false;
        }

        @Override
        public boolean step(int budget) {
            int end = Math.min(list.size(), i + budget);
            for (; i < end; i++) {
                long[] c3 = list.get(i);
                w.getBlockAt((int) c3[0], (int) c3[1], (int) c3[2]).setBlockData(data.get(i), false);
            }
            return i >= list.size();
        }
    }

    private void runJobs(List<Job> jobs, Runnable done) {
        int budget = plugin.settings().blocksPerTick;
        final int[] idx = {0};
        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            if (idx[0] >= jobs.size()) {
                task.cancel();
                done.run();
                return;
            }
            if (jobs.get(idx[0]).step(budget)) idx[0]++;
        }, 1L, 1L);
    }
}

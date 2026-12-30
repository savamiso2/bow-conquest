package io.github.savamiso2.bowheist.game;

import io.github.savamiso2.bowheist.BowHeistPlugin;
import io.github.savamiso2.bowheist.hud.Sfx;
import io.github.savamiso2.bowheist.loot.BigLoot;
import io.github.savamiso2.bowheist.loot.BigType;
import io.github.savamiso2.bowheist.loot.Items;
import io.github.savamiso2.bowheist.world.Floor;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.MultipleFacing;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * チュートリアル。1人に1本ずつ、北から南への一本道を使う。部屋ごとに操作を1つ試し、できると次の部屋の格子が上がる。
 * 道はロビーと同じワールドの遠くに組む（ダメージや空腹をなくす仕組みを、ロビーと共有するため）。
 * 操作の看板の絵は tools/tutorial_art.py。
 */
final class Tutorial {
    /** 床のブロックの高さ。立つのは1つ上。 */
    private static final int Y = 64;
    private static final int X0 = 1000, Z0 = 1000, GAP = 48;
    /** 部屋。順番に進む。end は南の壁の位置、start は最初に立てる位置（道の先頭から）。 */
    private enum Room {
        GRAB(1, 16, "grab", "reel", "put"), THROW(17, 35, "throw"), SHOOT(36, 52, "shoot", "reload"), SWAP(53, 69, "swap"),
        TUCK(70, 85, "tuck", "roll"), REVIVE(86, 103, "revive"), GOAL(104, 115);

        final int start, end;
        final String[] signs;

        Room(int start, int end, String... signs) {
            this.start = start;
            this.end = end;
            this.signs = signs;
        }
    }

    /** 看板の絵の順番（tools/tutorial_art.py の PANELS と同じ）。 */
    private static final List<String> PANELS = List.of("grab", "reel", "put", "throw", "shoot", "reload", "swap", "tuck", "roll", "revive");
    private static final Key FONT = Key.key("bowheist", "tutorial");
    /** 谷（投げて越える）と、低いトンネルの範囲。 */
    private static final int PIT0 = 23, PIT1 = 27, WALL0 = 75, WALL1 = 78;
    private static final double GRAB_AT = 6.5, GRAB_PAD = 12.5, THROW_AT = 20.5, THROW_PAD = 31.5, HEAD_AT = 91.5, HEAD_PAD = 98.5, GOAL_AT = 110.5, HOME_AT = 2;
    /** 床の印に乗ってから動くまで。 */
    static final int STAND = 20;

    private final BowHeistPlugin plugin;
    private final World world;
    private final List<Lane> lanes = new ArrayList<>();

    Tutorial(BowHeistPlugin plugin, World world) {
        this.plugin = plugin;
        this.world = world;
    }

    void enter(Player p, Side side) {
        leave(p);
        Lane lane = lanes.stream().filter(l -> l.who == null).findFirst().orElse(null);
        if (lane == null) lanes.add(lane = new Lane(X0 + GAP * lanes.size()));
        lane.open(p, side);
    }

    /** 道を空ける。居場所は変えない（呼んだ側が動かす）。 */
    void leave(Player p) {
        for (Lane l : lanes) if (p.getUniqueId().equals(l.who)) l.close();
    }

    Match of(Player p) {
        for (Lane l : lanes) if (p.getUniqueId().equals(l.who)) return l.game;
        return null;
    }

    List<Player> close() {
        List<Player> out = new ArrayList<>();
        for (Lane l : lanes) {
            if (l.who == null) continue;
            Player p = Bukkit.getPlayer(l.who);
            l.close();
            if (p != null) out.add(p);
        }
        return out;
    }

    /** 毎 tick。ロビーに戻る人を返す。 */
    List<Player> tick() {
        List<Player> done = new ArrayList<>();
        for (Lane l : lanes) if (l.who != null && l.tick()) done.add(Bukkit.getPlayer(l.who));
        return done;
    }

    /** 矢が的に当たった。チュートリアルの的なら true。 */
    boolean hit(Player shooter, Entity target, Arrow type) {
        for (Lane l : lanes) if (l.targets.contains(target)) {
            if (shooter.getUniqueId().equals(l.who)) l.hit(shooter, target, type);
            return true;
        }
        return false;
    }

    private final class Lane {
        final int cx;
        UUID who;
        Match game;
        private Floor floor;
        private Room room;
        private BigLoot loot;
        private int gone, stray, home, goal, lift = -1;
        final List<Entity> targets = new ArrayList<>();
        private final List<Entity> props = new ArrayList<>();
        /** 前の部屋の格子を、下から1段ずつ上げている間の z。 */
        private int liftZ;

        Lane(int cx) {
            this.cx = cx;
            build();
        }

        // -------------------------------------------------------------- 出入り

        void open(Player p, Side side) {
            who = p.getUniqueId();
            for (int x = cx - 5 >> 4; x <= cx + 5 >> 4; x++) for (int z = Z0 >> 4; z <= Z0 + Room.GOAL.end >> 4; z++) world.addPluginChunkTicket(x, z, plugin);
            for (Room r : Room.values()) if (r != Room.GOAL) gate(r.end, 0);
            bridge(false);
            lift = -1;
            home = goal = 0;
            Location start = at(0, 4.5);
            floor = new Floor(0, world, cx - 5, Z0, 11, Room.GOAL.end + 1);
            for (Side s : Side.values()) floor.spawn.put(s, start);
            for (double[] pad : new double[][]{{GRAB_PAD, 1.5}, {THROW_PAD, 3.5}, {HEAD_PAD, 1.5}}) {
                Location c = at(0, pad[0]);
                floor.exits.add(new Floor.Exit(side, new BoundingBox(c.getX() - pad[1], c.getY(), c.getZ() - pad[1], c.getX() + pad[1], c.getY() + 2, c.getZ() + pad[1]), c));
            }
            game = new Match(plugin, true);
            game.openPractice(floor);
            game.practicePad(-1);
            game.onDeposit = this::delivered;
            p.teleport(start);
            game.enterPractice(p, side);
            mat(HOME_AT, 0.8f);
            text(at(0, HOME_AT).add(0, 2.6, 0), "ロビー");
            begin(Room.GRAB);
        }

        void close() {
            game.closePractice();
            for (Entity e : targets) e.remove();
            for (Entity e : props) e.remove();
            targets.clear();
            props.clear();
            loot = null;
            who = null;
            for (int x = cx - 5 >> 4; x <= cx + 5 >> 4; x++) for (int z = Z0 >> 4; z <= Z0 + Room.GOAL.end >> 4; z++) world.removePluginChunkTicket(x, z, plugin);
        }

        // -------------------------------------------------------------- 進み方

        private void begin(Room r) {
            room = r;
            loot = null;
            gone = stray = 0;
            game.practicePad(switch (r) {
                case GRAB -> 0;
                case THROW -> 1;
                case REVIVE -> 2;
                default -> -1;
            });
            sign(r);
            switch (r) {
                case GRAB, THROW, REVIVE -> put();
                case SHOOT -> {
                    target(-2.5, 46.5);
                    target(0, 49);
                    target(2.5, 46.5);
                }
                case SWAP -> {
                    target(-2, 64.5);
                    target(2, 64.5);
                }
                case GOAL -> mat(GOAL_AT, 3);
                default -> {}
            }
        }

        private void next() {
            Player p = Bukkit.getPlayer(who);
            liftZ = room.end;
            lift = 0;
            Sfx.at(at(0, liftZ), "gate", 1, 1);
            if (p != null) Sfx.to(p, "reload_done", 1, 1);
            if (room == Room.THROW) bridge(true);
            begin(Room.values()[room.ordinal() + 1]);
        }

        private void put() {
            loot = switch (room) {
                case GRAB -> game.loot().spawnBig(BigType.POT, BigType.POT.minValue, at(0, GRAB_AT), null);
                case THROW -> game.loot().spawnBig(BigType.POT, BigType.POT.minValue, at(0, THROW_AT), null);
                default -> game.loot().spawnBig(BigType.HEAD, 0, at(0, HEAD_AT), null);
            };
        }

        private void delivered(BigLoot b) {
            if (b != loot) return;
            if (room == Room.REVIVE) {
                // 味方がその場で立ち上がる
                Location c = at(0, HEAD_PAD);
                c.setYaw(180);
                props.add(dummy(c));
                Sfx.at(c, "revive", 1, 1);
            }
            next();
        }

        void hit(Player p, Entity t, Arrow type) {
            if (room == Room.SWAP && type == Arrow.NORMAL) {
                Match.refuse(p);
                return;
            }
            targets.remove(t);
            world.spawnParticle(org.bukkit.Particle.CLOUD, t.getLocation().add(0, 1, 0), 16, 0.3, 0.6, 0.3, 0.02);
            t.remove();
            if (targets.isEmpty()) next();
        }

        /** 終わって（または入口の印に乗って）ロビーに戻るなら true。 */
        boolean tick() {
            Player p = Bukkit.getPlayer(who);
            if (p == null) {
                close();
                return false;
            }
            game.update();
            if (lift >= 0 && ++lift % 4 == 0) {
                gate(liftZ, lift / 4);
                if (lift / 4 >= GATE) lift = -1;
            }
            double z = p.getLocation().getZ() - Z0, x = Math.abs(p.getLocation().getX() - cx - 0.5);
            Raider r = game.raider(p);
            if (loot != null) watch();
            if (room == Room.TUCK && z > WALL1 + 1.3 && r != null && r.alive()) next();
            home = x < 1.5 && Math.abs(z - HOME_AT) < 1 ? home + 1 : 0;
            goal = room == Room.GOAL && x < 1.5 && Math.abs(z - GOAL_AT) < 1.5 ? goal + 1 : 0;
            if (goal == STAND) Sfx.to(p, "round_end", 0.8, 1);
            return home >= STAND || goal >= STAND;
        }

        /** 壊れた・届かない所に落ちた物は、元の場所に出し直す。 */
        private void watch() {
            if (!game.loot().bigs.contains(loot)) {
                if (++gone >= 30) {
                    gone = 0;
                    put();
                }
                return;
            }
            Location l = loot.location();
            double z = l.getZ() - Z0;
            boolean far = l.getY() < Y - 4 || z < room.start - 1 || z > room.end || room == Room.THROW && z > PIT1 + 1 && !floor.exits.get(1).pad().clone().expand(0, 0.5, 0).contains(l.toVector());
            stray = far && !loot.held() ? stray + 1 : 0;
            if (stray > 40) {
                game.loot().remove(loot);
                stray = 0;
            }
        }

        // -------------------------------------------------------------- 置き物

        /** 道の真ん中から dx、道の先頭から z の、床の上。南向き。 */
        private Location at(double dx, double z) {
            return new Location(world, cx + 0.5 + dx, Y + 1, Z0 + z, 0, 0);
        }

        private Mannequin dummy(Location l) {
            return world.spawn(l, Mannequin.class, e -> {
                e.setImmovable(true);
                e.setDescription(null);
                e.setSilent(true);
                e.setPersistent(false);
            });
        }

        private void target(double dx, double z) {
            Location l = at(dx, z);
            l.setYaw(180);
            Mannequin m = dummy(l);
            m.addScoreboardTag(Lobby.TARGET);
            targets.add(m);
        }

        /** 看板。突き当たりの壁の上のほうに、北を向けて掛ける。 */
        private void sign(Room r) {
            if (r.signs.length == 0) return;
            StringBuilder s = new StringBuilder();
            for (String n : r.signs) s.append((char) (0xE000 + PANELS.indexOf(n)));
            Location l = at(0, (r == Room.TUCK ? WALL0 : r.end) - 0.06).add(0, r == Room.TUCK ? 2 : 4.2, 0);
            l.setYaw(180);
            props.add(world.spawn(l, TextDisplay.class, e -> {
                e.text(Component.text(s.toString(), NamedTextColor.WHITE).font(FONT).shadowColor(net.kyori.adventure.text.format.ShadowColor.none()));
                e.setBillboard(Display.Billboard.FIXED);
                float k = r.signs.length > 2 ? 1.1f : 1.4f;
                e.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(k), new AxisAngle4f()));
                e.setBackgroundColor(Color.fromARGB(0));
                e.setLineWidth(1000);
                e.setBrightness(new Display.Brightness(15, 15));
                e.setPersistent(false);
            }));
        }

        private void text(Location l, String s) {
            props.add(world.spawn(l, TextDisplay.class, e -> {
                e.text(Component.text(s, Items.GOLD));
                e.setBillboard(Display.Billboard.CENTER);
                e.setBackgroundColor(Color.fromARGB(110, 10, 8, 14));
                e.setPersistent(false);
            }));
        }

        private void mat(double z, float height) {
            props.add(beam(at(0, z), height));
        }

        // -------------------------------------------------------------- 地形

        private void set(int dx, int y, int z, Material m) {
            var b = world.getBlockAt(cx + dx, y, Z0 + z);
            if (b.getType() != m) b.setType(m, false);
        }

        private static final int GATE = 4;

        /** z の壁の出入口（幅3・高さ4）の格子を、下から open 段だけ上げる。 */
        private void gate(int z, int open) {
            BlockData bars = Material.IRON_BARS.createBlockData();
            if (bars instanceof MultipleFacing f) {
                f.setFace(org.bukkit.block.BlockFace.EAST, true);
                f.setFace(org.bukkit.block.BlockFace.WEST, true);
            }
            for (int dx = -1; dx <= 1; dx++) for (int i = 0; i < GATE; i++) {
                if (i < open) set(dx, Y + 1 + i, z, Material.AIR);
                else world.getBlockAt(cx + dx, Y + 1 + i, Z0 + z).setBlockData(bars, false);
            }
        }

        /** 谷に架かる橋。 */
        private void bridge(boolean on) {
            for (int z = PIT0; z <= PIT1; z++) for (int dx = -1; dx <= 1; dx++) set(dx, Y, z, on ? Material.SPRUCE_PLANKS : Material.AIR);
        }

        private void build() {
            int end = Room.GOAL.end;
            for (int z = 0; z <= end; z++) {
                boolean cross = z == 0 || z == end;
                for (Room r : Room.values()) cross |= z == r.end;
                boolean pit = z >= PIT0 && z <= PIT1, low = z >= WALL0 && z <= WALL1, gold = z > Room.GOAL.start;
                boolean pillar = z % 5 == 0;
                for (int dx = -5; dx <= 5; dx++) {
                    int a = Math.abs(dx);
                    boolean side = a == 5, solid = side || cross || low;
                    for (int y = Y - 3; y <= Y + 9; y++) {
                        Material m;
                        if (y < Y) m = !side && pit ? y == Y - 3 ? Material.GRAVEL : z == PIT0 && dx <= -3 && y == Y - 2 ? Material.SMOOTH_SANDSTONE : z == PIT0 && dx == -4 && y == Y - 1 ? Material.SMOOTH_SANDSTONE : Material.AIR : Material.DEEPSLATE;
                        else if (y == Y) m = !side && pit ? Material.AIR : a <= 1 && !cross ? Material.WHITE_WOOL : a == 2 ? Material.GILDED_BLACKSTONE : (z * 7 + dx * 3 & 7) == 0 ? Material.ANDESITE : Material.POLISHED_ANDESITE;
                        else if (y == Y + 9) m = a == 2 && z % 5 == 2 ? Material.SHROOMLIGHT : Material.DEEPSLATE_TILES;
                        else if (!solid) m = Material.AIR;
                        else if (y == Y + 1 && low && a <= 1) m = Material.AIR;
                        else if (y == Y + 1 || y == Y + 8) m = Material.CHISELED_SANDSTONE;
                        else if (side && pillar) m = Material.QUARTZ_PILLAR;
                        else m = gold ? Material.GOLD_BLOCK : (z * 5 + y * 3 + dx * 11) % 7 == 0 ? Material.CUT_SANDSTONE : Material.END_STONE_BRICKS;
                        set(dx, y, z, m);
                    }
                }
            }
            for (double c : new double[]{HOME_AT, GOAL_AT}) for (int dx = -1; dx <= 1; dx++) for (int k = -1; k <= 1; k++)
                if (c != HOME_AT || k < 1) set(dx, Y, (int) Math.floor(c) + k, dx == 0 && k == 0 ? Material.SEA_LANTERN : Material.GOLD_BLOCK);
        }
    }

    /** 床の印の、白い光の柱（幅3）。 */
    static ItemDisplay beam(Location c, float height) {
        return c.getWorld().spawn(c, ItemDisplay.class, e -> {
            e.setItemStack(Items.beam("next"));
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            e.setBrightness(new Display.Brightness(15, 15));
            e.setViewRange(4f);
            e.setPersistent(false);
            e.setTransformation(new Transformation(new Vector3f(0, height / 2 + 0.02f, 0), new AxisAngle4f(), new Vector3f(2.94f, height, 2.94f), new AxisAngle4f()));
        });
    }
}

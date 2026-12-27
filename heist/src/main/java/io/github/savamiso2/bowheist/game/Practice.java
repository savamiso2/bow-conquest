package io.github.savamiso2.bowheist.game;

import io.github.savamiso2.bowheist.BowHeistPlugin;
import io.github.savamiso2.bowheist.loot.BigLoot;
import io.github.savamiso2.bowheist.loot.BigType;
import io.github.savamiso2.bowheist.world.Floor;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;

/**
 * ロビーの練習場。試合と同じ仕組み（Match）をもう1つ動かし、弓・持ち運び・納品・スニークの頭をいつでも試せるようにする。
 * 試合とは別の Match なので、得点や復活には混ざらない。戦利品は、納品しても壊れても、少しすると元の場所に戻る。
 */
final class Practice {
    /** 入った人から見て左手前に戦利品、右手前に搬入口。 */
    private static final double[][] SPOTS = {{-9.5, -12}, {-12.5, -11}, {-11, -8}, {-14, -7}, {-12.5, -4.5}, {-9.8, -5}};
    private static final BigType[] TYPES = {BigType.POT, BigType.CHEST, BigType.ORB, BigType.PAINTING, BigType.COFFIN, BigType.CROWN};
    static final double PAD_X = 11, PAD_Z = -8;
    /** 元に戻るまでの tick と、放っておかれた物が戻るまでの tick。 */
    private static final int BACK = 60, LEFT = 600;

    private final Match game;
    private final Floor floor;
    private final BigLoot[] loot = new BigLoot[SPOTS.length];
    private final int[] gone = new int[SPOTS.length], touched = new int[SPOTS.length];

    /** y は床に立つ高さ。 */
    Practice(BowHeistPlugin plugin, World world, int y, Location spawn) {
        game = new Match(plugin, true);
        floor = new Floor(0, world, -32, -32, 64, 64);
        for (Side s : Side.values()) floor.spawn.put(s, spawn);
        floor.exits.add(new Floor.Exit(Side.RED, new BoundingBox(PAD_X - 2, y, PAD_Z - 2, PAD_X + 2, y + 3, PAD_Z + 2), new Location(world, PAD_X, y, PAD_Z)));
        game.openPractice(floor);
        for (int i = 0; i < SPOTS.length; i++) put(i);
    }

    Match game() {
        return game;
    }

    private Location home(int i) {
        return new Location(floor.world, SPOTS[i][0], floor.exits.getFirst().center().getY(), SPOTS[i][1], i * 50, 0);
    }

    private void put(int i) {
        loot[i] = game.loot().spawnBig(TYPES[i], (TYPES[i].minValue + TYPES[i].maxValue) / 2, home(i), null);
        gone[i] = -1;
        touched[i] = game.tick();
    }

    void enter(Player p, Side side) {
        if (game.raider(p) == null) game.enterPractice(p, side);
        else game.raider(p).side = side;
    }

    void exit(Player p) {
        game.exitPractice(p.getUniqueId());
    }

    void tick() {
        game.update();
        int now = game.tick();
        if (now % 100 == 0) for (Item it : floor.world.getEntitiesByClass(Item.class)) if (it.getTicksLived() > LEFT) it.remove(); // 拾われない欠片
        for (int i = 0; i < loot.length; i++) {
            BigLoot b = loot[i];
            if (!game.loot().bigs.contains(b)) {
                if (gone[i] < 0) gone[i] = now;
                else if (now - gone[i] >= BACK) put(i);
                continue;
            }
            Location at = b.location(), home = home(i);
            boolean lost = at.getY() < home.getY() - 3 || Math.hypot(at.getX(), at.getZ()) > 28 || Math.abs(at.getX()) > 14.5 && Math.abs(at.getZ()) < 5 && !b.held();
            if (b.held() || Math.hypot(at.getX() - home.getX(), at.getZ() - home.getZ()) < 2 && b.value() == b.baseValue) touched[i] = now;
            if (lost || now - touched[i] > LEFT) game.loot().remove(b); // チームの床をふさいだ物も戻す
        }
    }

    void close() {
        game.closePractice();
    }
}

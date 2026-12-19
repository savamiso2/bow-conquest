package io.github.savamiso2.bowconquest.skill;

import io.github.savamiso2.bowconquest.game.GamePlayer;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

final class SkillUtil {
    private SkillUtil() {}

    /** 向き facing の前方 distance ブロックに、横 width × 縦 height の壁のマス。 */
    static List<Block> wall(Location origin, BlockFace facing, int distance, int width, int height) {
        List<Block> out = new ArrayList<>();
        Block front = origin.getBlock().getRelative(facing, distance);
        BlockFace side = switch (facing) {
            case NORTH, SOUTH -> BlockFace.EAST;
            default -> BlockFace.SOUTH;
        };
        int half = width / 2;
        for (int w = -half; w < width - half; w++) {
            Block col = front.getRelative(side, w);
            // 地面に合わせる：空中なら下に、埋まっていれば上に
            for (int i = 0; i < 3 && col.getRelative(BlockFace.DOWN).getType().isAir(); i++) col = col.getRelative(BlockFace.DOWN);
            for (int i = 0; i < 2 && col.getType().isSolid(); i++) col = col.getRelative(BlockFace.UP);
            for (int h = 0; h < height; h++) out.add(col.getRelative(BlockFace.UP, h));
        }
        return out;
    }

    /** 中心 center へ引き寄せる速度を足す。 */
    static void pull(GamePlayer gp, Location center, double strength) {
        Player p = gp.player();
        if (p == null) return;
        Vector d = center.toVector().subtract(p.getLocation().toVector());
        double len = d.length();
        if (len < 0.6) return;
        d.normalize().multiply(Math.min(strength, len * 0.3));
        d.setY(Math.max(-0.2, Math.min(0.25, d.getY() + 0.05)));
        p.setVelocity(p.getVelocity().multiply(0.6).add(d));
    }
}

package io.github.savamiso2.bowconquest.skill;

import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.game.GameManager;
import io.github.savamiso2.bowconquest.game.GamePlayer;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.function.IntConsumer;

/**
 * スキル・ウルトの基底。
 * INSTANT はキーを押した瞬間に発動、ARROW は「次の矢」に乗って着弾で発動する。
 */
public abstract class Skill {
    public enum Kind { INSTANT, ARROW }

    /** 矢の着弾情報。hitPlayer は試合参加者に当たったときだけ入る。 */
    public record Impact(AbstractArrow arrow, Location location, Block block, BlockFace face, GamePlayer hitPlayer) {}

    protected final BowConquestPlugin plugin;
    public final String id;
    public final String name;
    public final int cooldownTicks;
    public final Kind kind;
    public final String description;
    public final Material icon;
    /** 使った後に弓を引けない時間（使う瞬間をスキにする）。 */
    public int lockTicks = 10;

    protected Skill(BowConquestPlugin plugin, String id, String name, double cooldownSeconds, Kind kind, Material icon, String description) {
        this.plugin = plugin;
        this.id = id;
        this.name = name;
        this.cooldownTicks = (int) Math.round(cooldownSeconds * 20);
        this.kind = kind;
        this.icon = icon;
        this.description = description;
    }

    /** INSTANT の発動。false を返すとクールダウンもウルトも消費しない。 */
    public boolean cast(GamePlayer gp, Player p) {
        return false;
    }

    /** ARROW の発射時（矢の見た目や性能を変える）。 */
    public void onLaunch(GamePlayer gp, Player p, AbstractArrow arrow) {}

    /** ARROW の着弾時。 */
    public void onImpact(GamePlayer gp, Impact impact) {}

    /** 着弾後に矢を消すか。 */
    public boolean removeArrowOnImpact() {
        return true;
    }

    // ---- 便利メソッド ----

    protected GameManager game() {
        return plugin.game();
    }

    protected int now() {
        return plugin.game().tick();
    }

    protected List<GamePlayer> enemiesNear(GamePlayer gp, Location at, double r) {
        return game().aliveNear(at, r, gp.team.other());
    }

    protected List<GamePlayer> alliesNear(GamePlayer gp, Location at, double r) {
        return game().aliveNear(at, r, gp.team);
    }

    /** 毎 period tick で step(経過tick) を呼び、duration tick で止まる。 */
    protected void repeat(int period, int duration, IntConsumer step) {
        plugin.skillTicker().repeat(period, duration, step, null);
    }

    protected void repeat(int period, int duration, IntConsumer step, Runnable end) {
        plugin.skillTicker().repeat(period, duration, step, end);
    }

    protected void later(int ticks, Runnable r) {
        plugin.skillTicker().later(ticks, r);
    }

    /** 視線の先のブロック（の上面）。届かなければ range 先の地面。 */
    protected Location targetGround(Player p, double range) {
        RayTraceResult r = p.getWorld().rayTraceBlocks(p.getEyeLocation(), p.getEyeLocation().getDirection(), range);
        Location base;
        if (r != null && r.getHitBlock() != null) {
            Block b = r.getHitBlock();
            if (r.getHitBlockFace() == BlockFace.UP) base = b.getLocation().add(0.5, 1, 0.5);
            else base = r.getHitPosition().toLocation(p.getWorld());
        } else {
            base = p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(range));
        }
        return dropToGround(base);
    }

    /** 足元が地面か（Player#isOnGround はクライアント申告なので使わない）。 */
    protected boolean grounded(Player p) {
        Location l = p.getLocation();
        for (double dx : new double[]{-0.3, 0.3}) for (double dz : new double[]{-0.3, 0.3}) {
            if (l.clone().add(dx, -0.08, dz).getBlock().getType().isSolid()) return true;
        }
        return false;
    }

    protected Location dropToGround(Location l) {
        Location c = l.clone();
        for (int i = 0; i < 30 && c.getBlockY() > c.getWorld().getMinHeight(); i++) {
            if (c.clone().subtract(0, 1, 0).getBlock().getType().isSolid()) break;
            c.subtract(0, 1, 0);
        }
        c.setY(Math.floor(c.getY()));
        return c;
    }

    /** 視線を水平にして東西南北に丸めた向き。 */
    protected BlockFace cardinal(Player p) {
        Vector d = p.getLocation().getDirection();
        if (Math.abs(d.getX()) > Math.abs(d.getZ())) return d.getX() > 0 ? BlockFace.EAST : BlockFace.WEST;
        return d.getZ() > 0 ? BlockFace.SOUTH : BlockFace.NORTH;
    }

    protected Vector flatLook(Player p) {
        Vector d = p.getLocation().getDirection().setY(0);
        return d.lengthSquared() < 1e-4 ? new Vector(1, 0, 0) : d.normalize();
    }
}

package io.github.savamiso2.bowconquest.game;

import org.bukkit.Location;
import org.bukkit.block.Block;

import java.util.ArrayList;
import java.util.List;

/** 拠点1つ。円柱の範囲に立つとゲージが進む。 */
public final class CapturePoint {
    public final String name;
    public final Location center;
    public final double radius;
    /** 持ち主の色に塗り替えるブロック（拠点の縁）。 */
    public final List<Block> ring = new ArrayList<>();

    public Team owner;
    public Team progressTeam;
    public double progress;        // 0..1
    public boolean contested;
    public int redInside, blueInside;

    public Team jammedTeam;        // 占領ジャマー：このチームのゲージを止める
    public int jammedUntil;
    public int lockdownUntil;      // 拠点封鎖
    public Team lockdownTeam;

    public CapturePoint(String name, Location center, double radius) {
        this.name = name;
        this.center = center;
        this.radius = radius;
    }

    public boolean contains(Location l) {
        if (l.getWorld() != center.getWorld()) return false;
        double dy = l.getY() - center.getY();
        if (dy < -1.5 || dy > 5) return false;
        double dx = l.getX() - center.getX(), dz = l.getZ() - center.getZ();
        return dx * dx + dz * dz <= radius * radius;
    }

    public double horizontalDistance(Location l) {
        double dx = l.getX() - center.getX(), dz = l.getZ() - center.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }
}

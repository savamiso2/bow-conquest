package io.github.savamiso2.bowconquest.map;

import io.github.savamiso2.bowconquest.game.Team;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.util.BoundingBox;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** 生成済みマップの情報。 */
public final class Arena {
    public record PointSpec(String name, Location center, List<Block> ring) {}

    public final World world;
    public final long seed;
    public final String sizeName;
    public final int pointCount;
    public final BoundingBox bounds;
    public final Map<Team, Location> spawns = new EnumMap<>(Team.class);
    public final Map<Team, BoundingBox> baseZones = new EnumMap<>(Team.class);
    public final List<PointSpec> points = new ArrayList<>();
    public Location spectatorSpot;

    public Arena(World world, long seed, String sizeName, int pointCount, BoundingBox bounds) {
        this.world = world;
        this.seed = seed;
        this.sizeName = sizeName;
        this.pointCount = pointCount;
        this.bounds = bounds;
    }
}

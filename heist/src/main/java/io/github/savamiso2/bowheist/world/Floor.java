package io.github.savamiso2.bowheist.world;

import io.github.savamiso2.bowheist.game.Side;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.util.BoundingBox;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** 組み立てた1階ぶんの情報。 */
public final class Floor {
    public final int index;          // 0,1,2
    public final World world;
    public final int ox, oz;         // 北西の角
    public final Map<Side, Location> spawn = new EnumMap<>(Side.class);
    /** 出口の床。shared は3階の中央（どちらのチームも使える）。 */
    public final List<Exit> exits = new ArrayList<>();
    /** 宝・敵を置く場所。 */
    public final List<Spot> spots = new ArrayList<>();
    /** 準備中だけ閉じる、出発部屋の出入口。 */
    public final List<BoundingBox> gates = new ArrayList<>();

    public Floor(int index, World world, int ox, int oz) {
        this.index = index;
        this.world = world;
        this.ox = ox;
        this.oz = oz;
    }

    public record Exit(Side side, BoundingBox pad, Location center) {
        public boolean usableBy(Side s) {
            return side == null || side == s;
        }
    }

    public enum Zone { OWN, MIDDLE, CENTER }

    public record Spot(Location loc, Zone zone, int col, int row, boolean mirrored) {}

    /** あされる箱（チェスト・樽）。mirror は点対称の相方（中身を同じにする）。 */
    public record Cache(Location block, Location mirror, Zone zone) {}

    public final List<Cache> caches = new ArrayList<>();
}

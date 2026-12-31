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
    public final int w, d;           // 東西・南北の長さ（点対称の中心を決める）
    public final Map<Side, Location> spawn = new EnumMap<>(Side.class);
    /** 搬入口の候補。side はそのチーム専用。 */
    public final List<Exit> exits = new ArrayList<>();
    /** 宝・敵を置く場所。 */
    public final List<Spot> spots = new ArrayList<>();
    /** 準備中だけ閉じる、出発部屋の出入口。 */
    public final List<BoundingBox> gates = new ArrayList<>();

    public Floor(int index, World world, int ox, int oz, int w, int d) {
        this.index = index;
        this.world = world;
        this.ox = ox;
        this.oz = oz;
        this.w = w;
        this.d = d;
    }

    public record Exit(Side side, BoundingBox pad, Location center) {}

    public enum Zone { OWN, MIDDLE, CENTER, /** 真ん中に1つだけ */ TOP }

    /** group が同じ場所どうしで、出る数の上限を分け合う。 */
    public record Spot(Location loc, Zone zone, String group) {}
}

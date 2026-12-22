package io.github.savamiso2.bowheist.loot;

/**
 * 物理で運ぶ物。hp は「普通の矢何本で値段が下限（基本価値の40%）まで削れるか」、mass は重さ（1人で持ち上げられるのは3くらいまで）、
 * fragile は割れやすさ（大きいほど弱い衝撃で傷む）。hx,hy,hz は形の半分の大きさ（ブロック単位、モデルと同じ）。
 */
public enum BigType {
    POT("pot", "壺", 4, 150, 200, 2.0, 1.3, 0.3125, 0.46875, 0.3125),
    BUST("bust", "胸像", 8, 250, 300, 5.0, 0.9, 0.3125, 0.503125, 0.271875),
    CHEST("chest", "宝箱", 6, 300, 400, 3.2, 0.7, 0.44375, 0.34375, 0.3790625),
    PAINTING("painting", "絵画", 3, 200, 260, 1.2, 1.5, 0.5, 0.425, 0.103125),
    /** 球。坂や段差を転がる。 */
    ORB("orb", "宝玉", 6, 280, 320, 3.0, 0.8, 0.5, 0.5, 0.5, true),
    /** 倒れた人の頭。味方が搬入口へ運ぶと復活。値段はなく、矢3本で壊れる。 */
    HEAD("head", "頭", 3, 0, 0, 0.8, 0.0, 0.25, 0.25, 0.25);

    public final String id, name;
    public final int hp, minValue, maxValue;
    public final double mass, fragile, hx, hy, hz;
    /** 当たり判定が球（半径 hx）。 */
    public final boolean sphere;

    BigType(String id, String name, int hp, int minValue, int maxValue, double mass, double fragile, double hx, double hy, double hz) {
        this(id, name, hp, minValue, maxValue, mass, fragile, hx, hy, hz, false);
    }

    BigType(String id, String name, int hp, int minValue, int maxValue, double mass, double fragile, double hx, double hy, double hz, boolean sphere) {
        this.sphere = sphere;
        this.id = id;
        this.name = name;
        this.hp = hp;
        this.minValue = minValue;
        this.maxValue = maxValue;
        this.mass = mass;
        this.fragile = fragile;
        this.hx = hx;
        this.hy = hy;
        this.hz = hz;
    }
}

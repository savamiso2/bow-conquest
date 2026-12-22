package io.github.savamiso2.bowheist.loot;

/**
 * 物理で運ぶ物。hp は「普通の矢何本で値段が下限（基本価値の40%）まで削れるか」、mass は重さ（1人で持ち上げられるのは3くらいまで）、
 * fragile は割れやすさ（大きいほど弱い衝撃で傷む）。hx,hy,hz は形の半分の大きさ（ブロック単位、モデルと同じ）。
 * 薄くて背の高い物（絵画・竪琴・時計）は、勝手に倒れないよう奥行きだけモデルより厚くしてある。
 */
public enum BigType {
    POT("pot", "壺", 4, 150, 200, 2.0, 1.3, 0.3125, 0.46875, 0.3125),
    BUST("bust", "胸像", 8, 250, 300, 5.0, 0.9, 0.3125, 0.503125, 0.271875),
    CHEST("chest", "宝箱", 6, 300, 400, 3.2, 0.7, 0.44375, 0.34375, 0.3790625),
    PAINTING("painting", "絵画", 3, 200, 260, 1.2, 1.5, 0.5, 0.425, 0.25),
    /** 球。坂や段差を転がる。 */
    ORB("orb", "宝玉", 6, 280, 320, 3.0, 0.8, 0.5, 0.5, 0.5, true),
    // 中間に出る物（軽め）
    CROWN("crown", "王冠", 2, 220, 260, 0.6, 1.6, 0.28125, 0.2109375, 0.28125),
    BARREL("barrel", "酒樽", 5, 160, 200, 3.0, 0.8, 0.375, 0.4375, 0.375),
    CLOCK("clock", "振り子時計", 4, 240, 280, 3.5, 1.2, 0.3125, 0.875, 0.3),
    GLOBE("globe", "地球儀", 4, 200, 240, 2.5, 1.1, 0.475, 0.75, 0.475),
    HARP("harp", "竪琴", 3, 240, 280, 2.0, 1.4, 0.43125, 0.875, 0.3),
    /** 動いている間、鈴が鳴って光る（敵に位置がばれる）。重さの割に高価。 */
    IDOL("idol", "鈴付きの聖像", 5, 260, 300, 2.5, 1.0, 0.25, 0.4375, 0.25),
    EGG("egg", "竜の卵", 5, 300, 340, 2.5, 1.0, 0.30625, 0.4375, 0.3125),
    // 中央に出る物（重い・高価）
    STATUE("sabamisoni_statue", "黄金のさばみそに君像", 10, 450, 550, 8.0, 0.6, 0.3125, 0.7875, 0.2890625),
    COFFIN("coffin", "古代の棺", 8, 330, 380, 4.5, 0.6, 1.0, 0.28125, 0.34375),
    SAFE("safe", "金庫", 14, 400, 450, 9.0, 0.25, 0.4375, 0.5, 0.40625),
    GOLDEN_IDOL("sabamisoni_seated", "さばみそに君の座像", 9, 380, 440, 6.0, 0.7, 0.38125, 0.75, 0.3234375),
    ARMOR("armor", "甲冑", 10, 350, 400, 7.0, 0.5, 0.44375, 0.95625, 0.378125),
    THRONE("throne", "玉座", 10, 420, 480, 9.0, 0.6, 0.4375, 0.875, 0.48125),
    DRAGON_SKULL("dragon_skull", "竜の頭骨", 9, 480, 540, 8.0, 0.8, 0.3375, 0.6375, 0.921875),
    SHIP("ship", "帆船の模型", 4, 400, 460, 4.0, 1.5, 0.3875, 0.9375, 1.01875),
    /** 倒れた人の頭。味方が搬入口へ運ぶと復活。値段はなく、矢3本で壊れる。 */
    HEAD("head", "頭", 3, 0, 0, 0.8, 0.0, 0.25, 0.25, 0.25);

    /** 自陣寄りに出る安い物。 */
    public static final BigType[] NEAR = {POT, PAINTING, CROWN, BARREL, GLOBE};
    /** 中間に出る物。 */
    public static final BigType[] MIDDLE = {POT, PAINTING, CROWN, BARREL, CLOCK, GLOBE, HARP, IDOL, EGG, CHEST};
    /** 中央の宝物庫に出る物。 */
    public static final BigType[] CENTER = {BUST, CHEST, ORB, STATUE, COFFIN, SAFE, GOLDEN_IDOL, ARMOR, THRONE, DRAGON_SKULL, SHIP, EGG};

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

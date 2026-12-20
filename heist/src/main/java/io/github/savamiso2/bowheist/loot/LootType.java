package io.github.savamiso2.bowheist.loot;

/** ポーチに入るもの（小物・矢・包帯）。w×h はマス数。 */
public enum LootType {
    COIN("coin", "古銭", 1, 1, 10, 15, Kind.VALUABLE, 1),
    RING("ring", "指輪", 1, 1, 30, 40, Kind.VALUABLE, 1),
    KEY("key", "真鍮の鍵", 1, 1, 18, 24, Kind.VALUABLE, 1),
    GEM("gem", "宝石", 1, 1, 60, 80, Kind.VALUABLE, 1),
    CHALICE("chalice", "聖杯", 1, 2, 45, 60, Kind.VALUABLE, 1),
    SCROLL("scroll", "古文書", 2, 1, 35, 50, Kind.VALUABLE, 1),
    IDOL("idol", "翡翠の像", 1, 2, 65, 80, Kind.VALUABLE, 1),
    CROWN("crown", "王冠", 2, 2, 140, 170, Kind.VALUABLE, 1),
    SHARD("shard", "欠片", 1, 1, 0, 0, Kind.VALUABLE, 1),
    BANDAGE("bandage", "包帯", 1, 1, 0, 0, Kind.BANDAGE, 1),
    ARROW("arrow", "矢", 1, 1, 0, 0, Kind.ARROW, 8),
    ARROW_HEAVY("arrow_heavy", "重矢", 1, 1, 0, 0, Kind.ARROW, 2),
    ARROW_SMOKE("arrow_smoke", "煙矢", 1, 1, 0, 0, Kind.ARROW, 2),
    ARROW_SOUND("arrow_sound", "音矢", 1, 1, 0, 0, Kind.ARROW, 2);

    public enum Kind { VALUABLE, ARROW, BANDAGE }

    public final String id, name;
    public final int w, h, minValue, maxValue, maxStack;
    public final Kind kind;

    LootType(String id, String name, int w, int h, int minValue, int maxValue, Kind kind, int maxStack) {
        this.id = id;
        this.name = name;
        this.w = w;
        this.h = h;
        this.minValue = minValue;
        this.maxValue = maxValue;
        this.kind = kind;
        this.maxStack = maxStack;
    }

    public static LootType byId(String id) {
        for (LootType t : values()) if (t.id.equals(id)) return t;
        return null;
    }

    /** 矢の種類の順番（Qで切り替える順）。 */
    public static final LootType[] ARROWS = {ARROW, ARROW_HEAVY, ARROW_SMOKE, ARROW_SOUND};
    /** 床に置く小物。 */
    public static final LootType[] TREASURE = {COIN, RING, KEY, GEM, CHALICE, SCROLL, IDOL, CROWN};
}

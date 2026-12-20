package io.github.savamiso2.bowheist.loot;

/** 抱えて運ぶ大物。hp は矢何本で壊れるか。 */
public enum BigType {
    POT("pot", "壺", 4, 150, 200),
    BUST("bust", "胸像", 8, 250, 300),
    CHEST("chest", "宝箱", 6, 300, 400),
    PAINTING("painting", "絵画", 3, 200, 260);

    public final String id, name;
    public final int hp, minValue, maxValue;

    BigType(String id, String name, int hp, int minValue, int maxValue) {
        this.id = id;
        this.name = name;
        this.hp = hp;
        this.minValue = minValue;
        this.maxValue = maxValue;
    }
}

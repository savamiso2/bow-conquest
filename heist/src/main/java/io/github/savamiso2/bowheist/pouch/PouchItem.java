package io.github.savamiso2.bowheist.pouch;

import io.github.savamiso2.bowheist.loot.LootType;

/** ポーチに入っている1つ。x,y は左上のマス、rot は90度回転。 */
public final class PouchItem {
    public final LootType type;
    public int value;
    public int count;
    public String label;
    public int x, y;
    public boolean rot;

    public PouchItem(LootType type, int value, int count, String label) {
        this.type = type;
        this.value = value;
        this.count = count;
        this.label = label == null ? type.name : label;
    }

    public static PouchItem of(LootType type) {
        return new PouchItem(type, 0, 1, null);
    }

    public int w() { return rot ? type.h : type.w; }
    public int h() { return rot ? type.w : type.h; }
    public boolean square() { return type.w == type.h; }

    public boolean covers(int cx, int cy) {
        return cx >= x && cx < x + w() && cy >= y && cy < y + h();
    }

    public PouchItem copy() {
        PouchItem p = new PouchItem(type, value, count, label);
        p.x = x;
        p.y = y;
        p.rot = rot;
        return p;
    }

    /** 表示名。矢なら本数、宝なら値段つき。 */
    public String display() {
        return switch (type.kind) {
            case ARROW -> label + " ×" + count;
            case BANDAGE -> label;
            case VALUABLE -> label + "  " + value;
        };
    }
}

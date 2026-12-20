package io.github.savamiso2.bowheist.pouch;

import io.github.savamiso2.bowheist.loot.LootType;

import java.util.ArrayList;
import java.util.List;

/** 6列×4段（拡張で5段）の格子。アイテムは形を持ち、重ならないように置く。 */
public final class Pouch {
    public static final int COLS = 6;
    public int rows = 4;
    public final List<PouchItem> items = new ArrayList<>();

    public PouchItem at(int x, int y) {
        for (PouchItem p : items) if (p.covers(x, y)) return p;
        return null;
    }

    public boolean fits(int w, int h, int x, int y, PouchItem ignore) {
        if (x < 0 || y < 0 || x + w > COLS || y + h > rows) return false;
        for (PouchItem p : items) {
            if (p == ignore) continue;
            if (x < p.x + p.w() && x + w > p.x && y < p.y + p.h() && y + h > p.y) return false;
        }
        return true;
    }

    /** 空いている所に入れる（回転も試す）。矢は同じ種類の束に足してから。入らなかった数を返す。 */
    public int add(PouchItem item) {
        if (item.type.kind == LootType.Kind.ARROW) {
            for (PouchItem p : items) {
                if (item.count <= 0) break;
                if (p.type == item.type && p.count < p.type.maxStack) {
                    int n = Math.min(item.count, p.type.maxStack - p.count);
                    p.count += n;
                    item.count -= n;
                }
            }
            while (item.count > 0) {
                PouchItem bundle = new PouchItem(item.type, 0, Math.min(item.count, item.type.maxStack), item.label);
                if (!place(bundle)) return item.count;
                item.count -= bundle.count;
            }
            return 0;
        }
        return place(item) ? 0 : item.count;
    }

    /** 1つを空き場所に置く。 */
    public boolean place(PouchItem item) {
        for (int pass = 0; pass < 2; pass++) {
            item.rot = pass == 1;
            if (pass == 1 && item.square()) break;
            for (int y = 0; y < rows; y++) {
                for (int x = 0; x < COLS; x++) {
                    if (fits(item.w(), item.h(), x, y, null)) {
                        item.x = x;
                        item.y = y;
                        items.add(item);
                        return true;
                    }
                }
            }
        }
        item.rot = false;
        return false;
    }

    public boolean canAdd(LootType type, int count) {
        Pouch test = copy();
        return test.add(new PouchItem(type, 0, count, null)) == 0;
    }

    public Pouch copy() {
        Pouch p = new Pouch();
        p.rows = rows;
        for (PouchItem i : items) p.items.add(i.copy());
        return p;
    }

    public int count(LootType type) {
        int n = 0;
        for (PouchItem p : items) if (p.type == type) n += p.count;
        return n;
    }

    /** 矢などを n 個使う。足りなければ何もしないで false。 */
    public boolean take(LootType type, int n) {
        if (count(type) < n) return false;
        for (int i = items.size() - 1; i >= 0 && n > 0; i--) {
            PouchItem p = items.get(i);
            if (p.type != type) continue;
            int k = Math.min(n, p.count);
            p.count -= k;
            n -= k;
            if (p.count <= 0) items.remove(i);
        }
        return true;
    }

    public int value() {
        int v = 0;
        for (PouchItem p : items) if (p.type.kind == LootType.Kind.VALUABLE) v += p.value;
        return v;
    }

    public int usedCells() {
        int n = 0;
        for (PouchItem p : items) n += p.w() * p.h();
        return n;
    }

    /** 宝だけ取り出して返す（金庫に入れる時）。 */
    public List<PouchItem> takeValuables() {
        List<PouchItem> out = new ArrayList<>();
        items.removeIf(p -> {
            if (p.type.kind != LootType.Kind.VALUABLE) return false;
            out.add(p);
            return true;
        });
        return out;
    }

    /** 初期装備: 矢24本。 */
    public void starter() {
        items.clear();
        add(new PouchItem(LootType.ARROW, 0, 24, null));
    }
}

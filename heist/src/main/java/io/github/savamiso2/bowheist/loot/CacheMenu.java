package io.github.savamiso2.bowheist.loot;

import io.github.savamiso2.bowheist.game.Raider;
import io.github.savamiso2.bowheist.hud.Glyph;
import io.github.savamiso2.bowheist.pouch.PouchItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Lidded;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * チェスト・樽をあさる画面。開いている間、中身が1つずつ見えてくる（見えるまでは「？」）。
 * 見えた物をクリックするとポーチへ。中身は箱ごとに共有で、先に取った人の物。
 */
public final class CacheMenu implements InventoryHolder {
    /** 1つ見えるまでの tick。 */
    public static final int REVEAL_TICKS = 14;
    private static final int[] SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};

    /** 1つの箱の中身。 */
    public static final class Cache {
        public final Location block;
        public final List<PouchItem> items = new ArrayList<>();
        /** 見えている数（items の先頭からこの数だけ見える）。 */
        public int revealed;
        public int progress;
        public final List<CacheMenu> viewers = new ArrayList<>();

        public Cache(Location block) {
            this.block = block;
        }

        public boolean done() {
            return revealed >= items.size();
        }

        /** 誰かが開いている間に毎 tick 呼ぶ。1つ見えたら true。 */
        public boolean tick() {
            if (viewers.isEmpty() || done()) return false;
            if (++progress < REVEAL_TICKS) return false;
            progress = 0;
            revealed++;
            return true;
        }

        void lid(boolean open) {
            Block b = block.getBlock();
            BlockState st = b.getState(false);
            if (st instanceof Lidded l) {
                if (open) l.open();
                else l.close();
            }
        }
    }

    private final Cache cache;
    private final Raider raider;
    private final Inventory inv;

    private CacheMenu(Cache cache, Raider raider) {
        this.cache = cache;
        this.raider = raider;
        this.inv = Bukkit.createInventory(this, 54, Glyph.guiTitle(Glyph.SHOP, Component.text("あさる")));
    }

    @Override
    public Inventory getInventory() {
        return inv;
    }

    public Cache cache() {
        return cache;
    }

    public Raider raider() {
        return raider;
    }

    public static void open(Player p, Raider r, Cache c) {
        CacheMenu m = new CacheMenu(c, r);
        c.viewers.add(m);
        if (c.viewers.size() == 1) c.lid(true);
        m.render();
        p.openInventory(m.inv);
        p.playSound(c.block.clone().add(0.5, 0.5, 0.5), Sound.BLOCK_CHEST_OPEN, 0.6f, 1.1f);
    }

    public void closed() {
        cache.viewers.remove(this);
        if (cache.viewers.isEmpty()) {
            cache.lid(false);
            cache.progress = 0;
        }
    }

    public void render() {
        inv.clear();
        for (int i = 0; i < cache.items.size() && i < SLOTS.length; i++) {
            PouchItem it = cache.items.get(i);
            ItemStack st;
            if (i < cache.revealed) {
                List<Component> lore = new ArrayList<>();
                lore.add(Items.plain(it.type.w + "×" + it.type.h + "マス", Items.MUTED));
                lore.add(Items.plain("クリックでポーチへ", NamedTextColor.GREEN));
                st = Items.button("loot/" + it.type.id, Items.plain(it.display(), Items.GOLD), lore, "take:" + i);
                if (it.type.kind == LootType.Kind.ARROW) st.setAmount(Math.max(1, Math.min(99, it.count)));
            } else {
                boolean next = i == cache.revealed;
                st = Items.button("ui/unknown", Items.plain(next ? "あさっています…" : "？", Items.MUTED), null, "unknown");
            }
            inv.setItem(SLOTS[i], st);
        }
        if (cache.items.isEmpty()) {
            inv.setItem(22, Items.button("ui/unknown", Items.plain("空っぽ", Items.MUTED), null, "empty"));
        }
    }

    /** 見えている物をポーチへ。入ったら true。 */
    public boolean take(Player p, int slot) {
        int idx = -1;
        for (int i = 0; i < SLOTS.length; i++) if (SLOTS[i] == slot) idx = i;
        if (idx < 0 || idx >= cache.revealed || idx >= cache.items.size()) return false;
        PouchItem it = cache.items.get(idx);
        PouchItem copy = new PouchItem(it.type, it.value, it.count, it.label);
        int left = raider.pouch.add(copy);
        if (left == it.count) {
            p.sendActionBar(Component.text("ポーチに入りません（F で整理）", NamedTextColor.RED));
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.6f, 1f);
            return false;
        }
        if (left > 0) {
            it.count = left;
        } else {
            cache.items.remove(idx);
            cache.revealed--;
        }
        p.playSound(p.getLocation(), Sound.ITEM_BUNDLE_INSERT, 0.7f, 1.2f);
        for (CacheMenu m : new ArrayList<>(cache.viewers)) m.render();
        return true;
    }

    public static CacheMenu of(Inventory inv) {
        return inv != null && inv.getHolder(false) instanceof CacheMenu m ? m : null;
    }
}

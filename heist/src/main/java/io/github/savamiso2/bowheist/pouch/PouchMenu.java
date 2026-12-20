package io.github.savamiso2.bowheist.pouch;

import io.github.savamiso2.bowheist.game.Raider;
import io.github.savamiso2.bowheist.hud.Glyph;
import io.github.savamiso2.bowheist.loot.Items;
import io.github.savamiso2.bowheist.loot.LootType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * ポーチ画面（チェスト6段）。左の6列×4〜5段が格子、右に情報、右下が「捨てる」。
 * 左クリックで選ぶ→置きたいマスを左クリックで移動、右クリックで回転（包帯は使う）。
 */
public final class PouchMenu implements InventoryHolder {
    public static final int DROP_SLOT = 53;
    private final Raider raider;
    private final Inventory inv;

    /** 捨てる・使う時の処理は呼び出し側（試合）に任せる。 */
    public interface Actions {
        void drop(Player p, Raider r, PouchItem item);
        void useBandage(Player p, Raider r, PouchItem item);
    }

    private PouchMenu(Raider r) {
        this.raider = r;
        char bg = r.pouch.rows >= 5 ? Glyph.POUCH5 : Glyph.POUCH4;
        this.inv = Bukkit.createInventory(this, 54, Glyph.guiTitle(bg, Component.text("ポーチ")));
    }

    @Override
    public Inventory getInventory() {
        return inv;
    }

    public Raider raider() {
        return raider;
    }

    public static void open(Player p, Raider r) {
        r.selected = null;
        PouchMenu m = new PouchMenu(r);
        m.render();
        p.openInventory(m.inv);
        p.playSound(p.getLocation(), Sound.ITEM_BUNDLE_INSERT, 0.8f, 1.1f);
    }

    public void render() {
        inv.clear();
        Pouch pouch = raider.pouch;
        for (PouchItem it : pouch.items) {
            for (int dy = 0; dy < it.h(); dy++) {
                for (int dx = 0; dx < it.w(); dx++) {
                    inv.setItem((it.y + dy) * 9 + it.x + dx, Items.tile(it, dx, dy, it == raider.selected));
                }
            }
        }
        inv.setItem(7, Items.button("loot/coin", Items.plain("持ち物の価値  " + Glyph.money(pouch.value()), Items.GOLD),
                List.of(Items.plain("出口から持ち帰ると金庫に入る", Items.MUTED)), "info"));
        inv.setItem(8, Items.button("loot/arrow", Items.plain("矢", NamedTextColor.WHITE), List.of(
                Items.plain("普通 " + pouch.count(LootType.ARROW) + "  重 " + pouch.count(LootType.ARROW_HEAVY), Items.MUTED),
                Items.plain("煙 " + pouch.count(LootType.ARROW_SMOKE) + "  音 " + pouch.count(LootType.ARROW_SOUND), Items.MUTED)), "info"));
        inv.setItem(16, Items.button("ui/pouch", Items.plain("使用 " + pouch.usedCells() + " / " + Pouch.COLS * pouch.rows + " マス", NamedTextColor.WHITE),
                null, "info"));
        if (raider.selected != null) {
            inv.setItem(DROP_SLOT, Items.button("ui/bag", Items.plain("選んだ物を足元に捨てる", NamedTextColor.RED),
                    List.of(Items.plain(raider.selected.display(), Items.MUTED)), "drop"));
        }
    }

    public void click(Player p, int slot, ClickType type, Actions actions) {
        Pouch pouch = raider.pouch;
        if (slot == DROP_SLOT && raider.selected != null) {
            PouchItem s = raider.selected;
            pouch.items.remove(s);
            raider.selected = null;
            actions.drop(p, raider, s);
            render();
            return;
        }
        int col = slot % 9, row = slot / 9;
        if (col >= Pouch.COLS || row >= pouch.rows) return;
        PouchItem under = pouch.at(col, row);
        PouchItem sel = raider.selected;
        if (type.isRightClick()) {
            PouchItem target = under != null ? under : sel;
            if (target == null) return;
            if (target.type.kind == LootType.Kind.BANDAGE) {
                pouch.items.remove(target);
                if (raider.selected == target) raider.selected = null;
                actions.useBandage(p, raider, target);
            } else if (!target.square()) {
                if (pouch.fits(target.h(), target.w(), target.x, target.y, target)) {
                    target.rot = !target.rot;
                    p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.4f, 1.6f);
                } else {
                    p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.7f);
                }
            }
            render();
            return;
        }
        if (sel == null) {
            if (under != null) {
                raider.selected = under;
                p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.4f, 1.2f);
            }
        } else if (under != null && under != sel) {
            // 同じ種類の矢なら束を合わせる
            if (under.type == sel.type && sel.type.kind == LootType.Kind.ARROW && under.count < under.type.maxStack) {
                int n = Math.min(sel.count, under.type.maxStack - under.count);
                under.count += n;
                sel.count -= n;
                if (sel.count <= 0) {
                    pouch.items.remove(sel);
                    raider.selected = null;
                }
            } else {
                raider.selected = under;
            }
        } else {
            // 空きマス（または自分の上）へ移動
            if (pouch.fits(sel.w(), sel.h(), col, row, sel)) {
                sel.x = col;
                sel.y = row;
                raider.selected = null;
                p.playSound(p.getLocation(), Sound.ITEM_BUNDLE_DROP_CONTENTS, 0.5f, 1.4f);
            } else {
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.7f);
            }
        }
        render();
    }

    public static PouchMenu of(Inventory inv) {
        return inv != null && inv.getHolder(false) instanceof PouchMenu m ? m : null;
    }

}

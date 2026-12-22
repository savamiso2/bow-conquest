package io.github.savamiso2.bowheist.game;

import io.github.savamiso2.bowheist.hud.Glyph;
import io.github.savamiso2.bowheist.loot.Items;
import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** ラウンド前の装備選択。特殊矢を2種類選ぶ（各2本）。全員同じ条件。 */
public final class LoadoutMenu implements InventoryHolder {
    private static final int[] SLOTS = {11, 12, 13, 14, 15};
    private final Raider raider;
    private final Inventory inv;

    private LoadoutMenu(Raider r) {
        this.raider = r;
        this.inv = Bukkit.createInventory(this, 54, Glyph.guiTitle(Glyph.SHOP, Component.text("特殊矢を2つ選ぶ（各2本）")));
    }

    @Override
    public Inventory getInventory() {
        return inv;
    }

    public static void open(Player p, Raider r) {
        LoadoutMenu m = new LoadoutMenu(r);
        m.render();
        p.openInventory(m.inv);
    }

    public void render() {
        inv.clear();
        for (int i = 0; i < Arrow.SPECIAL.length; i++) {
            Arrow a = Arrow.SPECIAL[i];
            boolean on = raider.loadout.contains(a);
            ItemStack it = Items.button("loot/" + a.id, Items.plain(a.name, on ? Items.GOLD : NamedTextColor.WHITE), List.of(
                    Items.plain(a.desc, Items.MUTED),
                    Items.plain(on ? "選択中（クリックで外す）" : "クリックで選ぶ", on ? NamedTextColor.GREEN : NamedTextColor.GRAY)), "pick:" + a.id);
            if (on) it.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
            inv.setItem(SLOTS[i], it);
        }
        inv.setItem(31, Items.button("loot/arrow", Items.plain("普通の矢（無限）", NamedTextColor.WHITE), List.of(
                Items.plain(Raider.MAG + "本撃つと" + Match.RELOAD_TICKS / 20.0 + "秒のリロード。F で途中でもリロード", Items.MUTED)), "info"));
    }

    public void click(Player p, int slot) {
        for (int i = 0; i < SLOTS.length; i++) {
            if (SLOTS[i] != slot) continue;
            Arrow a = Arrow.SPECIAL[i];
            if (raider.loadout.contains(a)) raider.loadout.remove(a);
            else {
                if (raider.loadout.size() >= 2) raider.loadout.removeFirst();
                raider.loadout.add(a);
            }
            p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.3f);
            render();
        }
    }

    public static LoadoutMenu of(Inventory inv) {
        return inv != null && inv.getHolder(false) instanceof LoadoutMenu m ? m : null;
    }
}

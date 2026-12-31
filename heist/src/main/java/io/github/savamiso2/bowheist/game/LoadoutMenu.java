package io.github.savamiso2.bowheist.game;

import io.github.savamiso2.bowheist.hud.Glyph;
import io.github.savamiso2.bowheist.loot.Items;
import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import io.github.savamiso2.bowheist.hud.Sfx;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** ラウンド前の装備選択。特殊矢を2種類選ぶ（各2本）。上に札が5枚、下に選んだ2種類。絵は tools/menu_art.py。 */
public final class LoadoutMenu implements InventoryHolder {
    /** 選んだ2種類を並べるマス。 */
    private static final int[] CHOSEN = {39, 41};
    private final Raider raider;
    private final Inventory inv;

    private LoadoutMenu(Raider r) {
        this.raider = r;
        this.inv = Bukkit.createInventory(this, 54, Glyph.guiTitle(Glyph.SHOP, Component.text("特殊矢")));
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
        for (int slot = 0; slot < 27; slot++) {
            int i = card(slot);
            Arrow a = Arrow.SPECIAL[i];
            // 札の絵は真ん中の1マスから大きく描く。ほかのマスは見えないが、重ねれば説明が出て、押せる
            inv.setItem(slot, button(slot == 9 + i * 2 ? "ui/pick/" + a.id + (raider.loadout.contains(a) ? "_on" : "_off") : "ui/blank", a));
        }
        for (int i = 0; i < CHOSEN.length; i++) {
            Arrow a = i < raider.loadout.size() ? raider.loadout.get(i) : null;
            if (a != null) inv.setItem(CHOSEN[i], button("ui/chosen/" + a.id, a));
            else {
                ItemStack none = Items.button("ui/chosen/none", Component.empty(), null, "none");
                none.setData(DataComponentTypes.TOOLTIP_DISPLAY, io.papermc.paper.datacomponent.item.TooltipDisplay.tooltipDisplay().hideTooltip(true).build());
                inv.setItem(CHOSEN[i], none);
            }
        }
    }

    private static ItemStack button(String model, Arrow a) {
        return Items.button(model, Items.plain(a.name, Items.GOLD), List.of(Items.plain(a.desc, Items.MUTED)), "pick:" + a.id);
    }

    /** そのマスにある札の番号（9列を5枚で分ける）。 */
    private static int card(int slot) {
        return new int[]{0, 0, 1, 1, 2, 3, 3, 4, 4}[slot % 9];
    }

    public void click(Player p, int slot) {
        Arrow a = null;
        if (slot >= 0 && slot < 27) a = Arrow.SPECIAL[card(slot)];
        else for (int i = 0; i < CHOSEN.length; i++) if (CHOSEN[i] == slot && i < raider.loadout.size()) a = raider.loadout.get(i);
        if (a == null) return;
        if (raider.loadout.contains(a)) raider.loadout.remove(a);
        else {
            if (raider.loadout.size() >= 2) raider.loadout.removeFirst();
            raider.loadout.add(a);
        }
        Sfx.to(p, "select", 0.7, 1);
        render();
    }

    public static LoadoutMenu of(Inventory inv) {
        return inv != null && inv.getHolder(false) instanceof LoadoutMenu m ? m : null;
    }
}

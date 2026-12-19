package io.github.savamiso2.bowconquest.gui;

import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.arcana.Arcana;
import io.github.savamiso2.bowconquest.skill.Skill;
import io.github.savamiso2.bowconquest.util.Keys;
import io.github.savamiso2.bowconquest.util.Text;
import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

/** 試合で配るアイテム。models.enabled ならアイテムモデルを差し替えられるようにする。 */
public final class Items {
    private final BowConquestPlugin plugin;

    public Items(BowConquestPlugin plugin) {
        this.plugin = plugin;
    }

    private ItemStack tag(ItemStack it, String id, String model) {
        it.editMeta(m -> {
            m.getPersistentDataContainer().set(Keys.GAME_ITEM, PersistentDataType.STRING, id);
            m.addItemFlags(ItemFlag.values());
        });
        if (plugin.settings().modelsEnabled && model != null) {
            it.setData(DataComponentTypes.ITEM_MODEL, Key.key(plugin.settings().modelNamespace, model));
        }
        return it;
    }

    public static boolean isGameItem(ItemStack it) {
        return it != null && it.hasItemMeta() && it.getItemMeta().getPersistentDataContainer().has(Keys.GAME_ITEM);
    }

    public ItemStack bow() {
        ItemStack it = new ItemStack(Material.BOW);
        it.editMeta(m -> {
            m.itemName(Component.text("共通の弓", NamedTextColor.WHITE));
            m.setUnbreakable(true);
            m.lore(List.of(Text.c("右クリックで引いて撃つ", NamedTextColor.GRAY)));
        });
        return tag(it, "bow", "bow");
    }

    public ItemStack skillIcon(Skill s, String key) {
        if (s == null) return filler();
        ItemStack it = new ItemStack(s.icon);
        it.editMeta(m -> {
            m.itemName(Component.text("[" + key + "] " + s.name, NamedTextColor.AQUA));
            List<Component> lore = new ArrayList<>();
            lore.add(Text.c(s.description, NamedTextColor.GRAY));
            if (s.cooldownTicks > 0) lore.add(Text.c("クールダウン " + (s.cooldownTicks / 20.0) + "秒", NamedTextColor.DARK_GRAY));
            if (s.kind == Skill.Kind.ARROW) lore.add(Text.c("次に撃つ矢に乗る", NamedTextColor.DARK_AQUA));
            m.lore(lore);
        });
        return tag(it, "skill:" + s.id, "skill/" + s.id);
    }

    public ItemStack filler() {
        ItemStack it = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        it.editMeta(m -> m.itemName(Component.text(" ")));
        it.setData(DataComponentTypes.TOOLTIP_DISPLAY, io.papermc.paper.datacomponent.item.TooltipDisplay.tooltipDisplay().hideTooltip(true).build());
        return tag(it, "filler", "ui/empty");
    }

    public ItemStack characterCard(Arcana a) {
        if (a == null) return filler();
        ItemStack it = new ItemStack(a.icon);
        it.editMeta(m -> {
            m.itemName(Component.text(a.title(), a.role.color));
            m.lore(List.of(Text.c(a.role.label, a.role.color), Text.c(a.flavor, NamedTextColor.GRAY)));
        });
        return tag(it, "card:" + a.id(), "card/" + a.id());
    }
}

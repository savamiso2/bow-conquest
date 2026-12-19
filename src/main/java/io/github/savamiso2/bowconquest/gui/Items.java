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
        tag(it, "skill:" + s.id, "skill/" + s.id);
        if (plugin.settings().modelsEnabled) {
            // クールダウンの白い掃引表示を使うため、スロットごとのグループにする
            it.setData(DataComponentTypes.USE_COOLDOWN, io.papermc.paper.datacomponent.item.UseCooldown.useCooldown(1f)
                    .cooldownGroup(slotGroup(key)).build());
        }
        return it;
    }

    public static Key slotGroup(String key) {
        return Key.key("bowconquest", "slot_" + Integer.toHexString(key.hashCode()));
    }

    /**
     * ホットバーのスキル表示を、内部の値（クールダウン・装填・ウルト）から描き直す。
     * 状態が変わったときだけアイテムを書き換える。
     */
    public void refreshSlots(io.github.savamiso2.bowconquest.game.GamePlayer gp, org.bukkit.entity.Player p, int now) {
        if (!plugin.settings().modelsEnabled || gp.arcana == null) return;
        String[] keys = {"左クリック", "Q", "F（ウルト）"};
        for (int i = 0; i < 3; i++) {
            ItemStack it = p.getInventory().getItem(i + 1);
            if (it == null || !isGameItem(it)) continue;
            boolean active;
            float value = 0f;
            String state;
            if (i < 2) {
                Skill s = plugin.skills().get(i == 0 ? gp.arcana.skill1 : gp.arcana.skill2);
                active = s != null && gp.armed == s && !gp.armedIsUlt;
                int left = gp.cooldownUntil[i] - now;
                state = active ? "on" : left > 0 ? "cd" + gp.cooldownUntil[i] : "ready";
                if (!state.equals(gp.slotState[i]) && left > 0 && !active) {
                    p.setCooldown(slotGroup(keys[i]), left);
                }
            } else {
                active = (gp.armed != null && gp.armedIsUlt) || gp.lightShots > 0;
                value = (float) Math.min(1.0, gp.ult / plugin.settings().ultNeeded);
                int step = value >= 1f ? 8 : (int) Math.floor(value * 8);
                state = active ? "on" : "f" + step;
                value = step / 8f;
            }
            if (state.equals(gp.slotState[i])) continue;
            gp.slotState[i] = state;
            it.setData(DataComponentTypes.CUSTOM_MODEL_DATA, io.papermc.paper.datacomponent.item.CustomModelData.customModelData()
                    .addFlag(active).addFloat(value).build());
            p.getInventory().setItem(i + 1, it);
        }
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

package io.github.savamiso2.bowheist.loot;

import io.github.savamiso2.bowheist.K;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.CustomModelData;
import io.papermc.paper.datacomponent.item.ItemLore;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.UUID;

/** アイテムの作り方をまとめたところ。 */
public final class Items {
    private Items() {}

    public static final TextColor GOLD = TextColor.color(0xF2C14E);
    public static final TextColor MUTED = TextColor.color(0xB8A99A);

    public static Component plain(String s, TextColor c) {
        return Component.text(s, c).decoration(TextDecoration.ITALIC, false);
    }

    private static ItemStack base(Material m, String model, Component name) {
        ItemStack it = ItemStack.of(m);
        it.setData(DataComponentTypes.ITEM_MODEL, K.model(model));
        it.setData(DataComponentTypes.CUSTOM_NAME, name);
        it.setData(DataComponentTypes.MAX_STACK_SIZE, 99);
        return it;
    }

    /** 床に落ちている破片（歩いて拾う）。 */
    public static ItemStack shard(int value, String label) {
        ItemStack it = base(Material.PAPER, "loot/shard", plain(label + "  $" + value, GOLD));
        it.editPersistentDataContainer(pdc -> {
            pdc.set(K.TYPE, PersistentDataType.STRING, "shard");
            pdc.set(K.VALUE, PersistentDataType.INTEGER, value);
        });
        return it;
    }

    /** 破片なら価値、違えば -1。 */
    public static int shardValue(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return -1;
        var pdc = it.getPersistentDataContainer();
        if (!"shard".equals(pdc.get(K.TYPE, PersistentDataType.STRING))) return -1;
        return pdc.getOrDefault(K.VALUE, PersistentDataType.INTEGER, 0);
    }

    public static ItemStack bow() {
        ItemStack it = ItemStack.of(Material.BOW);
        it.setData(DataComponentTypes.CUSTOM_NAME, plain("弓", NamedTextColor.WHITE));
        it.setData(DataComponentTypes.UNBREAKABLE);
        it.setData(DataComponentTypes.LORE, ItemLore.lore(List.of(
                plain("Q: 矢の種類を切り替え  F: リロード（普通の矢は無限、6本ごと）", MUTED),
                plain("戦利品に左クリック: 掴む / シフト+左クリック: 降ろす / 掴んだまま右クリック: 投げる", MUTED))));
        return it;
    }

    public static ItemStack bandage() {
        ItemStack it = base(Material.PAPER, "loot/bandage", plain("包帯（右クリックで体力+8）", GOLD));
        it.editPersistentDataContainer(pdc -> pdc.set(K.UI, PersistentDataType.STRING, "bandage"));
        return it;
    }

    /** 倒れた人の頭（その人の顔）。 */
    public static ItemStack head(UUID owner) {
        ItemStack it = ItemStack.of(Material.PLAYER_HEAD);
        if (owner != null) it.setData(DataComponentTypes.PROFILE, ResolvableProfile.resolvableProfile().uuid(owner).build());
        return it;
    }

    public static ItemStack arrows(int n) {
        ItemStack it = ItemStack.of(Material.ARROW, Math.max(1, Math.min(64, n)));
        it.editPersistentDataContainer(pdc -> pdc.set(K.UI, PersistentDataType.STRING, "arrows"));
        return it;
    }

    public static ItemStack button(String model, Component name, List<Component> lore, String id) {
        ItemStack it = base(Material.PAPER, model, name);
        if (lore != null) it.setData(DataComponentTypes.LORE, ItemLore.lore(lore));
        it.editPersistentDataContainer(pdc -> pdc.set(K.UI, PersistentDataType.STRING, id));
        return it;
    }

    public static ItemStack big(BigType type, int stage) {
        ItemStack it = base(Material.PAPER, "big/" + type.id, plain(type.name, GOLD));
        it.setData(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData().addFloat(stage).build());
        return it;
    }

    /** 搬入口の光の柱（red / blue / next）。 */
    public static ItemStack beam(String kind) {
        return base(Material.PAPER, "pad/" + kind, Component.empty());
    }

    /** 掴む光の帯（red / blue、綱引き中は _tug）。 */
    static ItemStack band(String kind) {
        return base(Material.PAPER, "grab/" + kind, Component.empty());
    }

    public static String ui(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        return it.getPersistentDataContainer().get(K.UI, PersistentDataType.STRING);
    }
}

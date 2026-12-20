package io.github.savamiso2.bowheist.loot;

import io.github.savamiso2.bowheist.K;
import io.github.savamiso2.bowheist.pouch.PouchItem;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Consumable;
import io.papermc.paper.datacomponent.item.CustomModelData;
import io.papermc.paper.datacomponent.item.ItemLore;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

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

    /** 地面に落ちている小物（拾うとポーチへ）。 */
    public static ItemStack ground(PouchItem p) {
        ItemStack it = base(Material.PAPER, "loot/" + p.type.id, plain(p.display(), GOLD));
        it.editPersistentDataContainer(pdc -> write(pdc, p));
        return it;
    }

    public static void write(PersistentDataContainer pdc, PouchItem p) {
        pdc.set(K.TYPE, PersistentDataType.STRING, p.type.id);
        pdc.set(K.VALUE, PersistentDataType.INTEGER, p.value);
        pdc.set(K.COUNT, PersistentDataType.INTEGER, p.count);
        pdc.set(K.LABEL, PersistentDataType.STRING, p.label);
    }

    public static PouchItem read(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        var pdc = it.getPersistentDataContainer();
        String id = pdc.get(K.TYPE, PersistentDataType.STRING);
        if (id == null) return null;
        LootType t = LootType.byId(id);
        if (t == null) return null;
        return new PouchItem(t, pdc.getOrDefault(K.VALUE, PersistentDataType.INTEGER, 0),
                pdc.getOrDefault(K.COUNT, PersistentDataType.INTEGER, 1),
                pdc.getOrDefault(K.LABEL, PersistentDataType.STRING, t.name));
    }

    /** ポーチ画面の1マス。tile は "r0_1_0" のような切り出し位置。 */
    public static ItemStack tile(PouchItem p, int tx, int ty, boolean selected) {
        ItemStack it = base(Material.PAPER, "loot/" + p.type.id, plain(p.display(), GOLD));
        it.setData(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData()
                .addString("r" + (p.rot ? 1 : 0) + "_" + tx + "_" + ty).build());
        String hint = switch (p.type.kind) {
            case BANDAGE -> "右クリックで使う（体力+8）";
            case ARROW -> "左クリックで選ぶ → 置きたいマスをクリック";
            case VALUABLE -> p.square() ? "左クリックで選ぶ → 置きたいマスをクリック" : "右クリックで回す";
        };
        it.setData(DataComponentTypes.LORE, ItemLore.lore(List.of(
                plain(p.type.w + "×" + p.type.h + "マス", MUTED), plain(hint, MUTED))));
        if (p.type.kind == LootType.Kind.ARROW && p.count > 1) it.setAmount(p.count);
        if (selected) it.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        return it;
    }

    public static ItemStack bow() {
        ItemStack it = ItemStack.of(Material.BOW);
        it.setData(DataComponentTypes.CUSTOM_NAME, plain("弓", NamedTextColor.WHITE));
        it.setData(DataComponentTypes.UNBREAKABLE);
        it.setData(DataComponentTypes.LORE, ItemLore.lore(List.of(plain("Q: 矢の種類を切り替え", MUTED),
                plain("F: ポーチを開く", MUTED))));
        return it;
    }

    public static ItemStack pouch() {
        ItemStack it = base(Material.PAPER, "ui/pouch", plain("ポーチ（右クリック / F）", GOLD));
        it.editPersistentDataContainer(pdc -> pdc.set(K.UI, PersistentDataType.STRING, "pouch"));
        return it;
    }

    /** 大物を掴む手。持って右クリック長押しの間だけ掴む（移動は遅くならないようにする）。 */
    public static ItemStack hands() {
        ItemStack it = base(Material.PAPER, "ui/hand", plain("手（右クリック長押しで掴む）", GOLD));
        it.setData(DataComponentTypes.CONSUMABLE, Consumable.consumable()
                .consumeSeconds(3600f).animation(ItemUseAnimation.NONE).hasConsumeParticles(false).build());
        it.setData(DataComponentTypes.USE_EFFECTS, io.papermc.paper.datacomponent.item.UseEffects.useEffects()
                .canSprint(true).speedMultiplier(1.0f).interactVibrations(false).build());
        it.setData(DataComponentTypes.LORE, ItemLore.lore(List.of(
                plain("大物に向けて右クリック長押し: 掴む（離すと落とす）", MUTED),
                plain("振りながら離す: 勢いで飛ぶ", MUTED),
                plain("掴んだまま左クリック: 投げる", MUTED),
                plain("重い物は2人で掴むと持ち上がる", MUTED))));
        it.editPersistentDataContainer(pdc -> pdc.set(K.UI, PersistentDataType.STRING, "hands"));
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

    public static String ui(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        return it.getPersistentDataContainer().get(K.UI, PersistentDataType.STRING);
    }
}

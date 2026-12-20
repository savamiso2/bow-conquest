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
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.List;
import java.util.function.IntSupplier;

/** 階と階の間のショップ。代金はチームの金庫から出る（＝得点が減る）。 */
public final class ShopMenu implements InventoryHolder {
    public record Offer(String id, String model, String name, LootType type, int count, int price, String note) {}

    public static final List<Offer> OFFERS = List.of(
            new Offer("arrow", "loot/arrow", "矢 8本", LootType.ARROW, 8, 20, "1マス"),
            new Offer("heavy", "loot/arrow_heavy", "重矢 2本", LootType.ARROW_HEAVY, 2, 40, "大物によく効く（耐久-3）"),
            new Offer("smoke", "loot/arrow_smoke", "煙矢 2本", LootType.ARROW_SMOKE, 2, 30, "当たった所に煙。運び役を隠す"),
            new Offer("sound", "loot/arrow_sound", "音矢 2本", LootType.ARROW_SOUND, 2, 30, "当たった所の近く8マスの敵を3秒光らせる"),
            new Offer("bandage", "loot/bandage", "包帯", LootType.BANDAGE, 1, 25, "ポーチで右クリック: 体力+8"),
            new Offer("expand", "ui/pouch", "ポーチ拡張", null, 0, 60, "6×4 → 6×5（この試合の間）"));
    private static final int[] SLOTS = {10, 11, 12, 13, 14, 16};

    private final Raider raider;
    private final Inventory inv;
    private final IntSupplier vault;

    public interface Buyer {
        /** 金庫から払えたら true。 */
        boolean pay(Raider r, int price);
    }

    private ShopMenu(Raider r, IntSupplier vault) {
        this.raider = r;
        this.vault = vault;
        this.inv = Bukkit.createInventory(this, 54, Glyph.guiTitle(Glyph.SHOP, Component.text("ショップ  （代金はチームの金庫から）")));
    }

    @Override
    public Inventory getInventory() {
        return inv;
    }

    public static void open(Player p, Raider r, IntSupplier vault) {
        ShopMenu m = new ShopMenu(r, vault);
        m.render();
        p.openInventory(m.inv);
    }

    public void render() {
        inv.clear();
        for (int i = 0; i < OFFERS.size(); i++) {
            Offer o = OFFERS.get(i);
            boolean done = o.type == null && raider.pouchExpanded;
            inv.setItem(SLOTS[i], Items.button(o.model, Items.plain(o.name + "  " + o.price, Items.GOLD), List.of(
                    Items.plain(o.note, Items.MUTED),
                    Items.plain(done ? "購入済み" : "クリックで買う", done ? NamedTextColor.DARK_GRAY : NamedTextColor.GREEN)), "buy:" + o.id));
        }
        inv.setItem(22, Items.button("loot/coin", Items.plain("チームの金庫  " + Glyph.money(vault.getAsInt()), Items.GOLD),
                List.of(Items.plain("使うとそのぶん得点が減る", Items.MUTED)), "info"));
        inv.setItem(26, Items.button("ui/pouch", Items.plain("ポーチを開く", NamedTextColor.WHITE), null, "pouch"));
    }

    public Offer offerAt(int slot) {
        for (int i = 0; i < SLOTS.length; i++) if (SLOTS[i] == slot) return OFFERS.get(i);
        return null;
    }

    public void buy(Player p, Offer o, Buyer buyer) {
        if (o.type == null) {
            if (raider.pouchExpanded) return;
            if (!buyer.pay(raider, o.price)) {
                fail(p, "金庫が足りません");
                return;
            }
            raider.pouchExpanded = true;
            raider.pouch.rows = 5;
        } else {
            if (!raider.pouch.canAdd(o.type, o.count)) {
                fail(p, "ポーチに入りません");
                return;
            }
            if (!buyer.pay(raider, o.price)) {
                fail(p, "金庫が足りません");
                return;
            }
            raider.pouch.add(new PouchItem(o.type, 0, o.count, null));
        }
        p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_YES, 0.7f, 1.2f);
        render();
    }

    private void fail(Player p, String why) {
        p.sendActionBar(Component.text(why, NamedTextColor.RED));
        p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1f);
    }

    public Raider raider() {
        return raider;
    }

    public static ShopMenu of(Inventory inv) {
        return inv != null && inv.getHolder(false) instanceof ShopMenu m ? m : null;
    }
}

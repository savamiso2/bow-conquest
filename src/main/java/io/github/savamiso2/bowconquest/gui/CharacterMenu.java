package io.github.savamiso2.bowconquest.gui;

import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.arcana.Arcana;
import io.github.savamiso2.bowconquest.game.GamePlayer;
import io.github.savamiso2.bowconquest.hud.GlyphText;
import io.github.savamiso2.bowconquest.hud.Glyphs;
import io.github.savamiso2.bowconquest.skill.Skill;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * キャラ選択。普段はチェスト型の画面（リソースパックの背景付き）で、カードはタロットの番号順に5枚ずつ3段。
 * スペクテイター（復活待ち・途中参加）もチェストで選ぶ。config の visuals.spectator-dialog を true にするとその間だけDialog。
 */
public final class CharacterMenu implements Listener {
    private static final int SIZE = 54;
    private static final int CURRENT_SLOT = 49;
    private static final TextColor PAPER = TextColor.color(0xFFE8C8);
    private static final TextColor GRAY = TextColor.color(0x9A93A6);

    private final BowConquestPlugin plugin;

    public CharacterMenu(BowConquestPlugin plugin) {
        this.plugin = plugin;
    }

    /** この画面の目印（クリックを拾うため）。 */
    private static final class Holder implements InventoryHolder {
        Inventory inv;

        @Override
        public Inventory getInventory() {
            return inv;
        }
    }

    private static int slotOf(int index) {
        return (1 + index / 5) * 9 + 2 + index % 5;
    }

    private static Arcana atSlot(int slot) {
        List<Arcana> order = Arcana.byNumber();
        for (int i = 0; i < order.size(); i++) if (slotOf(i) == slot) return order.get(i);
        return null;
    }

    private boolean art() {
        return plugin.settings().modelsEnabled;
    }

    public void open(Player p) {
        GamePlayer gp = plugin.game().get(p);
        if (gp == null) return;
        if (p.getGameMode() == GameMode.SPECTATOR && plugin.settings().spectatorDialog) {
            openDialog(p, gp);
            return;
        }
        Holder h = new Holder();
        Inventory inv = Bukkit.createInventory(h, SIZE, title(gp));
        h.inv = inv;
        fill(inv, gp);
        p.openInventory(inv);
    }

    public void close(Player p) {
        p.closeDialog();
        if (p.getOpenInventory().getTopInventory().getHolder() instanceof Holder) p.closeInventory();
    }

    private Component title(GamePlayer gp) {
        Component text = Component.text("キャラ選択", PAPER)
                .append(Component.text("  " + gp.team.label + "チーム", gp.team.text));
        if (!art()) return text;
        String bg = Glyphs.PICK_BG;
        int w = GlyphText.width(bg);
        // タイトルは画面の左上から右に8px。背景は左端に合わせて置き、文字の位置に戻してから見出しを書く
        return Component.textOfChildren(
                GlyphText.shift(-8),
                Component.text(bg, NamedTextColor.WHITE).font(GlyphText.UI).shadowColor(ShadowColor.none()),
                GlyphText.shift(-w + 8),
                text);
    }

    private void fill(Inventory inv, GamePlayer gp) {
        inv.clear();
        List<Arcana> order = Arcana.byNumber();
        for (int i = 0; i < order.size(); i++) inv.setItem(slotOf(i), cardItem(order.get(i), gp));
        if (gp.arcana != null) {
            ItemStack cur = cardItem(gp.arcana, gp);
            cur.setData(DataComponentTypes.CUSTOM_NAME, Component.text("選択中: " + gp.arcana.title(), gp.arcana.role.color)
                    .decoration(TextDecoration.ITALIC, false));
            inv.setItem(CURRENT_SLOT, cur);
        }
    }

    private ItemStack cardItem(Arcana a, GamePlayer gp) {
        boolean taken = plugin.game().taken(gp.team, a, gp);
        boolean mine = gp.arcana == a;
        ItemStack it = ItemStack.of(art() ? Material.PAPER : a.icon);
        if (art()) it.setData(DataComponentTypes.ITEM_MODEL,
                Key.key(plugin.settings().modelNamespace, (taken ? "card_dim/" : "card_icon/") + a.id()));
        it.setData(DataComponentTypes.CUSTOM_NAME, Component.text(a.title(), taken ? NamedTextColor.DARK_GRAY : a.role.color)
                .decoration(TextDecoration.ITALIC, false).decoration(TextDecoration.BOLD, mine));
        if (mine) it.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        Skill s1 = plugin.skills().get(a.skill1), s2 = plugin.skills().get(a.skill2), u = plugin.skills().get(a.ult);
        List<Component> lore = new ArrayList<>();
        lore.add(line(a.role.label + "  ・  " + a.flavor, a.role.color));
        lore.add(Component.empty());
        lore.add(line("特性  " + a.passiveName, NamedTextColor.AQUA));
        wrap(lore, a.passiveText, GRAY);
        skillLore(lore, "左クリック", s1, PAPER);
        skillLore(lore, "Q", s2, PAPER);
        skillLore(lore, "F", u, TextColor.color(0xF5C542));
        lore.add(Component.empty());
        if (taken) lore.add(line("味方が選択中", NamedTextColor.RED));
        else if (mine) lore.add(line("選択中", NamedTextColor.GREEN));
        else lore.add(line("クリックで選ぶ", NamedTextColor.GREEN));
        it.setData(DataComponentTypes.LORE, ItemLore.lore(lore));
        return it;
    }

    private void skillLore(List<Component> lore, String key, Skill s, TextColor color) {
        if (s == null) return;
        lore.add(Component.empty());
        Component head = Component.text(key + "  " + s.name, color).decoration(TextDecoration.ITALIC, false);
        if (art()) head = Component.textOfChildren(plugin.glyphHud().inlineSkill(s.id), head).decoration(TextDecoration.ITALIC, false);
        lore.add(head);
        wrap(lore, s.description, GRAY);
    }

    private static Component line(String s, TextColor color) {
        return Component.text(s, color).decoration(TextDecoration.ITALIC, false);
    }

    /** 説明文を22文字ごとに折り返す（ツールチップが横に長くなりすぎないように）。 */
    private static void wrap(List<Component> lore, String text, TextColor color) {
        int n = 22;
        for (int i = 0; i < text.length(); i += n) lore.add(line(text.substring(i, Math.min(text.length(), i + n)), color));
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Holder h)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getRawSlot() < 0 || e.getRawSlot() >= SIZE) return;
        Arcana a = atSlot(e.getRawSlot());
        if (a == null) return;
        GamePlayer gp = plugin.game().get(p);
        if (gp == null) return;
        plugin.game().pick(p, a);
        if (gp.arcana != a) return; // 選べなかった（味方が使用中・自陣の外など）
        // 選択フェーズ中は開いたまま更新（味方の選択も見えるように）。試合中は閉じて出撃
        if (plugin.game().phase() == io.github.savamiso2.bowconquest.game.GameManager.Phase.PICKING) refreshAll();
        else p.closeInventory();
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Holder) e.setCancelled(true);
    }

    /** 開いている全員の画面を描き直す（誰かが選ぶと「味方が選択中」が変わるため）。 */
    public void refreshAll() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            Inventory top = p.getOpenInventory().getTopInventory();
            if (!(top.getHolder() instanceof Holder)) continue;
            GamePlayer gp = plugin.game().get(p);
            if (gp != null) fill(top, gp);
        }
    }

    // ------------------------------------------------------------------ スペクテイター用

    private void openDialog(Player p, GamePlayer gp) {
        List<ActionButton> buttons = new ArrayList<>();
        for (Arcana a : Arcana.byNumber()) {
            boolean taken = plugin.game().taken(gp.team, a, gp);
            boolean mine = gp.arcana == a;
            Component label = Component.text(a.title(), taken ? NamedTextColor.DARK_GRAY : a.role.color)
                    .decoration(TextDecoration.BOLD, mine)
                    .decoration(TextDecoration.STRIKETHROUGH, taken);
            boolean art = art();
            if (art) label = Component.textOfChildren(plugin.glyphHud().card(a.id(), false), label);
            Skill s1 = plugin.skills().get(a.skill1), s2 = plugin.skills().get(a.skill2), u = plugin.skills().get(a.ult);
            Component tip = Component.text(a.title() + "（" + a.role.label + "）", a.role.color)
                    .append(Component.newline()).append(Component.text(a.flavor, NamedTextColor.GRAY))
                    .append(Component.newline()).append(Component.text("特性: " + a.passiveName + " … " + a.passiveText, NamedTextColor.AQUA))
                    .append(Component.newline()).append(art ? plugin.glyphHud().inlineSkill(s1.id) : Component.empty()).append(Component.text("左クリック: " + s1.name + " … " + s1.description, NamedTextColor.WHITE))
                    .append(Component.newline()).append(art ? plugin.glyphHud().inlineSkill(s2.id) : Component.empty()).append(Component.text("Q: " + s2.name + " … " + s2.description, NamedTextColor.WHITE))
                    .append(Component.newline()).append(art ? plugin.glyphHud().inlineSkill(u.id) : Component.empty()).append(Component.text("F: " + u.name + " … " + u.description, NamedTextColor.GOLD))
                    .append(taken ? Component.newline().append(Component.text("味方が選択中", NamedTextColor.RED)) : Component.empty());
            buttons.add(ActionButton.create(label, tip, 110,
                    DialogAction.customClick((view, audience) -> {
                        if (audience instanceof Player pl) plugin.game().pick(pl, a);
                    }, ClickCallback.Options.builder().uses(1).lifetime(Duration.ofMinutes(3)).build())));
        }
        String sub = gp.arcana == null ? "選択中: なし" : "選択中: " + gp.arcana.title();
        Dialog dialog = Dialog.create(b -> b.empty()
                .base(DialogBase.builder(Component.text("キャラ選択 — " + gp.team.label + "チーム", gp.team.text))
                        .canCloseWithEscape(true)
                        .body(List.of(DialogBody.plainMessage(Component.text(
                                "同じキャラは1チーム1人まで。ボタンにカーソルを合わせるとスキルが見られます。\n" + sub, NamedTextColor.GRAY), 330)))
                        .build())
                .type(DialogType.multiAction(buttons, null, 3)));
        p.showDialog(dialog);
    }
}

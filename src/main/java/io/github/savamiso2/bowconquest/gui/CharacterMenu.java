package io.github.savamiso2.bowconquest.gui;

import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.arcana.Arcana;
import io.github.savamiso2.bowconquest.game.GamePlayer;
import io.github.savamiso2.bowconquest.skill.Skill;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * キャラ選択。Dialog を使うので、復活待ち（スペクテイター）中でも選べる。
 * 見た目は後でフォント・テクスチャで差し替える。
 */
public final class CharacterMenu {
    private final BowConquestPlugin plugin;

    public CharacterMenu(BowConquestPlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player p) {
        GamePlayer gp = plugin.game().get(p);
        if (gp == null) return;
        List<ActionButton> buttons = new ArrayList<>();
        for (Arcana a : Arcana.values()) {
            boolean taken = plugin.game().taken(gp.team, a, gp);
            boolean mine = gp.arcana == a;
            Component label = Component.text(a.title(), taken ? NamedTextColor.DARK_GRAY : a.role.color)
                    .decoration(TextDecoration.BOLD, mine)
                    .decoration(TextDecoration.STRIKETHROUGH, taken);
            boolean art = plugin.settings().modelsEnabled;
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

    public void close(Player p) {
        p.closeDialog();
    }
}

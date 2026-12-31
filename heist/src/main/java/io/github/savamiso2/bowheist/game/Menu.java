package io.github.savamiso2.bowheist.game;

import io.github.savamiso2.bowheist.BowHeistPlugin;
import io.github.savamiso2.bowheist.Settings;
import io.papermc.paper.connection.PlayerGameConnection;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.event.player.PlayerCustomClickEvent;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * /heist で開くメニューと、/heist settings で開く設定の画面（Dialog）。どちらも開くたびに今の値で作る。ボタンの結果は onClick に届く。権限はサーバー側で確かめる。
 */
public final class Menu implements Listener {
    private static final TextColor GOLD = TextColor.color(0xF2C14E);

    private final BowHeistPlugin plugin;

    public Menu(BowHeistPlugin plugin) {
        this.plugin = plugin;
    }

    // ------------------------------------------------------------------ メニュー

    /** /heist で開く。OP には試合と設定のボタンも出す。 */
    public void open(Player p) {
        List<ActionButton> b = new ArrayList<>(List.of(
                button("赤チーム", Side.RED.color, "red"), button("青チーム", Side.BLUE.color, "blue"),
                button("チュートリアル", NamedTextColor.WHITE, "tutorial"), button("ロビーへ", NamedTextColor.WHITE, "lobby")));
        if (p.hasPermission("bowheist.admin")) {
            b.add(plugin.match().running() ? button("試合を終わる", NamedTextColor.RED, "stop") : button("試合を始める", GOLD, "start"));
            if (!plugin.match().running()) b.add(button("ランダムチーム", GOLD, "random"));
            b.add(button("設定", GOLD, "settings"));
        }
        p.showDialog(Dialog.create(f -> f.empty().base(DialogBase.builder(Component.text("ヨコドリ"))
                .body(List.of(DialogBody.plainMessage(Component.text("\uE000\uE002\uE001" + "\n".repeat(8), NamedTextColor.WHITE)
                        .font(Key.key("bowheist", "menu")).shadowColor(ShadowColor.none()), 200)))
                .build()).type(DialogType.multiAction(b).columns(2).build())));
    }

    /** /heist settings で開く。今の値が入っている。 */
    public void settings(Player p) {
        List<DialogInput> in = new ArrayList<>();
        SWITCHES.forEach((path, name) -> in.add(DialogInput.bool(key(path), Component.text(name)).initial(plugin.getConfig().getBoolean(path, true)).build()));
        for (Dial d : DIALS)
            in.add(DialogInput.numberRange(d.key(), Component.text(d.name), d.min, d.max).step(d.step).width(240)
                    .labelFormat("%s: %s" + d.unit).initial((float) Math.clamp(d.now(plugin), d.min, d.max)).build());
        p.showDialog(Dialog.create(f -> f.empty().base(DialogBase.builder(Component.text("設定")).inputs(in).build())
                .type(DialogType.confirmation(button("決定", GOLD, "save"), close("やめる")))));
    }

    private static ActionButton button(String text, TextColor color, String id) {
        return ActionButton.builder(Component.text(text, color)).width(120).action(DialogAction.customClick(Key.key("bowheist", "menu/" + id), null)).build();
    }

    /** 閉じるだけのボタン。 */
    private static ActionButton close(String text) {
        return ActionButton.builder(Component.text(text)).width(120).build();
    }

    // ------------------------------------------------------------------ 設定の項目

    /** ON/OFF の項目。 */
    private static final Map<String, String> SWITCHES = new LinkedHashMap<>();
    static {
        for (GameEvent e : GameEvent.values()) SWITCHES.put(e.path, "イベント: " + e.name);
        SWITCHES.put("comeback.loot", "負けている側に宝を多く");
        SWITCHES.put("comeback.boost", "前のラウンドで負けた側は1.3倍");
        SWITCHES.put("comeback.crawl-revive", "倒れた人が自分で転がって復活");
        SWITCHES.put("lobby.auto-start", "人がそろったら自動で開始");
    }

    /** つまみの項目。index は一覧の中の番号（一覧でなければ -1）。 */
    private record Dial(String path, int index, String name, String unit, float min, float max, float step) {
        String key() {
            return (path + (index < 0 ? "" : "_" + index)).replaceAll("[^a-z0-9]", "_");
        }

        double now(BowHeistPlugin plugin) {
            Settings s = plugin.settings();
            return switch (path) {
                case "timing.round-seconds" -> s.roundSeconds;
                case "timing.loadout-seconds" -> s.loadoutSeconds;
                case "delivery.first-pad-seconds" -> s.firstPadSeconds;
                case "delivery.pad-seconds" -> s.padSeconds;
                default -> s.roundMult[index];
            };
        }
    }

    private static final List<Dial> DIALS = List.of(
            new Dial("timing.round-seconds", -1, "1ラウンドの長さ", "秒", 60, 600, 10),
            new Dial("timing.loadout-seconds", -1, "矢を選ぶ時間", "秒", 5, 90, 5),
            new Dial("delivery.first-pad-seconds", -1, "最初の搬入口が開くまで", "秒", 5, 90, 5),
            new Dial("delivery.pad-seconds", -1, "搬入口が移るまで", "秒", 20, 180, 5),
            new Dial("round-multiplier", 0, "1ラウンド目の値段", "倍", 0.5f, 5, 0.1f),
            new Dial("round-multiplier", 1, "2ラウンド目の値段", "倍", 0.5f, 5, 0.1f),
            new Dial("round-multiplier", 2, "3ラウンド目の値段", "倍", 0.5f, 5, 0.1f));

    private static String key(String path) {
        return path.replaceAll("[^a-z0-9]", "_");
    }

    // ------------------------------------------------------------------ 押された時

    @EventHandler
    public void onClick(PlayerCustomClickEvent e) {
        String id = e.getIdentifier().asString();
        if (!id.startsWith("bowheist:menu/") || !(e.getCommonConnection() instanceof PlayerGameConnection c)) return;
        press(c.getPlayer(), id.substring(14), e.getDialogResponseView());
    }

    void press(Player p, String id, DialogResponseView v) {
        switch (id) {
            case "red", "blue" -> p.performCommand("heist join " + id);
            case "tutorial", "lobby" -> p.performCommand("heist " + id);
            default -> {
                if (!p.hasPermission("bowheist.admin")) {
                    p.sendMessage(Component.text("OPの人だけが使えます", NamedTextColor.RED));
                    Match.refuse(p);
                    return;
                }
                admin(p, id, v);
            }
        }
    }

    private void admin(Player p, String id, DialogResponseView v) {
        switch (id) {
            case "start" -> p.performCommand("heist start");
            case "random" -> p.performCommand("heist random");
            case "stop" -> {
                if (plugin.match().running()) p.showDialog(Dialog.create(f -> f.empty()
                        .base(DialogBase.builder(Component.text("試合を終わりますか？")).build())
                        .type(DialogType.confirmation(button("終わる", NamedTextColor.RED, "stop_now"), close("やめる")))));
                else p.sendMessage(Component.text("試合中ではありません", NamedTextColor.RED));
            }
            case "stop_now" -> p.performCommand("heist stop");
            case "settings" -> settings(p);
            case "save" -> {
                if (v == null) return;
                Map<String, Object> out = new LinkedHashMap<>();
                for (String path : SWITCHES.keySet()) {
                    Boolean on = v.getBoolean(key(path));
                    if (on != null) out.put(path, on);
                }
                List<Double> mult = new ArrayList<>();
                for (double d : plugin.settings().roundMult) mult.add(d);
                for (Dial d : DIALS) {
                    Float x = v.getFloat(d.key());
                    if (x == null || !Float.isFinite(x)) continue;
                    double n = Math.clamp(x, d.min, d.max);
                    if (d.index < 0) out.put(d.path, (int) Math.round(n));
                    else mult.set(d.index, Math.round(n * 10) / 10.0);
                }
                out.put("round-multiplier", mult);
                // 途中の追加の宝は、ラウンドの長さの 1/3 と 2/3 で出す（長さを変えた時だけ）
                if (out.get("timing.round-seconds") instanceof Integer n && n != plugin.settings().roundSeconds)
                    out.put("timing.reinforce-at", List.of(n / 3, n * 2 / 3));
                save(p, out);
            }
            default -> {}
        }
    }

    private void save(Player p, Map<String, Object> values) {
        plugin.set(values);
        io.github.savamiso2.bowheist.hud.Sfx.to(p, "select", 0.8, 1);
        p.sendMessage(Component.text(plugin.match().running() ? "設定を変えました（時間は次のラウンドから）" : "設定を変えました", NamedTextColor.YELLOW));
    }
}

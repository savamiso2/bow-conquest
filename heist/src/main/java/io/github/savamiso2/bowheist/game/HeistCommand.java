package io.github.savamiso2.bowheist.game;

import io.github.savamiso2.bowheist.BowHeistPlugin;
import io.github.savamiso2.bowheist.hud.Glyph;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import io.github.savamiso2.bowheist.loot.BigLoot;
import io.github.savamiso2.bowheist.loot.BigType;

import java.util.List;

/** /heist start|stop|skip|team|join|leave|status */
public final class HeistCommand implements CommandExecutor, TabCompleter {
    private final BowHeistPlugin plugin;
    private final Match match;

    public HeistCommand(BowHeistPlugin plugin, Match match) {
        this.plugin = plugin;
        this.match = match;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? sender instanceof Player ? "menu" : "status" : args[0].toLowerCase();
        boolean admin = sender.hasPermission("bowheist.admin");
        switch (sub) {
            case "start" -> {
                if (!admin) return deny(sender);
                String err = match.start();
                if (err != null) sender.sendMessage(Component.text(err, NamedTextColor.RED));
            }
            case "stop" -> {
                if (!admin) return deny(sender);
                match.stop(true);
            }
            case "skip" -> {
                if (!admin) return deny(sender);
                match.skip();
            }
            case "team" -> {
                if (!admin) return deny(sender);
                match.autoTeams();
                sender.sendMessage(Component.text("オンラインの人をチームに振り分けました", NamedTextColor.YELLOW));
            }
            case "random" -> {
                if (!admin) return deny(sender);
                if (match.running()) say(sender, "試合中はチームを変えられません", false);
                else if (plugin.lobby() == null) match.shuffleTeams();
                else plugin.lobby().shuffle();
            }
            case "join" -> {
                if (!(sender instanceof Player p)) return true;
                Player target = p;
                if (args.length >= 3 && admin) target = Bukkit.getPlayerExact(args[2]);
                if (target == null || args.length < 2) {
                    sender.sendMessage(Component.text("/heist join <red|blue> [プレイヤー]", NamedTextColor.GRAY));
                    return true;
                }
                match.join(target, args[1].equalsIgnoreCase("blue") || args[1].equals("青") ? Side.BLUE : Side.RED);
            }
            case "leave" -> {
                if (sender instanceof Player p) match.leave(p);
            }
            case "lobby" -> {
                if (!(sender instanceof Player p) || plugin.lobby() == null) return true;
                if (match.running() && match.raider(p) != null && !admin) {
                    sender.sendMessage(Component.text("試合中は戻れません（/heist leave で抜けられます）", NamedTextColor.GRAY));
                    return true;
                }
                plugin.lobby().send(p);
            }
            case "menu" -> {
                if (sender instanceof Player p) plugin.menu().open(p);
            }
            case "settings" -> {
                if (!admin) return deny(sender);
                if (sender instanceof Player p) plugin.menu().settings(p);
            }
            case "tutorial" -> {
                if (!(sender instanceof Player p) || plugin.lobby() == null) return true;
                if (match.running()) sender.sendMessage(Component.text("試合中は始められません", NamedTextColor.GRAY));
                else plugin.lobby().teach(p);
            }
            case "event" -> {
                if (!admin) return deny(sender);
                GameEvent e = args.length < 2 ? null : GameEvent.byId(args[1]);
                String to = args.length < 3 ? "" : args[2].toLowerCase();
                if (e != null && (to.equals("on") || to.equals("off"))) plugin.set(e.path, to.equals("on"));
                for (GameEvent v : GameEvent.values()) if (e == null || e == v)
                    say(sender, v.name + "（" + v.id + "）: " + (plugin.settings().events.contains(v) ? "ON" : "OFF"), true);
            }
            case "wanted", "boost", "loot" -> {
                if (!admin) return deny(sender);
                boolean wanted = sub.equals("wanted");
                String to = args.length < 2 ? "" : args[1].toLowerCase();
                if (to.equals("on") || to.equals("off")) plugin.set("comeback." + sub, to.equals("on"));
                boolean on = wanted ? plugin.settings().wanted : sub.equals("loot") ? plugin.settings().loot : plugin.settings().boost;
                say(sender, (wanted ? "WANTED の宝: " : sub.equals("loot") ? "負けている側に宝を多く: " : "前のラウンドで負けた側の倍率: ") + (on ? "ON" : "OFF") + "（/heist " + sub + " on|off）", true);
            }
            case "test" -> {
                if (!admin) return deny(sender);
                test(sender, args);
            }
            default -> {
                sender.sendMessage(Component.text("持ち帰り戦: " + match.phase() + "  赤 " + Glyph.money(match.vault(Side.RED))
                        + " / 青 " + Glyph.money(match.vault(Side.BLUE)), NamedTextColor.YELLOW));
                for (Raider r : match.raiders()) {
                    Player p = r.player();
                    sender.sendMessage(Component.text("  " + (p == null ? r.id.toString() : p.getName()) + "  " + r.state
                            + "  持ち帰り " + r.banked, r.side.color));
                }
            }
        }
        return true;
    }

    private static final String TEST_HELP = String.join("\n",
            "/heist test solo  ひとりで試合を始める（チーム分けを待たない）",
            "/heist test round <1-3>  そのラウンドの準備からやり直す",
            "/heist test time <秒>  今の段階の残り時間を変える",
            "/heist test pads  搬入口を今すぐ次へ移す",
            "/heist test event <wanted|blackout|rain|gravity>  特殊イベントを今すぐ起こす",
            "/heist test result  結果画面を今すぐ見る（何も運んでいなければ見本を積む）",
            "/heist test spawn <種類|list> [値段]  戦利品を目の前に出す",
            "/heist test clear  戦利品を全部消す（試合は続く）",
            "/heist test arrows  特殊矢を補充",
            "/heist test down|revive [プレイヤー]  倒れる・復活する",
            "/heist test vault <red|blue> <額>  金庫を増減",
            "/heist test god  ダメージを受けない（切り替え）",
            "/heist test hitbox  戦利品の当たり判定を見せる（切り替え）",
            "/heist test lobby  ロビーを作り直す",
            "/heist test reload  config.yml を読み直す");

    private void test(CommandSender sender, String[] args) {
        String sub = args.length < 2 ? "help" : args[1].toLowerCase();
        Player me = sender instanceof Player p ? p : null;
        Player target = args.length >= 3 && Bukkit.getPlayerExact(args[2]) != null ? Bukkit.getPlayerExact(args[2]) : me;
        switch (sub) {
            case "solo" -> {
                if (me == null) return;
                match.join(me, Side.RED);
                String err = match.start();
                say(sender, err == null ? "ひとりで開始しました" : err, err == null);
            }
            case "round" -> {
                int n = args.length >= 3 ? parse(args[2], 1) : 1;
                say(sender, match.gotoRound(n - 1) ? "ラウンド" + n + "の準備に移りました" : "試合中だけ使えます（1〜3）", true);
            }
            case "time" -> {
                int sec = args.length >= 3 ? parse(args[2], 10) : 10;
                match.setTimeLeft(sec);
                say(sender, "残り " + sec + " 秒にしました", true);
            }
            case "pads" -> say(sender, match.movePadsNow() ? "搬入口を移しました" : "ラウンド中だけ使えます", true);
            case "event" -> {
                GameEvent e = args.length < 3 ? null : GameEvent.byId(args[2]);
                if (e == null) say(sender, "/heist test event <wanted|blackout|rain|gravity>", false);
                else if (match.eventNow(e)) say(sender, e.name + " を始めました", true);
                else say(sender, "ラウンド中で、そのイベントが ON の時だけ使えます（WANTED は1つまで）", false);
            }
            case "result" -> say(sender, match.showResultNow() ? "結果画面を出しました" : "試合中だけ使えます", true);
            case "spawn" -> {
                if (args.length < 3 || args[2].equalsIgnoreCase("list")) {
                    StringBuilder b = new StringBuilder("種類: ");
                    for (BigType t : BigType.values()) b.append(t.name().toLowerCase()).append("(").append(t.name).append(") ");
                    say(sender, b.toString(), true);
                    return;
                }
                BigType t;
                try {
                    t = BigType.valueOf(args[2].toUpperCase());
                } catch (IllegalArgumentException e) {
                    say(sender, "そんな種類はありません。/heist test spawn list", false);
                    return;
                }
                int value = args.length >= 4 ? parse(args[3], t.maxValue) : (t.minValue + t.maxValue) / 2;
                if (me == null) return;
                say(sender, match.spawnLoot(me, t, value) != null ? t.name + "（" + value + "）を出しました" : "ラウンド中に試合のワールドで使ってください", true);
            }
            case "clear" -> {
                for (BigLoot b : new java.util.ArrayList<>(match.loot().bigs)) if (b.type != BigType.HEAD) match.loot().remove(b);
                say(sender, "戦利品を消しました", true);
            }
            case "arrows" -> say(sender, target != null && match.refillArrows(target) ? "特殊矢を補充しました" : "試合中の参加者だけです", true);
            case "down" -> say(sender, target != null && match.down(target) ? target.getName() + " を倒しました" : "ラウンド中に立っている参加者だけです", true);
            case "revive" -> say(sender, target != null && match.reviveNow(target) ? target.getName() + " を復活させました" : "ラウンド中に倒れている参加者だけです", true);
            case "vault" -> {
                if (args.length < 4) {
                    say(sender, "/heist test vault <red|blue> <額>", false);
                    return;
                }
                Side side = args[2].equalsIgnoreCase("blue") ? Side.BLUE : Side.RED;
                match.addVault(side, parse(args[3], 0));
                say(sender, side.label + "の金庫: " + match.vault(side), true);
            }
            case "god" -> {
                if (target == null) return;
                boolean on = match.toggleGod(target);
                say(sender, target.getName() + " の無敵: " + (on ? "オン" : "オフ"), true);
            }
            case "hitbox" -> {
                match.loot().debugBoxes = !match.loot().debugBoxes;
                say(sender, "当たり判定の表示: " + (match.loot().debugBoxes ? "オン" : "オフ"), true);
            }
            case "lobby" -> {
                if (plugin.lobby() == null) return;
                plugin.lobby().load();
                say(sender, "ロビーを作り直しました", true);
            }
            case "reload" -> {
                plugin.reloadSettings();
                say(sender, "config.yml を読み直しました（マップと時間は次の試合から）", true);
            }
            default -> say(sender, TEST_HELP, true);
        }
    }

    private static int parse(String s, int def) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static void say(CommandSender s, String msg, boolean ok) {
        s.sendMessage(Component.text(msg, ok ? NamedTextColor.YELLOW : NamedTextColor.RED));
    }

    private boolean deny(CommandSender s) {
        s.sendMessage(Component.text("権限がありません", NamedTextColor.RED));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) return List.of("start", "stop", "skip", "random", "team", "join", "leave", "lobby", "tutorial", "menu", "settings", "status", "event", "wanted", "boost", "loot", "test");
        if (args.length == 2 && args[0].equalsIgnoreCase("event") || args.length == 3 && args[0].equalsIgnoreCase("test") && args[1].equalsIgnoreCase("event"))
            return List.of("wanted", "blackout", "rain", "gravity");
        if (args.length == 3 && args[0].equalsIgnoreCase("event")) return List.of("on", "off");
        if (args.length == 2 && (args[0].equalsIgnoreCase("wanted") || args[0].equalsIgnoreCase("boost") || args[0].equalsIgnoreCase("loot"))) return List.of("on", "off");
        if (args.length == 2 && args[0].equalsIgnoreCase("test"))
            return List.of("solo", "round", "time", "pads", "event", "result", "spawn", "clear", "arrows", "down", "revive", "vault", "god", "hitbox", "lobby", "reload");
        if (args.length == 3 && args[0].equalsIgnoreCase("test") && args[1].equalsIgnoreCase("spawn")) {
            java.util.List<String> l = new java.util.ArrayList<>(List.of("list"));
            for (BigType t : BigType.values()) l.add(t.name().toLowerCase());
            return l;
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("test") && args[1].equalsIgnoreCase("vault")) return List.of("red", "blue");
        if (args.length == 2 && args[0].equalsIgnoreCase("join")) return List.of("red", "blue");
        return null;
    }
}

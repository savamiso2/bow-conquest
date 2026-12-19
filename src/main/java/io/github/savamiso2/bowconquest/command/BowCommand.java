package io.github.savamiso2.bowconquest.command;

import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.arcana.Arcana;
import io.github.savamiso2.bowconquest.game.GamePlayer;
import io.github.savamiso2.bowconquest.game.Team;
import io.github.savamiso2.bowconquest.skill.Skill;
import io.github.savamiso2.bowconquest.util.Text;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * /bp（/bowconquest）
 * start [force] [seed] / stop / pick <キャラ> / chars / team <player> <red|blue|auto> / shuffle /
 * spectate [player] / map [seed] [small|medium|large] [3|5] / tp / setlobby / status / reload / ult
 */
public final class BowCommand implements BasicCommand {
    private static final String ADMIN = "bowconquest.admin";
    private final BowConquestPlugin plugin;

    public BowCommand(BowConquestPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(CommandSourceStack source, String[] args) {
        CommandSender s = source.getSender();
        if (args.length == 0) { help(s); return; }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "pick" -> pick(s, args);
            case "chars", "characters" -> chars(s);
            case "status" -> status(s);
            case "help" -> help(s);
            default -> {
                if (!s.hasPermission(ADMIN)) { s.sendMessage(Text.err("権限がありません。")); return; }
                admin(s, sub, args);
            }
        }
    }

    private void admin(CommandSender s, String sub, String[] args) {
        switch (sub) {
            case "start" -> {
                boolean force = false;
                Long seed = null;
                for (int i = 1; i < args.length; i++) {
                    if (args[i].equalsIgnoreCase("force")) force = true;
                    else try { seed = Long.parseLong(args[i]); } catch (NumberFormatException e) { s.sendMessage(Text.err("シードは数字で: " + args[i])); return; }
                }
                plugin.game().start(s, force, seed);
            }
            case "stop" -> plugin.game().stop(s);
            case "team" -> {
                if (args.length < 3) { s.sendMessage(Text.err("/bp team <プレイヤー> <red|blue|auto>")); return; }
                Player p = Bukkit.getPlayerExact(args[1]);
                if (p == null) { s.sendMessage(Text.err("プレイヤーが見つかりません。")); return; }
                switch (args[2].toLowerCase(Locale.ROOT)) {
                    case "red", "赤" -> plugin.game().manualTeams().put(p.getUniqueId(), Team.RED);
                    case "blue", "青" -> plugin.game().manualTeams().put(p.getUniqueId(), Team.BLUE);
                    default -> plugin.game().manualTeams().remove(p.getUniqueId());
                }
                s.sendMessage(Text.info(p.getName() + " のチーム: " + args[2] + "（次の試合から）"));
            }
            case "shuffle" -> {
                plugin.game().manualTeams().clear();
                s.sendMessage(Text.info("チーム指定を消しました。次の試合はランダムに分けます。"));
            }
            case "spectate" -> {
                Player p = args.length >= 2 ? Bukkit.getPlayerExact(args[1]) : (s instanceof Player pl ? pl : null);
                if (p == null) { s.sendMessage(Text.err("プレイヤーを指定してください。")); return; }
                if (plugin.game().spectators().remove(p.getUniqueId())) {
                    s.sendMessage(Text.info(p.getName() + " を観戦から外しました（次の試合から参加）。"));
                } else {
                    plugin.game().spectators().add(p.getUniqueId());
                    s.sendMessage(Text.info(p.getName() + " を観戦・進行役にしました。"));
                    if (plugin.game().inMatch() && plugin.game().get(p) == null) plugin.game().attachSpectator(p);
                }
            }
            case "map" -> {
                if (plugin.game().inMatch()) { s.sendMessage(Text.err("試合中は作り直せません。")); return; }
                long seed = new java.util.Random().nextLong();
                String size = "medium";
                int points = 3;
                for (int i = 1; i < args.length; i++) {
                    String a = args[i].toLowerCase(Locale.ROOT);
                    if (a.equals("small") || a.equals("medium") || a.equals("large")) size = a;
                    else if (a.equals("3") || a.equals("5")) points = Integer.parseInt(a);
                    else try { seed = Long.parseLong(a); } catch (NumberFormatException e) { s.sendMessage(Text.err("わからない引数: " + a)); return; }
                }
                long fs = seed;
                String fsize = size;
                int fp = points;
                s.sendMessage(Text.info("マップを生成中… シード " + seed + " / " + size + " / 拠点" + points));
                plugin.mapGenerator().generate(size, points, seed, a -> {
                    if (a == null) { s.sendMessage(Text.err("生成に失敗しました。")); return; }
                    s.sendMessage(Text.info("完成。シード " + a.seed + "（/bp tp で見に行けます）"));
                    if (s instanceof Player pl) pl.teleport(a.spectatorSpot);
                    lastPreview = a.spectatorSpot;
                    plugin.getLogger().info("map " + fs + " " + fsize + " " + fp + " → " + a.seed);
                });
            }
            case "tp" -> {
                if (!(s instanceof Player p)) return;
                Location l = plugin.game().arena() != null ? plugin.game().arena().spectatorSpot : lastPreview;
                if (l == null) { s.sendMessage(Text.err("まだマップがありません。/bp map で作れます。")); return; }
                if (p.getGameMode() != GameMode.CREATIVE) p.setGameMode(GameMode.SPECTATOR);
                p.teleport(l);
            }
            case "setlobby" -> {
                if (!(s instanceof Player p)) return;
                Location l = p.getLocation();
                plugin.getConfig().set("lobby.world", l.getWorld().getName());
                plugin.getConfig().set("lobby.x", l.getX());
                plugin.getConfig().set("lobby.y", l.getY());
                plugin.getConfig().set("lobby.z", l.getZ());
                plugin.saveConfig();
                plugin.reload();
                s.sendMessage(Text.info("ロビーをここにしました。"));
            }
            case "reload" -> {
                plugin.reload();
                s.sendMessage(Text.info("設定を読み直しました。"));
            }
            case "ult" -> {
                // テスト用：自分のウルトを満タンにする
                if (s instanceof Player p) {
                    GamePlayer gp = plugin.game().get(p);
                    if (gp != null) plugin.game().addUlt(gp, 9999);
                }
            }
            default -> help(s);
        }
    }

    private Location lastPreview;

    private void pick(CommandSender s, String[] args) {
        if (!(s instanceof Player p)) return;
        if (args.length < 2) { plugin.characterMenu().open(p); return; }
        Arcana a = Arcana.byInput(String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)));
        if (a == null) { s.sendMessage(Text.err("キャラが見つかりません。/bp chars で一覧")); return; }
        plugin.game().pick(p, a);
    }

    private void chars(CommandSender s) {
        for (Arcana a : Arcana.values()) {
            Skill s1 = plugin.skills().get(a.skill1), s2 = plugin.skills().get(a.skill2), u = plugin.skills().get(a.ult);
            s.sendMessage(Component.text(a.title() + "（" + a.role.label + "） ", a.role.color)
                    .append(Component.text("左:" + s1.name + "  Q:" + s2.name + "  F:" + u.name, NamedTextColor.GRAY)));
        }
    }

    private void status(CommandSender s) {
        var g = plugin.game();
        s.sendMessage(Text.info("状態: " + g.phase() + "  赤 " + g.score(Team.RED) + " - " + g.score(Team.BLUE) + " 青  目標 " + g.targetScore()));
        for (GamePlayer gp : g.players()) {
            s.sendMessage(Component.text("  " + gp.name + " " + (gp.arcana == null ? "-" : gp.arcana.displayName) + " " + gp.state, gp.team.text));
        }
    }

    private void help(CommandSender s) {
        s.sendMessage(Text.info("弓PvP 拠点占領戦"));
        s.sendMessage(Component.text("  /bp pick [キャラ]  キャラ選択   /bp chars  キャラ一覧   /bp status", NamedTextColor.GRAY));
        if (s.hasPermission(ADMIN)) {
            s.sendMessage(Component.text("  /bp start [force] [シード]   /bp stop", NamedTextColor.GRAY));
            s.sendMessage(Component.text("  /bp team <プレイヤー> <red|blue|auto>   /bp shuffle   /bp spectate [プレイヤー]", NamedTextColor.GRAY));
            s.sendMessage(Component.text("  /bp map [シード] [small|medium|large] [3|5]   /bp tp   /bp setlobby   /bp reload   /bp ult", NamedTextColor.GRAY));
        }
    }

    @Override
    public Collection<String> suggest(CommandSourceStack source, String[] args) {
        List<String> out = new ArrayList<>();
        boolean admin = source.getSender().hasPermission(ADMIN);
        if (args.length <= 1) {
            String pre = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
            List<String> subs = new ArrayList<>(List.of("pick", "chars", "status", "help"));
            if (admin) subs.addAll(List.of("start", "stop", "team", "shuffle", "spectate", "map", "tp", "setlobby", "reload", "ult"));
            for (String x : subs) if (x.startsWith(pre)) out.add(x);
            return out;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        String last = args[args.length - 1].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "pick" -> { for (Arcana a : Arcana.values()) if (a.id().startsWith(last) || a.displayName.startsWith(last)) out.add(a.id()); }
            case "team" -> {
                if (args.length == 2) for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
                else out.addAll(List.of("red", "blue", "auto"));
            }
            case "spectate" -> { for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName()); }
            case "map" -> out.addAll(List.of("small", "medium", "large", "3", "5"));
            case "start" -> out.add("force");
            default -> {}
        }
        return out;
    }
}

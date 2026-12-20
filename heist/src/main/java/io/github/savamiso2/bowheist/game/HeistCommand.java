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
        String sub = args.length == 0 ? "status" : args[0].toLowerCase();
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

    private boolean deny(CommandSender s) {
        s.sendMessage(Component.text("権限がありません", NamedTextColor.RED));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) return List.of("start", "stop", "skip", "team", "join", "leave", "status");
        if (args.length == 2 && args[0].equalsIgnoreCase("join")) return List.of("red", "blue");
        return null;
    }
}

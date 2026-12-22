package io.github.savamiso2.bowheist.game;

import io.github.savamiso2.bowheist.BowHeistPlugin;
import io.github.savamiso2.bowheist.loot.BigType;
import io.github.savamiso2.bowheist.loot.Items;
import io.github.savamiso2.bowheist.world.VoidGenerator;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * 単体サーバー用のロビー。入った人はここに集まり、赤・青の床に立つとそのチームに入る。
 * 人数がそろうとカウントダウンして試合が始まる。奥には戦利品の見本が並ぶ。
 */
public final class Lobby {
    /** ロビーの床の高さと大きさ。 */
    private static final int Y = 64, R = 14;
    private static final int PAD_X = 8, PAD_R = 2;

    private final BowHeistPlugin plugin;
    private final Match match;
    private World world;
    private final List<Entity> props = new ArrayList<>();
    private TextDisplay board;
    private int countdown = -1;

    public Lobby(BowHeistPlugin plugin, Match match) {
        this.plugin = plugin;
        this.match = match;
    }

    public World world() {
        return world;
    }

    public Location spawn() {
        return new Location(world, 0.5, Y + 1, -8.5, 0, 0);
    }

    public boolean in(Player p) {
        return world != null && p.getWorld() == world;
    }

    // ------------------------------------------------------------------ build

    public void load() {
        String name = plugin.settings().lobbyWorld;
        world = Bukkit.getWorld(name);
        if (world == null) world = new WorldCreator(name).generator(new VoidGenerator()).generateStructures(false).createWorld();
        world.setGameRule(GameRules.ADVANCE_TIME, false);
        world.setGameRule(GameRules.ADVANCE_WEATHER, false);
        world.setGameRule(GameRules.SPAWN_MOBS, false);
        world.setGameRule(GameRules.SPAWN_MONSTERS, false);
        world.setGameRule(GameRules.FALL_DAMAGE, false);
        world.setGameRule(GameRules.SHOW_ADVANCEMENT_MESSAGES, false);
        world.setGameRule(GameRules.LOCATOR_BAR, false);
        world.setTime(13000);
        world.setSpawnLocation(spawn());
        build();
    }

    private void build() {
        for (Entity e : props) e.remove();
        props.clear();
        for (Entity e : world.getEntities()) if (!(e instanceof Player)) e.remove();
        for (int x = -R - 1; x <= R + 1; x++) {
            for (int z = -R - 1; z <= R + 1; z++) {
                boolean edge = Math.abs(x) == R + 1 || Math.abs(z) == R + 1;
                boolean ring = Math.max(Math.abs(x), Math.abs(z)) % 4 == 0;
                world.getBlockAt(x, Y, z).setType(edge ? Material.POLISHED_BLACKSTONE_BRICKS
                        : ring ? Material.POLISHED_DEEPSLATE : Material.DEEPSLATE_TILES, false);
                world.getBlockAt(x, Y - 1, z).setType(Material.BLACKSTONE, false);
                for (int y = Y + 1; y <= Y + 2; y++)
                    world.getBlockAt(x, y, z).setType(edge ? Material.POLISHED_BLACKSTONE_WALL : Material.AIR, false);
                if ((x + z) % 7 == 0 && Math.abs(x) == R + 1 && z % 7 == 0)
                    world.getBlockAt(x, Y + 3, z).setType(Material.LANTERN, false);
            }
        }
        // チームの床
        for (int dx = -PAD_R; dx <= PAD_R; dx++) {
            for (int dz = -PAD_R; dz <= PAD_R; dz++) {
                boolean rim = Math.abs(dx) == PAD_R || Math.abs(dz) == PAD_R;
                world.getBlockAt(-PAD_X + dx, Y, dz).setType(rim ? Material.RED_GLAZED_TERRACOTTA : Material.RED_CONCRETE, false);
                world.getBlockAt(PAD_X + dx, Y, dz).setType(rim ? Material.BLUE_GLAZED_TERRACOTTA : Material.BLUE_CONCRETE, false);
            }
        }
        for (int[] l : new int[][]{{-R, -R}, {R, -R}, {-R, R}, {R, R}, {-PAD_X, -PAD_R - 1}, {PAD_X, -PAD_R - 1}})
            world.getBlockAt(l[0], Y + 1, l[1]).setType(Material.SEA_LANTERN, false);
        label(new Location(world, -PAD_X + 0.5, Y + 3.2, 0.5), Component.text("赤チーム", Side.RED.color)
                .append(Component.newline()).append(Component.text("ここに立つと参加", NamedTextColor.GRAY)), 1.4f);
        label(new Location(world, PAD_X + 0.5, Y + 3.2, 0.5), Component.text("青チーム", Side.BLUE.color)
                .append(Component.newline()).append(Component.text("ここに立つと参加", NamedTextColor.GRAY)), 1.4f);
        board = label(new Location(world, 0.5, Y + 3.6, -2.5), Component.empty(), 1.2f);
        // 戦利品の見本（奥の列）
        BigType[] types = BigType.values();
        int n = types.length - 1; // 頭は並べない
        int i = 0;
        for (BigType t : types) {
            if (t == BigType.HEAD) continue;
            int row = i / 10, col = i % 10;
            double x = -R + 1.8 + col * ((2 * R - 3.6) / 9.0);
            double z = R - 2.5 - row * 3.5;
            showcase(new Location(world, x, Y + 1, z), t);
            i++;
        }
        label(new Location(world, 0.5, Y + 4.2, R - 0.5), Component.text("戦利品の見本", Items.GOLD), 1.6f);
    }

    private void showcase(Location at, BigType t) {
        world.getBlockAt(at.getBlockX(), Y, at.getBlockZ()).setType(Material.GOLD_BLOCK, false);
        float s = (float) Math.min(1.0, 0.9 / Math.max(t.hy, Math.max(t.hx, t.hz)) * 0.9);
        ItemDisplay d = world.spawn(at.clone().add(0, t.hy * s, 0), ItemDisplay.class, e -> {
            e.setItemStack(Items.big(t, 0));
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            e.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f((float) Math.PI, 0, 1, 0),
                    new Vector3f(s), new AxisAngle4f()));
            e.setBrightness(new Display.Brightness(13, 13));
            e.setPersistent(false);
        });
        props.add(d);
        label(at.clone().add(0, t.hy * s * 2 + 0.45, 0), Component.text(t.name, Items.GOLD)
                .append(Component.newline()).append(Component.text(t.minValue + "〜" + t.maxValue + "  重さ " + t.mass, NamedTextColor.GRAY)), 0.6f);
    }

    private TextDisplay label(Location at, Component text, float scale) {
        TextDisplay d = world.spawn(at, TextDisplay.class, e -> {
            e.text(text);
            e.setBillboard(Display.Billboard.CENTER);
            e.setAlignment(TextDisplay.TextAlignment.CENTER);
            e.setBackgroundColor(org.bukkit.Color.fromARGB(110, 10, 8, 14));
            e.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(scale), new AxisAngle4f()));
            e.setPersistent(false);
        });
        props.add(d);
        return d;
    }

    // ------------------------------------------------------------------ players

    /** ロビーへ送る（入った時と試合が終わった時）。 */
    public void send(Player p) {
        p.getInventory().clear();
        p.clearActivePotionEffects();
        p.setGameMode(GameMode.ADVENTURE);
        AttributeInstance a = p.getAttribute(Attribute.MAX_HEALTH);
        p.setHealth(a == null ? 20 : a.getValue());
        p.setFoodLevel(20);
        p.setFireTicks(0);
        p.setInvulnerable(false);
        p.teleport(spawn());
        p.showTitle(Title.title(Component.text("弓の持ち帰り戦", Items.GOLD),
                Component.text("赤か青の床に立ってチームを選ぶ", NamedTextColor.GRAY),
                Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(3), Duration.ofMillis(600))));
    }

    /** 2tickごと。床でチーム選び、落ちた人を戻す、カウントダウン。 */
    public void tick(int now) {
        if (world == null || match.running()) {
            countdown = -1;
            return;
        }
        if (now % 2 != 0) return;
        for (Player p : world.getPlayers()) {
            if (p.getLocation().getY() < Y - 10) p.teleport(spawn());
            if (p.getGameMode() == GameMode.SPECTATOR) continue;
            Side on = padUnder(p.getLocation());
            Raider r = match.raider(p);
            if (on != null && (r == null || r.side != on)) {
                match.join(p, on);
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.8f, on == Side.RED ? 1.2f : 1.6f);
            }
            p.setFoodLevel(20);
        }
        if (now % 20 != 0) return;
        int red = 0, blue = 0;
        for (Raider r : match.raiders()) {
            Player p = r.player();
            if (p == null || !p.isOnline()) continue;
            if (r.side == Side.RED) red++; else blue++;
        }
        int online = world.getPlayers().size();
        int min = plugin.settings().lobbyMinPlayers;
        boolean ready = plugin.settings().lobbyAutoStart && online >= min && red > 0 && blue > 0;
        if (!ready) countdown = -1;
        else if (countdown < 0) countdown = plugin.settings().lobbyCountdown;
        else countdown--;
        Component status = Component.text("赤 " + red, Side.RED.color).append(Component.text("  /  ", NamedTextColor.GRAY))
                .append(Component.text("青 " + blue, Side.BLUE.color)).append(Component.newline());
        if (countdown >= 0) status = status.append(Component.text("開始まで " + countdown + " 秒", NamedTextColor.YELLOW));
        else if (!plugin.settings().lobbyAutoStart) status = status.append(Component.text("管理者の /heist start で開始", NamedTextColor.GRAY));
        else status = status.append(Component.text("両チームに1人以上・合計" + min + "人で開始", NamedTextColor.GRAY));
        if (board != null && board.isValid()) board.text(status);
        if (countdown > 0 && countdown <= 5)
            for (Player p : world.getPlayers()) p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1f, 1.4f);
        if (countdown == 0) {
            countdown = -1;
            String err = match.start();
            if (err != null) for (Player p : world.getPlayers()) p.sendMessage(Component.text(err, NamedTextColor.RED));
        }
    }

    private Side padUnder(Location l) {
        int x = l.getBlockX(), z = l.getBlockZ();
        if (Math.abs(l.getY() - (Y + 1)) > 1.5 || Math.abs(z) > PAD_R) return null;
        if (Math.abs(x + PAD_X) <= PAD_R) return Side.RED;
        if (Math.abs(x - PAD_X) <= PAD_R) return Side.BLUE;
        return null;
    }

    public void unload() {
        for (Entity e : props) e.remove();
        props.clear();
    }
}

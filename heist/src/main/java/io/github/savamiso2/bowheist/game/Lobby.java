package io.github.savamiso2.bowheist.game;

import io.github.savamiso2.bowheist.BowHeistPlugin;
import io.github.savamiso2.bowheist.loot.BigType;
import io.github.savamiso2.bowheist.loot.Items;
import io.github.savamiso2.bowheist.world.HandMap;
import io.github.savamiso2.bowheist.world.VoidGenerator;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.GameRules;
import org.bukkit.Location;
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
import java.util.Comparator;
import java.util.List;

/**
 * 単体サーバー用のロビー。入った人はここに集まり、赤・青の床に立つとそのチームに入る。
 * 人数がそろうとカウントダウンして試合が始まる。中央に黄金の像、まわりの弧に戦利品の見本が並ぶ。
 */
public final class Lobby {
    /** ロビーの床の高さ。広間の形は preview-map/lobby.js（書き出しは tools/export_map.js lobby）。 */
    private static final int Y = 64;
    /** チームの床（1段高い舞台）の、中心からの距離と半分の幅。 */
    private static final int PAD_X = 19, PAD_R = 3;
    private static final float STATUE_SCALE = 5.5f;

    private final BowHeistPlugin plugin;
    private final Match match;
    private World world;
    private final List<Entity> props = new ArrayList<>();
    private final List<TextDisplay> boards = new ArrayList<>();
    private int countdown = -1;

    public Lobby(BowHeistPlugin plugin, Match match) {
        this.plugin = plugin;
        this.match = match;
    }

    public World world() {
        return world;
    }

    public Location spawn() {
        return new Location(world, 0, Y + 1, -16.5, 0, -8);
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
        world.setGameRule(GameRules.RANDOM_TICK_SPEED, 0);
        world.setTime(6000);
        world.setSpawnLocation(spawn());
        // 誰もいない間にチャンクが外れると、像や見本が消えてしまうので読み込んだままにする
        for (int x = -2; x < 2; x++) for (int z = -2; z < 2; z++) world.addPluginChunkTicket(x, z, plugin);
        build();
    }

    private void build() {
        for (Entity e : props) e.remove();
        props.clear();
        for (Entity e : world.getEntities()) if (!(e instanceof Player)) e.remove();
        HandMap.place(world, "lobby", -32, Y - 11, -32);
        // 中央の像
        prop(new Location(world, 0, Y + 5 + BigType.STATUE.hy * STATUE_SCALE, 0), BigType.STATUE, STATUE_SCALE, (float) Math.PI, 4f);
        // チームの床
        for (Side s : Side.values()) {
            int x = s == Side.RED ? -PAD_X : PAD_X;
            label(new Location(world, x, Y + 5.2, 0), Component.text(s == Side.RED ? "赤チーム" : "青チーム", s.color)
                    .append(Component.newline()).append(Component.text("ここに立つと参加", NamedTextColor.GRAY)), 1.6f);
        }
        // 人数の表示（像の台座の、入口側と両チーム側）
        boards.clear();
        for (double[] at : new double[][]{{0, -5.2}, {-5.2, 0}, {5.2, 0}})
            boards.add(label(new Location(world, at[0], Y + 2.3, at[1]), Component.empty(), 1.1f));
        // 戦利品の見本: 北と南の弧に10ずつ、安い順（台のブロックは preview-map/lobby.js の STANDS と同じ場所）
        List<BigType> types = new ArrayList<>(List.of(BigType.values()));
        types.remove(BigType.HEAD); // 頭は並べない
        types.sort(Comparator.comparingInt(t -> t.minValue));
        for (int i = 0; i < types.size(); i++) {
            double a = Math.toRadians((i < 10 ? -90 : 90) + (i % 10 - 4.5) * 11.4);
            Location at = new Location(world, Math.floor(Math.cos(a) * 21) + 0.5, Y + 2, Math.floor(Math.sin(a) * 21) + 0.5);
            showcase(at, types.get(i), (float) Math.atan2(-Math.cos(a), -Math.sin(a)));
        }
        for (int z : new int[]{-21, 21}) label(new Location(world, 0, Y + 6.5, z), Component.text("戦利品の見本", Items.GOLD), 1.6f);
    }

    /** モデルを1つ飾る。yaw 0 で南向き。 */
    private void prop(Location center, BigType t, float scale, float yaw, float view) {
        props.add(world.spawn(center, ItemDisplay.class, e -> {
            e.setItemStack(Items.big(t, 0));
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            e.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(yaw, 0, 1, 0), new Vector3f(scale), new AxisAngle4f()));
            e.setBrightness(new Display.Brightness(14, 14));
            e.setViewRange(view);
            e.setPersistent(false);
        }));
    }

    private void showcase(Location at, BigType t, float yaw) {
        float s = (float) Math.min(1.1, 0.8 / Math.max(t.hy, Math.max(t.hx, t.hz)));
        prop(at.clone().add(0, t.hy * s, 0), t, s, yaw, 1f);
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
        for (TextDisplay b : boards) if (b.isValid()) b.text(status);
        if (countdown > 0 && countdown <= 5)
            for (Player p : world.getPlayers()) p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1f, 1.4f);
        if (countdown == 0) {
            countdown = -1;
            String err = match.start();
            if (err != null) for (Player p : world.getPlayers()) p.sendMessage(Component.text(err, NamedTextColor.RED));
        }
    }

    private Side padUnder(Location l) {
        if (l.getY() < Y + 1.9 || l.getY() > Y + 4 || Math.abs(l.getZ()) > PAD_R) return null;
        if (Math.abs(l.getX() + PAD_X) <= PAD_R) return Side.RED;
        if (Math.abs(l.getX() - PAD_X) <= PAD_R) return Side.BLUE;
        return null;
    }

    public void unload() {
        for (Entity e : props) e.remove();
        props.clear();
    }
}

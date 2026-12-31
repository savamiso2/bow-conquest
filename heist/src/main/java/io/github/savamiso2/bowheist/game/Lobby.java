package io.github.savamiso2.bowheist.game;

import io.github.savamiso2.bowheist.BowHeistPlugin;
import io.github.savamiso2.bowheist.hud.Hud;
import io.github.savamiso2.bowheist.hud.ResultHud;
import io.github.savamiso2.bowheist.hud.Sfx;
import io.github.savamiso2.bowheist.hud.Titles;
import io.github.savamiso2.bowheist.loot.BigType;
import io.github.savamiso2.bowheist.loot.Items;
import io.github.savamiso2.bowheist.world.HandMap;
import io.github.savamiso2.bowheist.world.VoidGenerator;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
    private Practice practice;
    private Tutorial tutorial;
    /** チュートリアルの入口（入った人から見て左前）と、そこに立ち続けている tick。 */
    private static final double DOOR_X = 5.5, DOOR_Z = -10.5;
    /** ランダムチームの時に床の上にいた人。降りるまで、床ではチームを変えない。 */
    private final java.util.Set<java.util.UUID> stay = new java.util.HashSet<>();
    private final Map<java.util.UUID, Integer> atDoor = new HashMap<>();
    /** 前の試合の結果（像の前の戦利品の山と、その金額）。次の試合が始まるまで残す。 */
    private final List<Entity> pile = new ArrayList<>();
    private int pileId;
    /** 土台を置く前のブロック。片付ける時に戻す。 */
    private final Map<Location, BlockData> underPile = new HashMap<>();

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
        closePractice();
        clearResult();
        for (Entity e : props) e.remove();
        props.clear();
        for (Entity e : world.getEntities()) if (!(e instanceof Player)) e.remove();
        HandMap.place(world, "lobby", -32, Y - 11, -32);
        tutorial = new Tutorial(plugin, world);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
            world.getBlockAt((int) Math.floor(DOOR_X) + x, Y, (int) Math.floor(DOOR_Z) + z).setType(x == 0 && z == 0 ? Material.SEA_LANTERN : Material.GOLD_BLOCK, false);
        props.add(Tutorial.beam(new Location(world, DOOR_X, Y + 1, DOOR_Z), 2.2f));
        label(new Location(world, DOOR_X, Y + 3.6, DOOR_Z), Component.text("チュートリアル", Items.GOLD), 1.2f);
        // 中央の像
        prop(new Location(world, 0, Y + 5 + BigType.STATUE.hy * STATUE_SCALE, 0), BigType.STATUE, STATUE_SCALE, (float) Math.PI, 4f);
        // チームの床
        for (Side s : Side.values()) {
            int x = s == Side.RED ? -PAD_X : PAD_X;
            label(new Location(world, x, Y + 5.2, 0), Component.text(s == Side.RED ? "赤チーム" : "青チーム", s.color), 1.6f);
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
        // 試し打ちの的: 像の奥に人型を3体。入口からは左右の2体が像の横に見える
        for (double[] at : new double[][]{{-9, 11.5}, {0, 13.5}, {9, 11.5}})
            props.add(world.spawn(new Location(world, at[0], Y + 1, at[1], 180, 0), org.bukkit.entity.Mannequin.class, e -> {
                e.setImmovable(true);
                e.setDescription(null);
                e.setSilent(true);
                e.setPersistent(false);
                e.addScoreboardTag(TARGET);
            }));
        label(new Location(world, -11.5, Y + 4, -8), Component.text("練習場", Items.GOLD), 1.2f);
    }

    static final String TARGET = "bowheist_target";

    /** 的に当たった: ダメージの数字を出す。頭は金色。 */
    void hitTarget(Location at, double dmg, boolean head) {
        TextDisplay d = label(at, Component.text(Math.round(dmg), head ? Items.GOLD : NamedTextColor.WHITE), head ? 1.8f : 1.4f);
        d.setBackgroundColor(org.bukkit.Color.fromARGB(0, 0, 0, 0));
        d.setShadowed(true);
        d.setTeleportDuration(20);
        Bukkit.getScheduler().runTaskLater(plugin, () -> d.teleport(at.clone().add(0, 0.9, 0)), 2);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            d.remove();
            props.remove(d);
        }, 24);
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
                .append(Component.newline()).append(Component.text(t.minValue + "〜" + t.maxValue, NamedTextColor.GRAY)), 0.6f);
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
        if (tutorial != null) tutorial.leave(p);
        p.getInventory().clear();
        p.clearActivePotionEffects();
        p.setGameMode(GameMode.ADVENTURE);
        AttributeInstance a = p.getAttribute(Attribute.MAX_HEALTH);
        p.setHealth(a == null ? 20 : a.getValue());
        p.setFoodLevel(20);
        p.setFireTicks(0);
        p.setInvulnerable(false);
        p.setWalkSpeed(0.2f); // 物を引っぱったまま抜けた時のために
        p.teleport(spawn());
        if (match.running() || !plugin.isEnabled()) return; // サーバーを止める時は練習場を開かない
        practice();
        Raider r = match.raider(p);
        practice.enter(p, r == null ? Side.RED : r.side);
    }

    /** サーバーに入って、画面にロビーが見えた時。 */
    public void welcome(Player p) {
        if (in(p) && !match.running()) Titles.logo(p);
    }

    private Practice practice() {
        if (practice == null) practice = new Practice(plugin, world, Y + 1, spawn());
        return practice;
    }

    /** p がいる練習場かチュートリアルの Match。どちらにもいなければ null。 */
    public Match training(Player p) {
        Match t = tutorial == null ? null : tutorial.of(p);
        return t != null ? t : practice == null ? null : practice.game();
    }

    Tutorial tutorial() {
        return tutorial;
    }

    /** チュートリアルを始める（入口に立つか /heist tutorial）。 */
    public void teach(Player p) {
        if (match.running()) return;
        if (!in(p) || p.getGameMode() == GameMode.SPECTATOR) send(p);
        if (practice != null) practice.exit(p);
        Raider r = match.raider(p);
        tutorial.enter(p, r == null ? Side.RED : r.side);
        Sfx.to(p, "join", 0.9, 1);
    }

    /** 全員をランダムなチームに分け、それぞれの画面に知らせる。 */
    public void shuffle() {
        for (Player p : match.shuffleTeams()) {
            Side side = match.raider(p).side;
            stay.add(p.getUniqueId());
            if (in(p) && practice != null && practice.game().raider(p) != null) practice.enter(p, side);
            Match t = in(p) ? training(p) : null;
            if (t != null) t.assigned(p, side);
            Sfx.to(p, "join", 0.9, 1);
        }
    }

    /** 試合が始まる時: 練習を片付け、頭の人を体に戻す。 */
    public void closePractice() {
        if (practice != null) practice.close();
        practice = null;
        if (tutorial != null) for (Player p : tutorial.close()) p.teleport(spawn());
    }

    public void leave(Player p) {
        if (practice != null) practice.exit(p);
        if (tutorial != null) tutorial.leave(p);
        atDoor.remove(p.getUniqueId());
        stay.remove(p.getUniqueId());
    }

    /** 結果画面: 像の前、戦利品の山を見る場所へ。 */
    public void view(Player p, int index) {
        p.setGameMode(GameMode.ADVENTURE);
        Location at = new Location(world, ((index % 9) - 4) * 1.3, Y + 1, -18 - (index / 9 % 2) * 1.1, 0, -6);
        p.teleport(at);
    }

    /** 像の前に、運び込んだ戦利品を積む。head は勝敗、total は最後に出す金額、lines は順位など。 */
    int showResult(List<LootPile.Take> takes, int total) {
        clearResult();
        int id = pileId;
        Location base = new Location(world, 0, Y + 1, -12);
        List<LootPile.Slot> slots = LootPile.pack(takes, System.nanoTime());
        TextDisplay sum = label(new Location(world, 0, Y + 5.2, -12), ResultHud.pile(slots.isEmpty() ? total : 0), 1.7f);
        sum.setBackgroundColor(org.bukkit.Color.fromARGB(0));
        pile.add(sum);
        if (slots.isEmpty()) return ResultHud.REVEAL + 20;
        for (int x = -3; x < 3; x++) {
            for (int z = -2; z < 2; z++) {
                double h = LootPile.mound(x, z);
                if (h >= 1) mound(x, 0, z, Material.RAW_GOLD_BLOCK);
                if (h == 0.5 || h == 1.5) mound(x, (int) h, z, Material.WAXED_CUT_COPPER_SLAB);
            }
        }
        int[] run = new int[1];
        LootPile.drop(plugin, base, slots, pile, () -> id == pileId, n -> {
            run[0] += slots.get(n - 1).take().value();
            boolean last = n == slots.size(); // 欠片のぶんは最後にまとめて足す
            sum.text(ResultHud.pile(last ? total : Math.min(run[0], total)));
            if (last) Sfx.at(base, "bank", 2, 1);
        });
        return Math.max(ResultHud.REVEAL, LootPile.length(slots.size())) + 20;
    }

    private void mound(int x, int y, int z, Material m) {
        Location l = new Location(world, x, Y + 1 + y, z - 12);
        underPile.put(l, l.getBlock().getBlockData());
        l.getBlock().setType(m, false);
    }

    public void clearResult() {
        pileId++;
        for (Entity e : pile) e.remove();
        props.removeAll(pile);
        pile.clear();
        underPile.forEach((l, b) -> l.getBlock().setBlockData(b, false));
        underPile.clear();
    }

    /** 2tickごと。床でチーム選び、落ちた人を戻す、カウントダウン。 */
    public void tick(int now) {
        if (world == null || match.running()) {
            countdown = -1;
            return;
        }
        practice().tick();
        for (Player p : tutorial.tick()) send(p);
        if (now % 2 != 0) return;
        for (Player p : world.getPlayers()) {
            if (p.getGameMode() == GameMode.SPECTATOR) continue; // 頭になっている人も
            if (p.getLocation().getY() < Y - 10) p.teleport(spawn());
            Location l = p.getLocation();
            boolean door = Math.abs(l.getX() - DOOR_X) < 1.5 && Math.abs(l.getZ() - DOOR_Z) < 1.5 && l.getY() < Y + 3;
            if (!door) atDoor.remove(p.getUniqueId());
            else if (atDoor.merge(p.getUniqueId(), 2, Integer::sum) >= Tutorial.STAND) {
                atDoor.remove(p.getUniqueId());
                teach(p);
                continue;
            }
            Side on = padUnder(l);
            Raider r = match.raider(p);
            if (on == null) stay.remove(p.getUniqueId());
            else if (!stay.contains(p.getUniqueId()) && (r == null || r.side != on)) {
                match.join(p, on);
                practice().enter(p, on);
                practice().game().joined(p, on);
                Sfx.at(p.getLocation(), "join", 0.9, 1);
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
        if (countdown >= 0) status = status.append(Component.text(countdown, NamedTextColor.YELLOW));
        for (TextDisplay b : boards) if (b.isValid()) b.text(status);
        if (countdown > 0 && countdown <= 5)
            for (Player p : world.getPlayers()) {
                Sfx.to(p, "count", 1, 1);
                Titles.count(p, countdown);
            }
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
        closePractice();
        clearResult();
        for (Entity e : props) e.remove();
        props.clear();
    }
}

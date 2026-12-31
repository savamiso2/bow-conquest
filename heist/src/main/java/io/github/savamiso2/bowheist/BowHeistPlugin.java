package io.github.savamiso2.bowheist;

import io.github.savamiso2.bowheist.game.HeistCommand;
import io.github.savamiso2.bowheist.game.Lobby;
import io.github.savamiso2.bowheist.game.Match;
import io.github.savamiso2.bowheist.game.Menu;
import io.github.savamiso2.bowheist.game.PlayerListener;
import io.github.savamiso2.bowheist.hud.PackServer;
import org.bukkit.plugin.java.JavaPlugin;

public final class BowHeistPlugin extends JavaPlugin {
    private Settings settings;
    private Match match;
    private PackServer pack;
    private Lobby lobby;
    private final Menu menu = new Menu(this);
    private org.bukkit.util.CachedServerIcon icon;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        updateConfig();
        settings = new Settings(getConfig());
        try (var in = getResource("server-icon.png")) {
            if (in != null) icon = getServer().loadServerIcon(javax.imageio.ImageIO.read(in));
        } catch (Exception ex) {
            getLogger().warning("サーバー一覧のアイコンを読めません: " + ex.getMessage());
        }
        pack = new PackServer(this);
        pack.start();
        match = new Match(this);
        if (settings.lobbyEnabled) {
            lobby = new Lobby(this, match);
            lobby.load();
            for (org.bukkit.entity.Player p : getServer().getOnlinePlayers()) lobby.send(p);
        }
        getServer().getPluginManager().registerEvents(pack, this);
        getServer().getPluginManager().registerEvents(new PlayerListener(this, match), this);
        HeistCommand cmd = new HeistCommand(this, match);
        getCommand("heist").setExecutor(cmd);
        getCommand("heist").setTabCompleter(cmd);
        getServer().getPluginManager().registerEvents(menu, this);
        getServer().getScheduler().runTaskTimer(this, () -> {
            match.update();
            if (lobby != null) lobby.tick(match.tick());
        }, 1L, 1L);
    }

    /** 前の版が書き出した config.yml のうち、手を加えていない時間だけを新しい初期値にする（1ラウンド6分 → 4分）。 */
    private void updateConfig() {
        var c = getConfig();
        int from = c.contains("config-version", true) ? c.getInt("config-version") : 1;
        if (from >= 3) return;
        if (from < 2 && c.getInt("timing.round-seconds") == 360) {
            c.set("timing.round-seconds", 240);
            if (c.getIntegerList("timing.reinforce-at").equals(java.util.List.of(120, 240))) c.set("timing.reinforce-at", java.util.List.of(80, 160));
            if (c.getInt("delivery.pad-seconds") == 90) c.set("delivery.pad-seconds", 70);
            getLogger().info("config.yml: 1ラウンドを6分から4分にしました（timing.round-seconds）");
        }
        c.set("lobby.auto-start", false); // 0.10.13: 試合は /heist start で始める
        c.set("config-version", 3);
        saveConfig();
    }

    @Override
    public void onDisable() {
        if (match != null) match.stop(false);
        if (pack != null) pack.stop();
        if (lobby != null) lobby.unload();
    }

    /** 設定を読み直す（/heist test reload）。ロビーの作り直しも行う。 */
    public void reloadSettings() {
        reloadConfig();
        settings = new Settings(getConfig());
        if (lobby != null) lobby.load();
    }

    /** 設定を1つ変えて config.yml に書く。すぐ効く。 */
    public void set(String path, boolean on) {
        set(java.util.Map.of(path, on));
    }

    /** まとめて変える。 */
    public void set(java.util.Map<String, ?> values) {
        values.forEach(getConfig()::set);
        saveConfig();
        settings = new Settings(getConfig());
    }

    public org.bukkit.util.CachedServerIcon icon() { return icon; }
    public Settings settings() { return settings; }
    public Match match() { return match; }
    public Lobby lobby() { return lobby; }
    public Menu menu() { return menu; }
}

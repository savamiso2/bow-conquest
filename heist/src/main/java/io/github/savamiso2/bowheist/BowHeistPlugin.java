package io.github.savamiso2.bowheist;

import io.github.savamiso2.bowheist.game.HeistCommand;
import io.github.savamiso2.bowheist.game.Match;
import io.github.savamiso2.bowheist.game.PlayerListener;
import io.github.savamiso2.bowheist.hud.PackServer;
import org.bukkit.plugin.java.JavaPlugin;

public final class BowHeistPlugin extends JavaPlugin {
    private Settings settings;
    private Match match;
    private PackServer pack;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        settings = new Settings(getConfig());
        pack = new PackServer(this);
        pack.start();
        match = new Match(this);
        getServer().getPluginManager().registerEvents(pack, this);
        getServer().getPluginManager().registerEvents(new PlayerListener(this, match), this);
        HeistCommand cmd = new HeistCommand(this, match);
        getCommand("heist").setExecutor(cmd);
        getCommand("heist").setTabCompleter(cmd);
        getServer().getScheduler().runTaskTimer(this, match::update, 1L, 1L);
    }

    @Override
    public void onDisable() {
        if (match != null) match.stop(false);
        if (pack != null) pack.stop();
    }

    public Settings settings() { return settings; }
    public Match match() { return match; }
}

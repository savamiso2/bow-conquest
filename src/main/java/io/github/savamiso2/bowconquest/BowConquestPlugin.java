package io.github.savamiso2.bowconquest;

import io.github.savamiso2.bowconquest.combat.CombatListener;
import io.github.savamiso2.bowconquest.command.BowCommand;
import io.github.savamiso2.bowconquest.gadget.GadgetManager;
import io.github.savamiso2.bowconquest.gadget.TempBlocks;
import io.github.savamiso2.bowconquest.game.GameManager;
import io.github.savamiso2.bowconquest.gui.CharacterMenu;
import io.github.savamiso2.bowconquest.gui.Items;
import io.github.savamiso2.bowconquest.input.InputListener;
import io.github.savamiso2.bowconquest.map.MapGenerator;
import io.github.savamiso2.bowconquest.skill.SkillRegistry;
import io.github.savamiso2.bowconquest.skill.SkillService;
import io.github.savamiso2.bowconquest.skill.SkillTicker;
import io.github.savamiso2.bowconquest.util.Keys;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.plugin.java.JavaPlugin;

public final class BowConquestPlugin extends JavaPlugin {
    private Settings settings;
    private GameManager game;
    private SkillRegistry skills;
    private SkillService skillService;
    private SkillTicker skillTicker;
    private GadgetManager gadgets;
    private TempBlocks tempBlocks;
    private MapGenerator mapGenerator;
    private CharacterMenu characterMenu;
    private Items items;
    private io.github.savamiso2.bowconquest.hud.GlyphHud glyphHud;
    private io.github.savamiso2.bowconquest.hud.PostFx postFx;
    private io.github.savamiso2.bowconquest.hud.PackServer packServer;
    private io.github.savamiso2.bowconquest.skill.Passives passives;
    private io.github.savamiso2.bowconquest.util.Vfx vfx;
    private io.github.savamiso2.bowconquest.hud.Feed feed;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        Keys.init(this);
        settings = new Settings(getConfig());
        glyphHud = new io.github.savamiso2.bowconquest.hud.GlyphHud(this);
        postFx = new io.github.savamiso2.bowconquest.hud.PostFx(this);
        packServer = new io.github.savamiso2.bowconquest.hud.PackServer(this);
        packServer.start();
        skillTicker = new SkillTicker();
        vfx = new io.github.savamiso2.bowconquest.util.Vfx(this);
        passives = new io.github.savamiso2.bowconquest.skill.Passives(this);
        feed = new io.github.savamiso2.bowconquest.hud.Feed(this);
        gadgets = new GadgetManager(this);
        tempBlocks = new TempBlocks(this);
        skills = new SkillRegistry(this);
        skillService = new SkillService(this);
        items = new Items(this);
        characterMenu = new CharacterMenu(this);
        mapGenerator = new MapGenerator(this);
        game = new GameManager(this);

        getServer().getPluginManager().registerEvents(new CombatListener(this), this);
        getServer().getPluginManager().registerEvents(new InputListener(this), this);
        getServer().getPluginManager().registerEvents(characterMenu, this);
        getServer().getPluginManager().registerEvents(packServer, this);

        BowCommand cmd = new BowCommand(this);
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, e -> {
            e.registrar().register("bowconquest", "弓PvP 拠点占領戦", java.util.List.of("bp"), cmd);
        });
        getLogger().info("BowConquest を読み込みました（スキル " + skills.all().size() + " 個）");
    }

    @Override
    public void onDisable() {
        if (game != null) game.shutdown();
        if (packServer != null) packServer.stop();
    }

    public void reload() {
        reloadConfig();
        settings = new Settings(getConfig());
    }

    public Location lobby() {
        World w = settings.lobbyWorld.isEmpty() ? Bukkit.getWorlds().getFirst() : Bukkit.getWorld(settings.lobbyWorld);
        if (w == null) w = Bukkit.getWorlds().getFirst();
        if (settings.lobbyWorld.isEmpty()) return w.getSpawnLocation();
        return new Location(w, settings.lobbyX, settings.lobbyY, settings.lobbyZ);
    }

    public Settings settings() { return settings; }
    public GameManager game() { return game; }
    public SkillRegistry skills() { return skills; }
    public SkillService skillService() { return skillService; }
    public SkillTicker skillTicker() { return skillTicker; }
    public GadgetManager gadgets() { return gadgets; }
    public TempBlocks tempBlocks() { return tempBlocks; }
    public MapGenerator mapGenerator() { return mapGenerator; }
    public CharacterMenu characterMenu() { return characterMenu; }
    public Items items() { return items; }
    public io.github.savamiso2.bowconquest.hud.GlyphHud glyphHud() { return glyphHud; }
    public io.github.savamiso2.bowconquest.hud.PostFx postFx() { return postFx; }
    public io.github.savamiso2.bowconquest.hud.PackServer packServer() { return packServer; }
    public io.github.savamiso2.bowconquest.skill.Kits kits() { return skills.kits; }
    public io.github.savamiso2.bowconquest.skill.Passives passives() { return passives; }
    public io.github.savamiso2.bowconquest.util.Vfx vfx() { return vfx; }
    public io.github.savamiso2.bowconquest.hud.Feed feed() { return feed; }
}

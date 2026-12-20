package io.github.savamiso2.bowconquest;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** config.yml の値をまとめて持つ。/bp reload で作り直す。 */
public final class Settings {

    public record ScaleRow(int players, int points, String mapSize, int respawnSeconds, int targetScore) {}
    public record MapSize(int length, int width) {}

    public final int minPlayers, durationSeconds, pickSeconds, countdownSeconds, endSeconds, pointsPerSecond;
    public final List<ScaleRow> scaling = new ArrayList<>();
    public final int underdogBonusSeconds, spawnInvulnTicks;
    public final double baseIntruderDamage;

    public final double captureRadius;
    public final int captureSeconds, captureMaxCounted, ammoRefillTicks, safeSpawnRadius;
    public final double healPerSecond;

    public final double maxHealth, dmgFullHead, dmgFullBody, dmgHalf, dmgWeak, fullCharge, halfCharge, headBand, hitKnockback;
    public final int arrowsOnSpawn, maxArrows;

    public final double ultNeeded, ultPerDamage, ultPerCaptureSecond, ultPerCaptureComplete;
    public final int actionbarInterval;

    public final String worldName;
    public final int baseY, blocksPerTick;
    public final boolean regenerateEachMatch;
    public final Map<String, MapSize> sizes = new HashMap<>();
    private final Map<String, BlockData> palette = new HashMap<>();

    public final boolean modelsEnabled;
    public final boolean gadgetModels;
    /** スペクテイター中のキャラ選択をDialogにする（チェストが押せないサーバー向けの逃げ道）。 */
    public final boolean spectatorDialog;
    public final String modelNamespace;

    public final boolean packEnabled, packRequired;
    public final int packPort;
    public final String packHost, packUrl, packPrompt;

    public final String lobbyWorld;
    public final double lobbyX, lobbyY, lobbyZ;

    public Settings(FileConfiguration c) {
        minPlayers = c.getInt("match.min-players", 2);
        durationSeconds = c.getInt("match.duration-seconds", 720);
        pickSeconds = c.getInt("match.pick-seconds", 25);
        countdownSeconds = c.getInt("match.countdown-seconds", 5);
        endSeconds = c.getInt("match.end-seconds", 10);
        pointsPerSecond = c.getInt("match.points-per-second-per-point", 1);
        for (Map<?, ?> m : c.getMapList("match.scaling")) {
            scaling.add(new ScaleRow(num(m, "players", 0), num(m, "points", 3), String.valueOf(m.get("map-size") == null ? "medium" : m.get("map-size")),
                    num(m, "respawn-seconds", 8), num(m, "target-score", 500)));
        }
        if (scaling.isEmpty()) scaling.add(new ScaleRow(0, 3, "medium", 8, 500));
        scaling.sort((a, b) -> Integer.compare(a.players(), b.players()));
        underdogBonusSeconds = c.getInt("match.underdog-respawn-bonus-seconds", 2);
        spawnInvulnTicks = c.getInt("match.spawn-invulnerable-ticks", 40);
        baseIntruderDamage = c.getDouble("match.base-intruder-damage", 4);

        captureRadius = c.getDouble("capture.radius", 4.5);
        captureSeconds = c.getInt("capture.seconds-to-capture", 8);
        captureMaxCounted = c.getInt("capture.max-counted-players", 3);
        ammoRefillTicks = c.getInt("capture.ammo-refill-interval-ticks", 40);
        healPerSecond = c.getDouble("capture.heal-per-second", 1);
        safeSpawnRadius = c.getInt("capture.safe-spawn-enemy-radius", 15);

        maxHealth = c.getDouble("bow.max-health", 20);
        dmgFullHead = c.getDouble("bow.damage.full-head", 14);
        dmgFullBody = c.getDouble("bow.damage.full-body", 7);
        dmgHalf = c.getDouble("bow.damage.half", 4);
        dmgWeak = c.getDouble("bow.damage.weak", 2);
        fullCharge = c.getDouble("bow.full-charge", 0.95);
        halfCharge = c.getDouble("bow.half-charge", 0.5);
        headBand = c.getDouble("bow.headshot-band", 0.45);
        arrowsOnSpawn = c.getInt("bow.arrows-on-spawn", 16);
        maxArrows = c.getInt("bow.max-arrows", 24);
        hitKnockback = c.getDouble("bow.hit-knockback", 0.35);

        ultNeeded = c.getDouble("ult.charge-needed", 60);
        ultPerDamage = c.getDouble("ult.per-damage", 1);
        ultPerCaptureSecond = c.getDouble("ult.per-capture-second", 1);
        ultPerCaptureComplete = c.getDouble("ult.per-capture-complete", 8);
        actionbarInterval = Math.max(1, c.getInt("hud.actionbar-interval-ticks", 4));

        worldName = c.getString("map.world-name", "bowpvp_arena");
        baseY = c.getInt("map.base-y", 64);
        regenerateEachMatch = c.getBoolean("map.regenerate-each-match", true);
        blocksPerTick = Math.max(1000, c.getInt("map.blocks-per-tick", 40000));
        ConfigurationSection s = c.getConfigurationSection("map.sizes");
        if (s != null) for (String k : s.getKeys(false)) {
            sizes.put(k, new MapSize(s.getInt(k + ".length", 120), s.getInt(k + ".width", 70)));
        }
        sizes.putIfAbsent("small", new MapSize(96, 56));
        sizes.putIfAbsent("medium", new MapSize(124, 72));
        sizes.putIfAbsent("large", new MapSize(164, 92));
        ConfigurationSection p = c.getConfigurationSection("map.palette");
        if (p != null) for (String k : p.getKeys(false)) {
            try {
                palette.put(k, Bukkit.createBlockData(p.getString(k, "minecraft:stone")));
            } catch (IllegalArgumentException e) {
                Bukkit.getLogger().warning("[BowConquest] palette." + k + " が読めません: " + p.getString(k));
            }
        }

        packEnabled = c.getBoolean("resource-pack.enabled", true);
        packRequired = c.getBoolean("resource-pack.required", true);
        packPort = c.getInt("resource-pack.port", 8163);
        String host = c.getString("resource-pack.public-host", "");
        if (host == null || host.isBlank()) host = Bukkit.getIp();
        packHost = host == null ? "" : host.trim();
        packUrl = c.getString("resource-pack.url", "").trim();
        packPrompt = c.getString("resource-pack.prompt", "弓PvPの専用リソースパック（アイコン・HUD・画面エフェクト）を適用します");
        String vis = String.valueOf(c.get("visuals.enabled", "auto"));
        boolean delivering = packEnabled;
        modelsEnabled = vis.equalsIgnoreCase("auto") ? delivering : Boolean.parseBoolean(vis);
        gadgetModels = modelsEnabled && c.getBoolean("visuals.gadget-models", false);
        spectatorDialog = c.getBoolean("visuals.spectator-dialog", false);
        modelNamespace = "bowconquest";

        lobbyWorld = c.getString("lobby.world", "");
        lobbyX = c.getDouble("lobby.x");
        lobbyY = c.getDouble("lobby.y");
        lobbyZ = c.getDouble("lobby.z");
    }

    private static int num(Map<?, ?> m, String k, int def) {
        Object o = m.get(k);
        return o instanceof Number n ? n.intValue() : def;
    }

    /** パレットのブロック。無ければ fallback。 */
    public BlockData block(String key, Material fallback) {
        BlockData d = palette.get(key);
        return d != null ? d.clone() : fallback.createBlockData();
    }

    public ScaleRow scaleFor(int players) {
        ScaleRow pick = scaling.getFirst();
        for (ScaleRow r : scaling) if (players >= r.players()) pick = r;
        return pick;
    }

    public MapSize size(String name) {
        return sizes.getOrDefault(name, sizes.get("medium"));
    }
}

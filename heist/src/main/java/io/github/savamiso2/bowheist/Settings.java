package io.github.savamiso2.bowheist;

import org.bukkit.configuration.file.FileConfiguration;

import java.util.List;

/** config.yml の中身。 */
public final class Settings {
    public final String worldName;
    public final int prepSeconds, shopSeconds, extractSeconds, respawnSeconds, resultSeconds;
    public final int[] floorSeconds, exitOpenSeconds;
    public final double wipePenalty;
    public final int startingVault;
    public final boolean packEnabled, packRequired;
    public final int packPort;
    public final String packHost, packUrl, packPrompt;

    public Settings(FileConfiguration c) {
        worldName = c.getString("world-name", "bowheist");
        prepSeconds = c.getInt("timing.prep-seconds", 60);
        shopSeconds = c.getInt("timing.shop-seconds", 60);
        extractSeconds = c.getInt("timing.extract-seconds", 3);
        respawnSeconds = c.getInt("timing.respawn-seconds", 30);
        resultSeconds = c.getInt("timing.result-seconds", 20);
        floorSeconds = ints(c.getIntegerList("timing.floor-seconds"), 420, 420, 480);
        exitOpenSeconds = ints(c.getIntegerList("timing.exit-open-seconds"), 180, 180, 240);
        wipePenalty = c.getDouble("wipe-penalty", 0.10);
        startingVault = c.getInt("starting-vault", 100);
        packEnabled = c.getBoolean("resource-pack.enabled", true);
        packPort = c.getInt("resource-pack.port", 8163);
        packHost = c.getString("resource-pack.public-host", "");
        packUrl = c.getString("resource-pack.url", "");
        packRequired = c.getBoolean("resource-pack.required", true);
        packPrompt = c.getString("resource-pack.prompt", "専用リソースパックを適用します");
    }

    private static int[] ints(List<Integer> l, int... def) {
        int[] out = def.clone();
        for (int i = 0; i < Math.min(l.size(), out.length); i++) out[i] = l.get(i);
        return out;
    }
}

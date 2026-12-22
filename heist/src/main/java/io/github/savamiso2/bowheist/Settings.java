package io.github.savamiso2.bowheist;

import org.bukkit.configuration.file.FileConfiguration;

import java.util.List;

/** config.yml の中身。 */
public final class Settings {
    public final String worldName;
    public final int loadoutSeconds, roundSeconds, resultSeconds;
    public final int[] reinforceAt;
    public final double[] roundMult;
    public final int firstPadSeconds, padSeconds, padWarning, restSeconds;
    public final boolean packEnabled, packRequired;
    public final int packPort;
    public final String packHost, packUrl, packPrompt;

    public Settings(FileConfiguration c) {
        worldName = c.getString("world-name", "bowheist");
        loadoutSeconds = c.getInt("timing.loadout-seconds", 40);
        roundSeconds = c.getInt("timing.round-seconds", 360);
        resultSeconds = c.getInt("timing.result-seconds", 20);
        reinforceAt = ints(c.getIntegerList("timing.reinforce-at"), 120, 240);
        roundMult = doubles(c.getDoubleList("round-multiplier"), 1.0, 1.3, 1.7);
        firstPadSeconds = c.getInt("delivery.first-pad-seconds", 30);
        padSeconds = c.getInt("delivery.pad-seconds", 90);
        padWarning = c.getInt("delivery.pad-warning-seconds", 15);
        restSeconds = c.getInt("delivery.rest-seconds", 3);
        packEnabled = c.getBoolean("resource-pack.enabled", true);
        packPort = c.getInt("resource-pack.port", 8163);
        packHost = c.getString("resource-pack.public-host", "");
        packUrl = c.getString("resource-pack.url", "");
        packRequired = c.getBoolean("resource-pack.required", true);
        packPrompt = c.getString("resource-pack.prompt", "専用リソースパックを適用します");
    }

    public double mult(int round) {
        return roundMult[Math.min(round, roundMult.length - 1)];
    }

    private static int[] ints(List<Integer> l, int... def) {
        int[] out = def.clone();
        for (int i = 0; i < Math.min(l.size(), out.length); i++) out[i] = l.get(i);
        return out;
    }

    private static double[] doubles(List<Double> l, double... def) {
        double[] out = def.clone();
        for (int i = 0; i < Math.min(l.size(), out.length); i++) out[i] = l.get(i);
        return out;
    }
}

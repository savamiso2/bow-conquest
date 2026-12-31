package io.github.savamiso2.bowheist;

import org.bukkit.configuration.file.FileConfiguration;

import java.util.List;

/** config.yml の中身。 */
public final class Settings {
    public final String worldName;
    /** 1層・2層・3層のマップのシード。0 ならその層は試合ごとに新しいマップ。 */
    public final long[] mapSeeds = new long[3];
    /** 1層に手作りマップを使う（false なら自動生成）。 */
    public final boolean handMap;
    public final int loadoutSeconds, roundSeconds, resultSeconds;
    public final int[] reinforceAt;
    public final double[] roundMult;
    public final int firstPadSeconds, padSeconds, padWarning, restSeconds;
    public final boolean packEnabled, packRequired;
    public final int packPort;
    public final String packHost, packUrl, packPrompt;
    public final String lobbyWorld;
    /** 逆転の仕組み: 賞金首の宝と、負けた側の倍率。 */
    public final boolean wanted, boost, loot, crawlRevive;
    /** ON になっている特殊イベント。 */
    public final java.util.Set<io.github.savamiso2.bowheist.game.GameEvent> events = java.util.EnumSet.noneOf(io.github.savamiso2.bowheist.game.GameEvent.class);
    public final boolean lobbyEnabled, lobbyAutoStart;
    /** 傷を負わないままこの秒数たつと体力が戻り始める。0 なら戻らない。 */
    public final int healAfter;
    public final int lobbyMinPlayers, lobbyCountdown;

    public Settings(FileConfiguration c) {
        worldName = c.getString("world-name", "bowheist");
        long[] defSeeds = {1001, 2002, 3003};
        List<Long> ls = c.getLongList("map-seeds");
        for (int i = 0; i < 3; i++) mapSeeds[i] = i < ls.size() ? ls.get(i) : defSeeds[i];
        handMap = c.getBoolean("hand-made-map", true);
        loadoutSeconds = c.getInt("timing.loadout-seconds", 40);
        roundSeconds = c.getInt("timing.round-seconds", 240);
        resultSeconds = c.getInt("timing.result-seconds", 20);
        reinforceAt = ints(c.getIntegerList("timing.reinforce-at"), 80, 160);
        healAfter = c.getInt("heal-after-seconds", 8);
        roundMult = doubles(c.getDoubleList("round-multiplier"), 1.0, 1.3, 1.7);
        firstPadSeconds = c.getInt("delivery.first-pad-seconds", 30);
        padSeconds = c.getInt("delivery.pad-seconds", 70);
        padWarning = c.getInt("delivery.pad-warning-seconds", 15);
        restSeconds = c.getInt("delivery.rest-seconds", 3);
        wanted = c.getBoolean("comeback.wanted", true);
        for (var e : io.github.savamiso2.bowheist.game.GameEvent.values()) if (c.getBoolean(e.path, true)) events.add(e);
        loot = c.getBoolean("comeback.loot", true);
        boost = c.getBoolean("comeback.boost", true);
        crawlRevive = c.getBoolean("comeback.crawl-revive", true);
        packEnabled = c.getBoolean("resource-pack.enabled", true);
        packPort = c.getInt("resource-pack.port", 8163);
        packHost = c.getString("resource-pack.public-host", "");
        packUrl = c.getString("resource-pack.url", "");
        packRequired = c.getBoolean("resource-pack.required", true);
        packPrompt = c.getString("resource-pack.prompt", "専用リソースパックを適用します");
        lobbyEnabled = c.getBoolean("lobby.enabled", true);
        lobbyWorld = c.getString("lobby.world-name", "bowheist_lobby");
        lobbyAutoStart = c.getBoolean("lobby.auto-start", false);
        lobbyMinPlayers = c.getInt("lobby.min-players", 4);
        lobbyCountdown = c.getInt("lobby.countdown-seconds", 30);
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

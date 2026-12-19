package io.github.savamiso2.bowconquest.hud;

import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.game.GamePlayer;
import net.kyori.adventure.key.Key;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 画面エフェクト（26.3 のポストエフェクト）。中身はリソースパックの post_effect/*.json。
 * 状態（倒れている、瀕死）から毎tick「出すべき一覧」を作り、変わったときだけ送る。
 * 一時的なもの（閃光、凍結など）は pulse で時間指定。
 */
public final class PostFx {
    public static final Key DOWNED = key("downed");
    public static final Key LOW_HEALTH = key("low_health");
    public static final Key FLASHED = key("flashed");
    public static final Key SCOPE = key("scope");
    public static final Key FROST = key("frost");
    public static final Key SMOKE = key("smoke");
    private static final List<Key> ALL = List.of(DOWNED, LOW_HEALTH, FLASHED, SCOPE, FROST, SMOKE);
    /** 重ねる順（後ろほど上）。 */
    private static final List<Key> ORDER = List.of(SMOKE, FROST, LOW_HEALTH, SCOPE, DOWNED, FLASHED);

    private final BowConquestPlugin plugin;
    private final Map<UUID, Map<Key, Integer>> pulses = new HashMap<>();
    private final Map<UUID, List<Key>> sent = new HashMap<>();

    public PostFx(BowConquestPlugin plugin) {
        this.plugin = plugin;
    }

    private static Key key(String id) {
        return Key.key("bowconquest", id);
    }

    public boolean enabled() {
        return plugin.settings().modelsEnabled;
    }

    /** ticks のあいだエフェクトを出す（延長はするが短くはしない）。 */
    public void pulse(Player p, Key effect, int ticks) {
        if (!enabled() || p == null) return;
        int until = plugin.game().tick() + ticks;
        pulses.computeIfAbsent(p.getUniqueId(), k -> new HashMap<>()).merge(effect, until, Math::max);
    }

    public void cancel(Player p, Key effect) {
        Map<Key, Integer> m = pulses.get(p.getUniqueId());
        if (m != null) m.remove(effect);
    }

    /** 毎tick呼ぶ。 */
    public void tick(Iterable<GamePlayer> players) {
        if (!enabled()) return;
        int now = plugin.game().tick();
        for (GamePlayer gp : players) {
            Player p = gp.player();
            if (p == null) continue;
            LinkedHashSet<Key> want = new LinkedHashSet<>();
            Map<Key, Integer> m = pulses.get(p.getUniqueId());
            if (m != null) {
                m.values().removeIf(until -> until <= now);
                want.addAll(m.keySet());
            }
            if (gp.state == GamePlayer.State.DEAD) want.add(DOWNED);
            else if (gp.alive() && p.getHealth() <= 6) want.add(LOW_HEALTH);
            if (gp.alive() && gp.sniperUntil > now) want.add(SCOPE);
            List<Key> list = new ArrayList<>();
            for (Key k : ORDER) if (want.contains(k)) list.add(k);
            if (!list.equals(sent.get(p.getUniqueId()))) {
                List<Key> keep = new ArrayList<>();
                for (Key k : p.postEffects().values()) if (!ALL.contains(k)) keep.add(k);
                keep.addAll(list);
                p.postEffects().set(keep);
                sent.put(p.getUniqueId(), list);
            }
        }
    }

    public void clear(Player p) {
        pulses.remove(p.getUniqueId());
        if (sent.remove(p.getUniqueId()) != null) {
            List<Key> keep = new ArrayList<>();
            for (Key k : p.postEffects().values()) if (!ALL.contains(k)) keep.add(k);
            p.postEffects().set(keep);
        }
    }
}

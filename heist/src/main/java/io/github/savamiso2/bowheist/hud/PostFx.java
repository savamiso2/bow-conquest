package io.github.savamiso2.bowheist.hud;

import net.kyori.adventure.key.Key;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 画面エフェクト（26.3 のポストエフェクト）。出したい一覧が変わった時だけ送る。 */
public final class PostFx {
    public static final Key CARRY = key("carry"), LOW_HEALTH = key("low_health"), DOWNED = key("downed"),
            SMOKE = key("smoke"), SMOKE_EDGE = key("smoke_edge"), EXTRACT = key("extract"), BLACKOUT = key("blackout");
    /** 重ねる順（後ろほど上）。 */
    public static final List<Key> ORDER = List.of(BLACKOUT, SMOKE_EDGE, SMOKE, CARRY, LOW_HEALTH, DOWNED, EXTRACT);

    private final Map<UUID, List<Key>> sent = new HashMap<>();
    private final Map<UUID, Map<Key, Integer>> pulses = new HashMap<>();

    private static Key key(String id) {
        return Key.key("bowheist", id);
    }

    public void pulse(Player p, Key k, int untilTick) {
        pulses.computeIfAbsent(p.getUniqueId(), u -> new HashMap<>()).merge(k, untilTick, Math::max);
    }

    public boolean pulsing(Player p, Key k, int now) {
        Map<Key, Integer> m = pulses.get(p.getUniqueId());
        return m != null && m.getOrDefault(k, -1) > now;
    }

    public void apply(Player p, java.util.Set<Key> want, int now) {
        Map<Key, Integer> m = pulses.get(p.getUniqueId());
        if (m != null) {
            m.values().removeIf(t -> t <= now);
            want.addAll(m.keySet());
        }
        if (want.contains(SMOKE)) want.remove(SMOKE_EDGE);
        List<Key> list = new ArrayList<>();
        for (Key k : ORDER) if (want.contains(k)) list.add(k);
        if (list.equals(sent.get(p.getUniqueId()))) return;
        List<Key> keep = new ArrayList<>();
        for (Key k : p.postEffects().values()) if (!ORDER.contains(k)) keep.add(k);
        keep.addAll(list);
        p.postEffects().set(keep);
        sent.put(p.getUniqueId(), list);
    }

    public void clear(Player p) {
        pulses.remove(p.getUniqueId());
        if (sent.remove(p.getUniqueId()) != null) {
            List<Key> keep = new ArrayList<>();
            for (Key k : p.postEffects().values()) if (!ORDER.contains(k)) keep.add(k);
            p.postEffects().set(keep);
        }
    }
}

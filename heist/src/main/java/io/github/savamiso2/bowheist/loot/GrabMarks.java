package io.github.savamiso2.bowheist.loot;

import io.github.savamiso2.bowheist.game.Match;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * いま左クリックしたら掴む物を囲む枠。狙っている本人にだけ見える。掴むと内へ閉じて消える。
 * 枠は文字1つで、大きさと出た時刻を文字の色で送り、絵と動きはシェーダー（tools/shaders/text.*）が作る。
 */
final class GrabMarks {
    /** 枠の色: 今掴めば持ち上がる / まだ重い（人手がいる） / 今は掴めない / 頭。 */
    static final int READY = 0, HEAVY = 1, FULL = 2, HEAD = 3;
    private static final Key FONT = Key.key("bowheist", "beam");
    private static final int GLYPH = 0xE200, TAKEN = 4, CLOSE_TICKS = 7;
    /** 1人で持ち上げられる重さ。これより重いと引きずる。 */
    private static final double ALONE = LootManager.STRENGTH / BigLoot.G;

    private static final class Mark {
        TextDisplay d;
        BigLoot loot;
        long born;
        int kind, width, height, seen, takenAt = -1;
    }

    private final Plugin plugin;
    private final Map<UUID, Mark> marks = new HashMap<>();

    GrabMarks(Plugin plugin) {
        this.plugin = plugin;
    }

    static int kind(BigLoot b, int friends) {
        return friends >= Match.MAX_PER_TEAM ? FULL : b.isHead() ? HEAD : b.mass > ALONE * (friends + 1) ? HEAVY : READY;
    }

    /** p が b を狙っている。friends はもう掴んでいる味方の数。 */
    void show(Player p, BigLoot b, int friends, int now) {
        Mark m = marks.computeIfAbsent(p.getUniqueId(), u -> new Mark());
        long clock = b.world.getGameTime();
        if (m.loot != b || m.takenAt >= 0) {
            m.loot = b;
            m.born = clock;
            m.width = m.height = 0;
            m.takenAt = -1;
        }
        m.seen = now;
        m.kind = kind(b, friends);
        place(p, m, clock);
    }

    /** p が b を掴んだ。出ていた枠を閉じる。 */
    void taken(Player p, BigLoot b, int now) {
        Mark m = marks.get(p.getUniqueId());
        if (m == null || m.loot != b || m.takenAt >= 0) return;
        m.takenAt = now;
        m.born = b.world.getGameTime();
    }

    private void place(Player p, Mark m, long clock) {
        fit(p, m);
        // 時刻は下8bitだけ送るので、長く狙っていても一周しないよう出た時刻を進める
        if (m.takenAt < 0 && clock - m.born > 120) m.born = clock - 60;
        Component text = Component.text((char) (GLYPH + m.kind + (m.takenAt >= 0 ? TAKEN : 0)),
                TextColor.color(m.width, m.height, (int) (m.born % 24000 & 255))).font(FONT);
        Location at = m.loot.location();
        at.setYaw(0);
        at.setPitch(0);
        if (m.d == null || !m.d.isValid() || m.d.getWorld() != at.getWorld()) {
            if (m.d != null) m.d.remove();
            m.d = at.getWorld().spawn(at, TextDisplay.class, d -> {
                d.setVisibleByDefault(false);
                d.text(text);
                d.setTextOpacity(GrabBeams.MARK);
                d.setBackgroundColor(Color.fromARGB(0));
                d.setBrightness(new Display.Brightness(15, 15));
                d.setTeleportDuration(2);
                d.setViewRange(2f);
                d.setPersistent(false);
                d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(0.001f), new Quaternionf()));
            });
            p.showEntity(plugin, m.d);
            return;
        }
        m.d.text(text);
        // 別の物へ移るときは、滑らせずにその場所へ出す
        m.d.setTeleportDuration(m.born == clock && m.takenAt < 0 ? 0 : 2);
        m.d.teleport(at);
    }

    /** 見ている人の画面で、物がちょうど収まる枠の大きさ（1/64 ブロック）を測る。 */
    private static void fit(Player p, Mark m) {
        Location eye = p.getEyeLocation();
        double yaw = Math.toRadians(eye.getYaw());
        Vector3d right = new Vector3d(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vector dv = eye.getDirection();
        Vector3d look = new Vector3d(dv.getX(), dv.getY(), dv.getZ()), up = new Vector3d(right).cross(look);
        Vector3d from = new Vector3d(m.loot.pos).sub(eye.getX(), eye.getY(), eye.getZ());
        double z0 = Math.max(0.5, from.dot(look)), x0 = from.dot(right) / z0, y0 = from.dot(up) / z0, w = 0, h = 0;
        for (int i = 0; i < 8; i++) {
            Vector3d c = m.loot.rot.transform(new Vector3d((i & 1) == 0 ? -m.loot.half.x : m.loot.half.x,
                    (i & 2) == 0 ? -m.loot.half.y : m.loot.half.y, (i & 4) == 0 ? -m.loot.half.z : m.loot.half.z)).add(from);
            double z = Math.max(0.5, c.dot(look));
            w = Math.max(w, Math.abs(c.dot(right) / z - x0) * z0);
            h = Math.max(h, Math.abs(c.dot(up) / z - y0) * z0);
        }
        m.width = ease(m.width, w);
        m.height = ease(m.height, h);
    }

    /** 枠の大きさは少しずつ合わせる（物が転がっても、がたつかない）。 */
    private static int ease(int now, double want) {
        int to = (int) Math.round(Math.min(3.9, want + 0.05) * 64);
        return now == 0 ? to : now + (int) Math.round((to - now) * 0.5);
    }

    /** 狙いを外した人の枠を消し、掴んだ人の枠を閉じきる。 */
    void sweep(int now) {
        for (Iterator<Map.Entry<UUID, Mark>> it = marks.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            Mark m = en.getValue();
            Player p = plugin.getServer().getPlayer(en.getKey());
            boolean closing = m.takenAt >= 0 && now - m.takenAt < CLOSE_TICKS;
            if (p != null && closing) {
                place(p, m, m.loot.world.getGameTime());
            } else if (p == null || m.takenAt >= 0 || m.seen != now) {
                if (m.d != null) m.d.remove();
                it.remove();
            }
        }
    }

    void clear() {
        for (Mark m : marks.values()) if (m.d != null) m.d.remove();
        marks.clear();
    }
}

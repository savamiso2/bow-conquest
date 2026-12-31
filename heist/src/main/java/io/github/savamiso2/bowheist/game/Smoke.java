package io.github.savamiso2.bowheist.game;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * 煙矢の煙。透けない煙のかたまりを重ねて、外からも中の人が見えないようにする。
 * 1つ1つはフォント bowheist:beam の1文字で、絵と動きは tools/shaders/text.*（smokePuff）が描く。中にいる人の画面は PostFx.SMOKE。
 */
final class Smoke {
    /** 出ている長さ（tick）。text.vsh の 160 と同じ。 */
    static final int LIFE = 160;
    /** 目がこの距離まで入ると煙の中、そこから EDGE までは、ふち。 */
    static final double INSIDE = 3.5, EDGE = 4.5;
    private static final int RING = 16;

    final Location center;
    private final int until;
    private final List<TextDisplay> puffs = new ArrayList<>();

    Smoke(Location at, int tick) {
        center = at;
        until = tick + LIFE;
        puff(new Vector3f(0, 0.6f, 0), 3.2f, 0);
        // 球の表面に均等に置く。床より下になる分は、床の近くへ寄せる
        for (int i = 0; i < RING; i++) {
            double y = 1 - (i + 0.5) * 2 / RING, r = Math.sqrt(1 - y * y), a = i * 2.39996;
            puff(new Vector3f((float) (Math.cos(a) * r * 2.9), (float) Math.max(-0.1, y * 2.5), (float) (Math.sin(a) * r * 2.9)), 2.1f, i + 1);
        }
    }

    private void puff(Vector3f off, float radius, int seed) {
        long clock = center.getWorld().getGameTime();
        Component text = Component.text("\uE300", TextColor.color(Math.round(radius * 32), seed, (int) (clock % 24000 & 255))).font(Key.key("bowheist", "beam"));
        Location l = center.clone().add(off.x, off.y, off.z);
        l.setYaw(0);
        l.setPitch(0);
        int block = center.getBlock().getLightFromBlocks(), sky = center.getBlock().getLightFromSky();
        puffs.add(center.getWorld().spawn(l, TextDisplay.class, d -> {
            d.text(text);
            d.setTextOpacity((byte) 250);
            d.setBackgroundColor(Color.fromARGB(0));
            d.setBrightness(new Display.Brightness(Math.max(8, block), sky)); // 暗い所でも、煙があることは分かる明るさ
            d.setViewRange(2f);
            d.setPersistent(false);
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(0.001f), new Quaternionf()));
        }));
    }

    boolean over(int tick) {
        return tick >= until;
    }

    void remove() {
        for (TextDisplay d : puffs) d.remove();
        puffs.clear();
    }
}

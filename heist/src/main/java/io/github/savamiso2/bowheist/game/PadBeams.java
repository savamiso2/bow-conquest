package io.github.savamiso2.bowheist.game;

import io.github.savamiso2.bowheist.loot.Items;
import io.github.savamiso2.bowheist.world.Dungeon.PadState;
import io.github.savamiso2.bowheist.world.Floor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * 搬入口の光の柱。開くと床からチームの色の柱が伸び、閉じると縮んで消える。次に開く場所には白く低い柱が出る。
 */
final class PadBeams {
    private static final float HEIGHT = 7, NEXT_HEIGHT = 1.6f, FLAT = 0.02f;
    private static final int GROW = 24, SHRINK = 12;

    private final Plugin plugin;
    private final Map<Floor.Exit, ItemDisplay> beams = new HashMap<>();

    PadBeams(Plugin plugin) {
        this.plugin = plugin;
    }

    void set(Floor.Exit e, PadState state) {
        ItemDisplay d = beams.get(e);
        if (state == PadState.CLOSED) {
            if (beams.remove(e) == null) return;
            size(d, e, FLAT, SHRINK);
            Bukkit.getScheduler().runTaskLater(plugin, d::remove, SHRINK + 1L);
            return;
        }
        String model = state == PadState.NEXT ? "next" : e.side() == Side.RED ? "red" : "blue";
        float to = state == PadState.NEXT ? NEXT_HEIGHT : room(e);
        if (d != null && d.isValid()) {
            // 予告の柱がそのまま伸びて開く
            d.setItemStack(Items.beam(model));
            size(d, e, to, GROW);
            return;
        }
        ItemDisplay n = e.center().getWorld().spawn(e.center(), ItemDisplay.class, b -> {
            b.setItemStack(Items.beam(model));
            b.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            b.setBrightness(new Display.Brightness(15, 15));
            b.setViewRange(4f); // 遠くからも目印になるように
            b.setPersistent(false);
            b.setTransformation(shape(e, FLAT));
        });
        beams.put(e, n);
        // 出した直後は補間が効かないので、少し待ってから伸ばす
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (beams.get(e) == n && n.isValid() && n.getInterpolationDuration() == 0) size(n, e, to, GROW);
        }, 2L);
    }

    /** 柱の高さ。 */
    double height(Floor.Exit e) {
        return room(e);
    }

    /** 搬入された時に、柱がふくらんで戻る。 */
    void pulse(Floor.Exit e) {
        ItemDisplay d = beams.get(e);
        if (d == null || !d.isValid()) return;
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(3);
        d.setTransformation(shape(e, room(e), 1.3f));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (beams.get(e) == d && d.isValid()) size(d, e, room(e), 12);
        }, 4L);
    }

    /** 停電の間、柱のふちを光らせる。色は blackout のシェーダーが残す、あざやかな色。 */
    void glow(boolean on) {
        beams.forEach((e, d) -> {
            if (!d.isValid() || d.isGlowing() == on) return;
            d.setGlowColorOverride(org.bukkit.Color.fromRGB(e.side() == Side.RED ? 0xFF4A3C : 0x3C9BFF));
            d.setGlowing(on);
        });
    }

    void clear() {
        beams.values().forEach(ItemDisplay::remove);
        beams.clear();
    }

    private static void size(ItemDisplay d, Floor.Exit e, float height, int ticks) {
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(ticks);
        d.setTransformation(shape(e, height));
    }

    /** 床から height だけ伸びた筒。床とちらつかないよう、少し浮かせて少し細くする。 */
    private static Transformation shape(Floor.Exit e, float height) {
        return shape(e, height, 1);
    }

    private static Transformation shape(Floor.Exit e, float height, float k) {
        float wide = ((float) (e.pad().getMaxX() - e.pad().getMinX()) - 0.06f) * k;
        return new Transformation(new Vector3f(0, height / 2 + 0.02f, 0), new Quaternionf(), new Vector3f(wide, height, wide), new Quaternionf());
    }

    /** 天井に突き抜けない高さ。 */
    private static float room(Floor.Exit e) {
        for (int y = 1; y < HEIGHT; y++) {
            Location l = e.center().clone().add(0, y, 0);
            if (l.getBlock().getType().isOccluding()) return y - 0.05f;
        }
        return HEIGHT;
    }
}

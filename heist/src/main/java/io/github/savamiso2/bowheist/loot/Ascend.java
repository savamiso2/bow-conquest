package io.github.savamiso2.bowheist.loot;

import io.github.savamiso2.bowheist.hud.Glyph;
import io.github.savamiso2.bowheist.hud.Sfx;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.TextDisplay;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** 搬入の演出。戦利品が回りながら光の柱を昇り、てっぺんで光になって、金額が浮かぶ。 */
public final class Ascend {
    private static final int LIFT = 10, RISE = 16;

    private Ascend() {}

    /** height は柱の高さ。done は光になった瞬間（柱を膨らませるなど）。 */
    static void play(Plugin plugin, ItemDisplay d, Location center, double height, double halfHeight, TextColor color, Runnable done) {
        Quaternionf rot = new Quaternionf(d.getTransformation().getLeftRotation());
        d.setBrightness(new Display.Brightness(15, 15));
        d.setGlowColorOverride(Color.fromRGB(color.value()));
        d.setGlowing(true);
        Location at = center.clone();
        at.setYaw(0);
        at.setPitch(0);
        // ふわっと持ち上がる → 縮みながら吸い上げられる
        move(d, at.clone().add(0, halfHeight + 0.5, 0), turn(rot, 1), 1f, LIFT);
        Sfx.at(center, "lift", 1, 1);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (d.isValid()) move(d, at.clone().add(0, height - 0.6, 0), turn(rot, 2), 0.12f, RISE);
        }, LIFT);
        for (int i = 2; i < LIFT + RISE; i += 2) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (d.isValid()) center.getWorld().spawnParticle(Particle.END_ROD, center.clone().add(0, 0.4, 0), 2, 0.5, 0.2, 0.5, 0.06);
            }, i);
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!d.isValid()) return; // 途中でラウンドが終わった
            Location top = at.clone().add(0, height - 0.6, 0);
            d.remove();
            top.getWorld().spawnParticle(Particle.END_ROD, top, 36, 0.1, 0.1, 0.1, 0.16);
            top.getWorld().spawnParticle(Particle.FIREWORK, top, 20, 0.1, 0.1, 0.1, 0.12);
            done.run();
        }, LIFT + RISE);
    }

    private static Quaternionf turn(Quaternionf from, int n) {
        return new Quaternionf().rotationY((float) Math.toRadians(170 * n)).mul(from);
    }

    private static void move(ItemDisplay d, Location to, Quaternionf rot, float scale, int ticks) {
        d.setTeleportDuration(ticks);
        d.teleport(to);
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(ticks);
        d.setTransformation(new Transformation(new Vector3f(), rot, new Vector3f(scale), new Quaternionf()));
    }

    /** 浮かぶ金額。ぽんと大きく出て、少し止まり、昇りながら薄れる。戻り値は片付け用。 */
    static Entity money(Plugin plugin, Location at, int value, TextColor color, float size) {
        TextDisplay t = at.getWorld().spawn(at, TextDisplay.class, x -> {
            x.text(Component.text("+$" + Glyph.money(value), color).decorate(TextDecoration.BOLD));
            x.setBillboard(Display.Billboard.CENTER);
            x.setShadowed(true);
            x.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            x.setBrightness(new Display.Brightness(15, 15));
            x.setViewRange(3f);
            x.setPersistent(false);
            x.setTransformation(scaled(0.01f, 0));
        });
        step(plugin, t, 2, 5, size * 1.3f, 0, 255);
        step(plugin, t, 7, 4, size, 0, 255);
        step(plugin, t, 42, 16, size, 1.2f, 30);
        Bukkit.getScheduler().runTaskLater(plugin, t::remove, 59);
        return t;
    }

    private static void step(Plugin plugin, TextDisplay t, int after, int ticks, float size, float up, int opacity) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!t.isValid()) return;
            t.setInterpolationDelay(0);
            t.setInterpolationDuration(ticks);
            t.setTransformation(scaled(size, up));
            t.setTextOpacity((byte) opacity);
        }, after);
    }

    private static Transformation scaled(float s, float up) {
        return new Transformation(new Vector3f(0, up, 0), new AxisAngle4f(), new Vector3f(s), new AxisAngle4f());
    }
}

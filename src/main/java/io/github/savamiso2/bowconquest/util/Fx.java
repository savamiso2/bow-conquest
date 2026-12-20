package io.github.savamiso2.bowconquest.util;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.Collection;

/**
 * 仮の演出（パーティクルと音）。後でカスタムテクスチャ・シェーダーに差し替える前提で、
 * 演出はすべてここを通す。
 */
public final class Fx {
    private Fx() {}

    public static void sound(Location at, Sound sound, float volume, float pitch) {
        at.getWorld().playSound(at, sound, SoundCategory.PLAYERS, volume, pitch);
    }

    public static void sound(Player to, Sound sound, float volume, float pitch) {
        to.playSound(to.getLocation(), sound, SoundCategory.PLAYERS, volume, pitch);
    }

    public static void dust(Location at, Color color, float size, int count, double spread) {
        at.getWorld().spawnParticle(Particle.DUST, at, count, spread, spread, spread, 0, new Particle.DustOptions(color, size), true);
    }

    public static void dustTo(Player viewer, Location at, Color color, float size, int count, double spread) {
        viewer.spawnParticle(Particle.DUST, at, count, spread, spread, spread, 0, new Particle.DustOptions(color, size));
    }

    /** 26.x では FLASH などが色を必須にしたので、必要な粒子には既定の値を渡す。 */
    private static Object data(Particle particle) {
        Class<?> t = particle.getDataType();
        if (t == Color.class) return Color.WHITE;
        if (t == Float.class) return 0f;
        if (t == Integer.class) return 0;
        return null;
    }

    public static void burst(Location at, Particle particle, int count, double spread, double speed) {
        at.getWorld().spawnParticle(particle, at, count, spread, spread, spread, speed, data(particle), true);
    }

    /** 地面に円を描く（予告表示など）。 */
    public static void ring(Location center, double radius, Color color, int points) {
        World w = center.getWorld();
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            Location l = center.clone().add(Math.cos(a) * radius, 0.15, Math.sin(a) * radius);
            w.spawnParticle(Particle.DUST, l, 1, 0, 0, 0, 0, new Particle.DustOptions(color, 1.4f), true);
        }
    }

    public static void ringTo(Collection<Player> viewers, Location center, double radius, Color color, int points) {
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            Location l = center.clone().add(Math.cos(a) * radius, 0.15, Math.sin(a) * radius);
            for (Player p : viewers) p.spawnParticle(Particle.DUST, l, 1, 0, 0, 0, 0, new Particle.DustOptions(color, 1.2f));
        }
    }

    public static void line(Location from, Location to, Particle particle, double step) {
        Vector d = to.toVector().subtract(from.toVector());
        double len = d.length();
        if (len < 0.01) return;
        d.normalize().multiply(step);
        Location l = from.clone();
        for (double t = 0; t < len; t += step) {
            from.getWorld().spawnParticle(particle, l, 1, 0, 0, 0, 0, data(particle), true);
            l.add(d);
        }
    }

    /** スキル使用の合図。使ったら必ず相手に分かる（設計ルール）。 */
    public static void cast(Location at, Color color, Sound sound) {
        sound(at, sound, 1.0f, 1.2f);
        dust(at.clone().add(0, 1, 0), color, 1.6f, 14, 0.4);
    }
}

package io.github.savamiso2.bowheist.game;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Set;

/**
 * 頭になっている人の視点を、頭の位置についていかせる。向きは送らず、本人が見ている向きをそのまま残す
 * （Bukkit の teleport は向きも上書きするので、毎tick使うと視点がひっかかる）。
 */
final class HeadCam {
    private HeadCam() {}

    private static Method handle, move;
    private static java.lang.reflect.Field connection;
    private static Constructor<?> vec, pose;
    private static Object still;
    private static Set<?> rotation;
    private static boolean ready, broken;

    /** eye は目の位置。 */
    static void follow(Player p, Location eye) {
        Location feet = eye.clone().subtract(0, p.getEyeHeight(true), 0);
        Location now = p.getLocation();
        if (now.getWorld() == feet.getWorld() && now.distanceSquared(feet) < 0.0025) return;
        if (now.getWorld() == feet.getWorld() && now.distanceSquared(feet) < 256 && slide(p, feet)) return;
        feet.setYaw(now.getYaw());
        feet.setPitch(now.getPitch());
        p.teleport(feet);
    }

    private static boolean slide(Player p, Location to) {
        if (broken) return false;
        try {
            if (!ready) init(p);
            Object conn = connection.get(handle.invoke(p));
            move.invoke(conn, pose.newInstance(vec.newInstance(to.getX(), to.getY(), to.getZ()), still, 0f, 0f), rotation);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            broken = true; // サーバーの中身が変わったら、ふつうの teleport に戻す
            org.bukkit.Bukkit.getLogger().warning("[BowHeist] 頭の視点をなめらかに動かせないので、ふつうのテレポートを使います: " + e);
            return false;
        }
    }

    private static void init(Player p) throws ReflectiveOperationException {
        handle = p.getClass().getMethod("getHandle");
        connection = Class.forName("net.minecraft.server.level.ServerPlayer").getField("connection");
        Class<?> v = Class.forName("net.minecraft.world.phys.Vec3"), pm = Class.forName("net.minecraft.world.entity.PositionMoveRotation");
        vec = v.getConstructor(double.class, double.class, double.class);
        pose = pm.getConstructor(v, v, float.class, float.class);
        still = v.getField("ZERO").get(null);
        rotation = (Set<?>) Class.forName("net.minecraft.world.entity.Relative").getField("ROTATION").get(null);
        move = Class.forName("net.minecraft.server.network.ServerGamePacketListenerImpl").getMethod("internalTeleport", pm, Set.class);
        ready = true;
    }
}

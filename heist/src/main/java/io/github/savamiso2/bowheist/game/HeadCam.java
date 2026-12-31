package io.github.savamiso2.bowheist.game;

import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 頭になっている人の視点を、頭の位置についていかせる。毎tickテレポートすると画面ががたつくので、
 * 見えないディスプレイに乗せて、それを動かす。動きは頭の見た目と同じ長さでなめらかにつながり、向きは本人が自由に変えられる。
 */
final class HeadCam {
    /** 乗っている人の足元は、ディスプレイよりこれだけ下になる（バニラの決まり）。 */
    private static final double SEAT = 0.6;

    private final Map<UUID, ItemDisplay> seats = new HashMap<>();
    private Method handle, setPos;
    private boolean broken;

    /** eye は目の位置。 */
    void follow(Player p, Location eye) {
        Location at = eye.clone().add(0, SEAT - p.getEyeHeight(), 0);
        at.setYaw(0);
        at.setPitch(0);
        ItemDisplay d = seats.get(p.getUniqueId());
        if (d != null && d.isValid() && d.getWorld() == at.getWorld() && d.getPassengers().contains(p)) {
            move(d, at);
            return;
        }
        if (d != null) d.remove();
        Location feet = eye.clone().subtract(0, p.getEyeHeight(), 0), now = p.getLocation();
        if (now.getWorld() != feet.getWorld() || now.distanceSquared(feet) > 1) {
            feet.setYaw(now.getYaw());
            feet.setPitch(now.getPitch());
            p.teleport(feet);
        }
        d = at.getWorld().spawn(at, ItemDisplay.class, e -> {
            e.setTeleportDuration(2);
            e.setPersistent(false);
        });
        seats.put(p.getUniqueId(), d);
        d.addPassenger(p);
    }

    /** 乗せるのをやめる。 */
    void free(UUID id) {
        ItemDisplay d = seats.remove(id);
        if (d != null) d.remove();
    }

    /** 頭の視点のために乗せているか（スニークで降りないようにするため）。 */
    boolean holds(UUID id, Entity seat) {
        return seat.equals(seats.get(id)) && seat.isValid();
    }

    /** 人を乗せたまま動かす。teleport は乗っている人の画面も動かし直すので、位置だけ変える。 */
    private void move(ItemDisplay d, Location to) {
        if (!broken) {
            try {
                if (handle == null) {
                    handle = d.getClass().getMethod("getHandle");
                    setPos = Class.forName("net.minecraft.world.entity.Entity").getMethod("setPos", double.class, double.class, double.class);
                }
                setPos.invoke(handle.invoke(d), to.getX(), to.getY(), to.getZ());
                return;
            } catch (ReflectiveOperationException | RuntimeException e) {
                broken = true; // サーバーの中身が変わったら、ふつうの teleport に戻す
                org.bukkit.Bukkit.getLogger().warning("[BowHeist] HeadCam: " + e);
            }
        }
        d.teleport(to);
    }
}

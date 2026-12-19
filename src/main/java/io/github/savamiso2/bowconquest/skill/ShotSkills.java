package io.github.savamiso2.bowconquest.skill;

import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.game.GamePlayer;
import io.github.savamiso2.bowconquest.util.Fx;
import io.github.savamiso2.bowconquest.util.Keys;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

/** 射撃の工夫。次の1発に工夫を足すだけで、狙って当てる必要はそのまま。 */
public final class ShotSkills {
    private final BowConquestPlugin plugin;

    ShotSkills(SkillRegistry r, BowConquestPlugin plugin) {
        this.plugin = plugin;

        r.add(new Skill(plugin, "pierce_arrow", "貫通矢", 12, Skill.Kind.ARROW, Material.PRISMARINE_SHARD, "次の1発が1人を貫いて、後ろの敵にも当たる") {
            @Override
            public void onLaunch(GamePlayer gp, Player p, AbstractArrow arrow) {
                arrow.getPersistentDataContainer().set(Keys.ARROW_PIERCE, PersistentDataType.BYTE, (byte) 1);
                Fx.sound(p.getLocation(), Sound.ITEM_TRIDENT_THROW, 1f, 1.4f);
            }

            @Override
            public boolean removeArrowOnImpact() {
                return true;
            }
        });

        r.add(new Skill(plugin, "silent_arrow", "静音矢", 10, Skill.Kind.ARROW, Material.BLACK_DYE, "次の1発は音も軌跡も出ない") {
            @Override
            public void onLaunch(GamePlayer gp, Player p, AbstractArrow arrow) {
                arrow.setSilent(true);
                arrow.setCritical(false);
                // 敵からは矢そのものが見えない
                for (GamePlayer e : plugin.game().team(gp.team.other())) {
                    Player ep = e.player();
                    if (ep != null) ep.hideEntity(plugin, arrow);
                }
            }

            @Override
            public boolean removeArrowOnImpact() {
                return false;
            }
        });
    }

    /** 貫通矢：当たった相手の向こう側から同じ速さの矢を出し直す（1回だけ）。 */
    public void continuePierce(AbstractArrow arrow, GamePlayer victim) {
        Player vp = victim.player();
        if (vp == null || !(arrow.getShooter() instanceof Player shooter)) return;
        Vector vel = arrow.getVelocity();
        if (vel.lengthSquared() < 0.01) return;
        Location from = arrow.getLocation().add(vel.clone().normalize().multiply(1.5));
        float force = arrow.getPersistentDataContainer().getOrDefault(Keys.ARROW_FORCE, PersistentDataType.FLOAT, 1f);
        Arrow next = vp.getWorld().spawnArrow(from, vel.clone().normalize(), (float) vel.length(), 0f);
        next.setShooter(shooter);
        next.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
        next.getPersistentDataContainer().set(Keys.ARROW_FORCE, PersistentDataType.FLOAT, force);
        next.setCritical(true);
        Fx.sound(from, Sound.ITEM_TRIDENT_HIT, 1f, 1.5f);
    }
}

package io.github.savamiso2.bowconquest.skill;

import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.gadget.Gadget;
import io.github.savamiso2.bowconquest.game.GamePlayer;
import io.github.savamiso2.bowconquest.util.Fx;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

/** 移動系。使った直後は弓を引けないので、着地狩りが対策になる。 */
final class MovementSkills {
    private MovementSkills() {}

    static void register(SkillRegistry r, BowConquestPlugin plugin) {
        r.add(new Skill(plugin, "step", "ステップ", 8, Skill.Kind.INSTANT, Material.RABBIT_FOOT, "向いた方向へ4ブロック滑る") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                Vector d = flatLook(p).multiply(1.35).setY(0.22);
                p.setVelocity(d);
                p.setFallDistance(0);
                Fx.cast(p.getLocation(), gp.team.color, Sound.ENTITY_BREEZE_JUMP);
                Fx.burst(p.getLocation().add(0, 0.2, 0), Particle.CLOUD, 10, 0.2, 0.02);
                return true;
            }
        });

        Skill sprint = new Skill(plugin, "sprint", "疾走", 12, Skill.Kind.INSTANT, Material.SUGAR, "3秒間足が速くなる。その間は弓を引けない") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 60, 2, false, true, true));
                Fx.cast(p.getLocation(), gp.team.color, Sound.ENTITY_HORSE_GALLOP);
                repeat(2, 60, t -> {
                    if (gp.alive()) Fx.burst(p.getLocation().add(0, 0.1, 0), Particle.CLOUD, 2, 0.1, 0.01);
                });
                return true;
            }
        };
        sprint.lockTicks = 60;
        r.add(sprint);

        r.add(new Skill(plugin, "glide", "滑空", 10, Skill.Kind.INSTANT, Material.PHANTOM_MEMBRANE, "3秒ゆっくり落ちる。高台から撃ち下ろす用") {
            {
                lockTicks = 0;
            }

            @Override
            public boolean cast(GamePlayer gp, Player p) {
                p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 60, 0, false, true, true));
                if (grounded(p)) p.setVelocity(p.getVelocity().setY(0.55));
                Fx.cast(p.getLocation(), gp.team.color, Sound.ITEM_ELYTRA_FLYING);
                repeat(3, 60, t -> { if (gp.alive()) Fx.burst(p.getLocation(), Particle.END_ROD, 1, 0.2, 0); });
                return true;
            }
        });

        r.add(new Skill(plugin, "grapple_arrow", "グラップル矢", 12, Skill.Kind.ARROW, Material.LEAD, "刺さった場所へ自分を引き寄せる") {
            @Override
            public void onImpact(GamePlayer gp, Impact imp) {
                Player p = gp.player();
                if (p == null || !gp.alive() || imp.block() == null) return;
                Location target = imp.location().clone();
                if (p.getLocation().distance(target) > 40) return;
                Fx.sound(p.getLocation(), Sound.ENTITY_FISHING_BOBBER_RETRIEVE, 1.2f, 0.7f);
                gp.lockUntil = now() + 20;
                repeat(1, 30, t -> {
                    if (!gp.alive()) return;
                    Vector d = target.toVector().subtract(p.getLocation().toVector());
                    if (d.length() < 1.8) return;
                    p.setVelocity(d.normalize().multiply(1.1).add(new Vector(0, 0.08, 0)));
                    p.setFallDistance(0);
                    Fx.line(p.getLocation().add(0, 1, 0), target, Particle.CRIT, 1.2);
                });
            }
        });

        r.add(new Skill(plugin, "jump_pad", "跳躍パッド", 16, Skill.Kind.INSTANT, Material.SLIME_BALL, "足元に置き、踏むと高く跳ぶ。味方も使える。10秒で消える") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                if (!grounded(p)) return false;
                plugin.gadgets().limit(gp.id, id, 1);
                Location at = p.getLocation().getBlock().getLocation().add(0.5, 0, 0.5);
                Gadget g = plugin.gadgets().spawn(id, gp, at, Material.SLIME_BLOCK.createBlockData(), new Vector(1.2, 0.25, 1.2), 2, 200);
                Fx.cast(at, gp.team.color, Sound.BLOCK_SLIME_BLOCK_PLACE);
                g.onTick = gg -> {
                    for (GamePlayer ally : plugin.game().aliveNear(gg.location.clone().add(0, 0.2, 0), 0.9, gp.team)) {
                        Player ap = ally.player();
                        if (ap == null || ap.getVelocity().getY() > 0.5) continue;
                        if (Math.abs(ap.getLocation().getY() - gg.location.getY()) > 0.6) continue;
                        ap.setVelocity(ap.getVelocity().setY(1.25));
                        ap.setFallDistance(0);
                        ap.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 30, 0, false, false, false));
                        Fx.sound(gg.location, Sound.BLOCK_SLIME_BLOCK_FALL, 1, 1.4f);
                        Fx.dust(gg.location.clone().add(0, 0.4, 0), gp.team.color, 1.4f, 10, 0.4);
                    }
                };
                return true;
            }
        });
    }

}

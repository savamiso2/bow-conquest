package io.github.savamiso2.bowconquest.skill;

import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.gadget.Gadget;
import io.github.savamiso2.bowconquest.game.CapturePoint;
import io.github.savamiso2.bowconquest.game.GamePlayer;
import io.github.savamiso2.bowconquest.util.Fx;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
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

/** 妨害。ダメージは無しか小さく、倒すのは次の矢。 */
final class DisruptSkills {
    private DisruptSkills() {}

    static void register(SkillRegistry r, BowConquestPlugin plugin) {
        r.add(new Skill(plugin, "knockback_arrow", "ノックバック矢", 10, Skill.Kind.ARROW, Material.PISTON, "当たった敵を大きく吹き飛ばす。拠点から押し出したり高台から落とせる") {
            @Override
            public void onImpact(GamePlayer gp, Impact imp) {
                Fx.sound(imp.location(), Sound.ENTITY_BREEZE_WIND_BURST, 1.5f, 0.9f);
                Fx.burst(imp.location(), Particle.GUST, 1, 0, 0);
                if (imp.hitPlayer() == null) return;
                Player vp = imp.hitPlayer().player();
                Player sp = gp.player();
                if (vp == null || sp == null) return;
                Vector d = vp.getLocation().toVector().subtract(sp.getLocation().toVector()).setY(0);
                if (d.lengthSquared() < 1e-4) d = imp.arrow().getVelocity().setY(0);
                Vector v = d.normalize().multiply(2.1).setY(0.55);
                later(1, () -> vp.setVelocity(v));
            }
        });

        r.add(new Skill(plugin, "flash_arrow", "閃光矢", 16, Skill.Kind.ARROW, Material.GLOWSTONE_DUST, "着弾から0.5秒後に光る。その方向を見ていた敵は2秒見えにくくなる") {
            @Override
            public void onImpact(GamePlayer gp, Impact imp) {
                Location at = imp.location().clone().add(0, 0.5, 0);
                Fx.sound(at, Sound.BLOCK_NOTE_BLOCK_CHIME, 2f, 2f); // 予告音：目をそらせば防げる
                later(10, () -> {
                    Fx.burst(at, Particle.FLASH, 1, 0, 0);
                    Fx.sound(at, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 2f, 1.5f);
                    for (GamePlayer e : game().aliveNear(at, 24, gp.team.other())) {
                        Player ep = e.player();
                        if (ep == null) continue;
                        Vector toFlash = at.toVector().subtract(ep.getEyeLocation().toVector());
                        double dist = toFlash.length();
                        if (dist < 0.1) continue;
                        double cos = ep.getEyeLocation().getDirection().dot(toFlash.normalize());
                        if (cos < 0.5) continue; // 60度より外を見ていたら効かない
                        var block = ep.getWorld().rayTraceBlocks(ep.getEyeLocation(), toFlash, dist - 0.3);
                        if (block != null && block.getHitBlock() != null) continue;
                        ep.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 40, 0, false, false, true));
                        plugin.postFx().pulse(ep, io.github.savamiso2.bowconquest.hud.PostFx.FLASHED, 40);
                        ep.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, 30, 0, false, false, false));
                    }
                });
            }
        });

        r.add(new Skill(plugin, "pull_arrow", "引き寄せ矢", 14, Skill.Kind.ARROW, Material.FISHING_ROD, "当てた敵を自分の方へ引っ張る。遮蔽から出せる") {
            @Override
            public void onImpact(GamePlayer gp, Impact imp) {
                if (imp.hitPlayer() == null) return;
                Player vp = imp.hitPlayer().player();
                Player sp = gp.player();
                if (vp == null || sp == null) return;
                Vector d = sp.getLocation().toVector().subtract(vp.getLocation().toVector());
                double len = d.length();
                if (len < 1) return;
                Vector v = d.setY(0).normalize().multiply(Math.min(1.6, 0.3 + len * 0.08)).setY(0.4);
                Fx.sound(vp.getLocation(), Sound.ENTITY_FISHING_BOBBER_RETRIEVE, 1.5f, 0.6f);
                Fx.line(vp.getLocation().add(0, 1, 0), sp.getLocation().add(0, 1, 0), Particle.CRIT, 0.8);
                later(1, () -> vp.setVelocity(v));
            }
        });

        r.add(new Skill(plugin, "gravity_orb", "重力球", 16, Skill.Kind.ARROW, Material.ENDER_PEARL, "着弾点に1.5秒、周りの敵を吸い寄せる渦を作る") {
            @Override
            public void onImpact(GamePlayer gp, Impact imp) {
                Location c = imp.location().clone().add(0, 0.5, 0);
                Fx.sound(c, Sound.BLOCK_PORTAL_TRIGGER, 1f, 2f);
                repeat(1, 30, t -> {
                    Fx.burst(c, Particle.PORTAL, 20, 1.5, 0.6);
                    if (t % 5 == 0) Fx.ring(c.clone().subtract(0, 0.4, 0), 5, Color.fromRGB(0x9B6BF2), 30);
                    for (GamePlayer e : enemiesNear(gp, c, 5.5)) SkillUtil.pull(e, c, 0.35);
                });
            }
        });

        r.add(new Skill(plugin, "capture_jammer", "占領ジャマー", 20, Skill.Kind.INSTANT, Material.REDSTONE_TORCH, "拠点に投げると、敵の占領ゲージが4秒止まる。矢で壊せる") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                Location at = targetGround(p, 18);
                CapturePoint cp = game().pointAt(at.clone().add(0, 0.5, 0));
                if (cp == null) cp = game().nearestPoint(at, plugin.settings().captureRadius + 1);
                if (cp == null) {
                    p.sendActionBar(Component.text("拠点の中を狙って使う", NamedTextColor.GRAY));
                    return false;
                }
                CapturePoint point = cp;
                point.jammedTeam = gp.team.other();
                point.jammedUntil = now() + 80;
                Gadget g = plugin.gadgets().spawn(id, gp, at, Material.REDSTONE_BLOCK.createBlockData(), new Vector(0.5, 0.5, 0.5), 2, 80);
                g.onBroken = () -> point.jammedUntil = 0;
                g.onTick = gg -> {
                    if (gg.age % 4 == 0) Fx.burst(gg.location.clone().add(0, 0.6, 0), Particle.ELECTRIC_SPARK, 6, 0.3, 0.05);
                };
                Fx.cast(at, gp.team.color, Sound.BLOCK_BEACON_DEACTIVATE);
                for (GamePlayer e : game().team(gp.team.other())) {
                    Player ep = e.player();
                    if (ep != null && point.contains(ep.getLocation()))
                        ep.sendActionBar(Component.text("⚠ 占領ジャマー！ 矢で壊せ", NamedTextColor.RED));
                }
                return true;
            }
        });

        r.add(new Skill(plugin, "snare", "足止め網", 12, Skill.Kind.INSTANT, Material.COBWEB, "地面に網を張り、踏んだ敵は1秒動けない") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                Location at = targetGround(p, 12);
                plugin.gadgets().limit(gp.id, id, 2);
                Gadget g = plugin.gadgets().spawn(id, gp, at, Material.COBWEB.createBlockData(), new Vector(1.4, 0.15, 1.4), 1, 30 * 20);
                Fx.cast(at, gp.team.color, Sound.BLOCK_WOOL_PLACE);
                g.onTick = gg -> {
                    for (GamePlayer e : game().aliveNear(gg.location.clone().add(0, 0.3, 0), 1.1, gp.team.other())) {
                        Player ep = e.player();
                        if (ep == null || Math.abs(ep.getLocation().getY() - gg.location.getY()) > 0.8) continue;
                        e.rootedUntil = now() + 20;
                        ep.setVelocity(new Vector());
                        ep.sendActionBar(Component.text("網にかかった！", NamedTextColor.RED));
                        Fx.sound(gg.location, Sound.BLOCK_COBWEB_STEP, 2f, 0.6f);
                        game().alertTeam(gp.team, Component.text("足止め網に敵がかかった", NamedTextColor.AQUA), gg.location);
                        plugin.gadgets().remove(gg, false);
                        return;
                    }
                };
                return true;
            }
        });
    }

}

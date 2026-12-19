package io.github.savamiso2.bowconquest.skill;

import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.gadget.Gadget;
import io.github.savamiso2.bowconquest.game.GamePlayer;
import io.github.savamiso2.bowconquest.util.Fx;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 情報系。見つけた後に当てるのは自分の腕。光らされた側にも通知する。 */
final class IntelSkills {
    private IntelSkills() {}

    private static final Color INTEL = Color.fromRGB(0xF5C542);

    static void register(SkillRegistry r, BowConquestPlugin plugin) {
        r.add(new Skill(plugin, "seeker_arrow", "索敵矢", 14, Skill.Kind.ARROW, Material.SPECTRAL_ARROW, "刺さった周り10ブロックの敵を3秒光らせる") {
            @Override
            public void onImpact(GamePlayer gp, Impact imp) {
                Location at = imp.location();
                Fx.sound(at, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 2f, 1.2f);
                repeat(5, 30, t -> Fx.ring(at, 10 * Math.min(1, t / 15.0), INTEL, 40));
                for (GamePlayer e : enemiesNear(gp, at, 10)) game().reveal(e, 60, "索敵矢");
            }
        });

        r.add(new Skill(plugin, "listen", "聴音", 15, Skill.Kind.INSTANT, Material.SCULK_SENSOR, "5秒間、近くで動いている敵の足音が見える") {
            {
                lockTicks = 0;
            }

            @Override
            public boolean cast(GamePlayer gp, Player p) {
                Fx.cast(p.getLocation(), INTEL, Sound.BLOCK_SCULK_SENSOR_CLICKING);
                Map<UUID, Location> last = new HashMap<>();
                repeat(4, 100, t -> {
                    if (!gp.alive()) return;
                    for (GamePlayer e : enemiesNear(gp, p.getLocation(), 28)) {
                        Player ep = e.player();
                        if (ep == null) continue;
                        Location prev = last.put(e.id, ep.getLocation());
                        if (prev == null || prev.distanceSquared(ep.getLocation()) < 0.01 || ep.isSneaking()) continue;
                        p.spawnParticle(Particle.NOTE, ep.getLocation().add(0, 0.2, 0), 2, 0.2, 0, 0.2, 0);
                        p.spawnParticle(Particle.SCULK_CHARGE_POP, ep.getLocation().add(0, 0.1, 0), 3, 0.2, 0, 0.2, 0);
                    }
                });
                return true;
            }
        });

        r.add(new Skill(plugin, "watchstone", "見張り石", 20, Skill.Kind.INSTANT, Material.LODESTONE, "置いた場所の周りに敵が入ると味方に知らせる。矢2本で壊れる") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                if (!grounded(p)) return false;
                plugin.gadgets().limit(gp.id, id, 1);
                Location at = p.getLocation().getBlock().getLocation().add(0.5, 0, 0.5);
                Gadget g = plugin.gadgets().spawn(id, gp, at, Material.LODESTONE.createBlockData(), new Vector(0.6, 0.6, 0.6), 2, 60 * 20);
                Fx.cast(at, INTEL, Sound.BLOCK_LODESTONE_PLACE);
                g.onTick = gg -> {
                    if (gg.age % 10 != 0) return;
                    if (gg.age % 40 == 0) Fx.ringTo(plugin.game().team(gp.team).stream().map(GamePlayer::player).filter(java.util.Objects::nonNull).toList(), gg.location, 9, INTEL, 30);
                    if (now() - gg.lastTrigger < 60) return;
                    var found = enemiesNear(gp, gg.location, 9);
                    if (found.isEmpty()) return;
                    gg.lastTrigger = now();
                    for (GamePlayer e : found) game().reveal(e, 40, "見張り石");
                    game().alertTeam(gp.team, Component.text("見張り石に敵 ×" + found.size(), NamedTextColor.YELLOW), gg.location);
                    Fx.sound(gg.location, Sound.BLOCK_NOTE_BLOCK_BIT, 1.5f, 1.8f);
                };
                return true;
            }
        });

        r.add(new Skill(plugin, "hawk_release", "鷹放ち", 18, Skill.Kind.INSTANT, Material.FEATHER, "前方に鷹を飛ばし、通り道の上にいる敵を光らせる") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                Vector dir = flatLook(p);
                Location start = p.getEyeLocation().add(0, 2, 0);
                Fx.cast(p.getLocation(), INTEL, Sound.ENTITY_PARROT_FLY);
                Fx.sound(start, Sound.ENTITY_PHANTOM_FLAP, 2f, 1.6f);
                Set<UUID> hit = new HashSet<>();
                repeat(1, 30, t -> {
                    Location here = start.clone().add(dir.clone().multiply(t * 1.4));
                    Fx.burst(here, Particle.WHITE_ASH, 6, 0.3, 0);
                    Fx.dust(here, INTEL, 1.2f, 2, 0.1);
                    for (GamePlayer e : game().aliveNear(here.clone().subtract(0, 2, 0), 6, gp.team.other())) {
                        Player ep = e.player();
                        if (ep == null || !hit.add(e.id)) continue;
                        // 屋根の下は見つからない
                        int top = ep.getWorld().getHighestBlockYAt(ep.getLocation());
                        if (top > ep.getLocation().getY() + 1.9) { hit.remove(e.id); continue; }
                        game().reveal(e, 60, "鷹放ち");
                    }
                });
                return true;
            }
        });

        r.add(new Skill(plugin, "track", "足跡追い", 14, Skill.Kind.INSTANT, Material.LEATHER_BOOTS, "最後に矢を当てた敵の足跡が5秒見える") {
            {
                lockTicks = 0;
            }

            @Override
            public boolean cast(GamePlayer gp, Player p) {
                GamePlayer target = game().get(gp.trackTarget);
                if (target == null || gp.trackUntil < now() || !target.alive()) {
                    p.sendActionBar(Component.text("追える相手がいない（先に矢を当てる）", NamedTextColor.GRAY));
                    return false;
                }
                Fx.cast(p.getLocation(), INTEL, Sound.ENTITY_FOX_SNIFF);
                Player tp = target.player();
                if (tp != null) tp.sendActionBar(Component.text("⚠ 足跡を追われている", NamedTextColor.RED));
                repeat(3, 100, t -> {
                    Player tp2 = target.player();
                    if (tp2 == null || !target.alive() || !gp.alive()) return;
                    Fx.dustTo(p, tp2.getLocation().add(0, 0.05, 0), INTEL, 1.3f, 2, 0.15);
                    if (t % 9 == 0) Fx.dustTo(p, tp2.getLocation().add(0, 2.4, 0), Color.RED, 1.6f, 1, 0);
                });
                return true;
            }
        });

        r.add(new Skill(plugin, "tripwire", "罠糸", 16, Skill.Kind.INSTANT, Material.STRING, "糸を張り、敵が通ると鳴って味方に見える") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                Location center = targetGround(p, 10);
                if (center.distance(p.getLocation()) > 12) return false;
                plugin.gadgets().limit(gp.id, id, 2);
                Vector side = flatLook(p).crossProduct(new Vector(0, 1, 0)).normalize();
                Location a = center.clone().add(side.clone().multiply(2.5)).add(0, 0.25, 0);
                Location b = center.clone().subtract(side.clone().multiply(2.5)).add(0, 0.25, 0);
                Gadget g = plugin.gadgets().spawn(id, gp, center, Material.TRIPWIRE_HOOK.createBlockData(), new Vector(0.4, 0.4, 0.4), 1, 40 * 20);
                Fx.cast(center, INTEL, Sound.BLOCK_TRIPWIRE_ATTACH);
                g.onTick = gg -> {
                    if (gg.age % 6 == 0) Fx.line(a, b, Particle.WHITE_ASH, 0.5);
                    for (GamePlayer e : game().aliveNear(center.clone().add(0, 0.5, 0), 3.5, gp.team.other())) {
                        Player ep = e.player();
                        if (ep == null) continue;
                        if (distToSegment(ep.getLocation().toVector().setY(a.getY()), a.toVector(), b.toVector()) > 0.7) continue;
                        game().reveal(e, 80, "罠糸");
                        game().alertTeam(gp.team, Component.text("罠糸に敵がかかった", NamedTextColor.YELLOW), center);
                        Fx.sound(center, Sound.BLOCK_TRIPWIRE_CLICK_ON, 2f, 1.2f);
                        plugin.gadgets().remove(gg, false);
                        return;
                    }
                };
                return true;
            }
        });
    }

    static double distToSegment(Vector p, Vector a, Vector b) {
        Vector ab = b.clone().subtract(a);
        double t = Math.max(0, Math.min(1, p.clone().subtract(a).dot(ab) / ab.lengthSquared()));
        return a.clone().add(ab.multiply(t)).distance(p);
    }
}

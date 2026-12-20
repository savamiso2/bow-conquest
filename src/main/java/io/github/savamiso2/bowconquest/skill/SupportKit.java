package io.github.savamiso2.bowconquest.skill;

import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.arcana.Arcana;
import io.github.savamiso2.bowconquest.gadget.Gadget;
import io.github.savamiso2.bowconquest.game.CapturePoint;
import io.github.savamiso2.bowconquest.game.GamePlayer;
import io.github.savamiso2.bowconquest.util.Fx;
import io.github.savamiso2.bowconquest.util.Vfx;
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
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** 支援: 節制・太陽・運命の輪。 */
final class SupportKit {
    private SupportKit() {}

    /** 節制の特性: 味方を回復すると自分も1回復。 */
    static void healAlly(BowConquestPlugin plugin, GamePlayer healer, GamePlayer target, double amount) {
        plugin.game().heal(target, amount);
        Player tp = target.player();
        if (tp != null) Fx.burst(tp.getLocation().add(0, 1.2, 0), Particle.HEART, 3, 0.4, 0);
        if (target != healer && healer.arcana == Arcana.TEMPERANCE) plugin.game().heal(healer, 1);
    }

    static void register(SkillRegistry r, BowConquestPlugin plugin, Kits kits) {
        // ================================================================ XIV 節制

        r.add(new Skill(plugin, "heal_arrow", "癒しの矢", 10, Skill.Kind.ARROW, Material.GLISTERING_MELON_SLICE,
                "次の1発が味方に当たると6回復。敵には普通に当たる") {
            @Override
            public boolean onAllyHit(GamePlayer gp, GamePlayer ally, AbstractArrow arrow) {
                healAlly(plugin, gp, ally, 6);
                Player ap = ally.player();
                if (ap != null) {
                    Fx.sound(ap.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.8f);
                    var ring = vfx().ring(ap.getLocation(), 0.9, bd(Material.LIME_STAINED_GLASS), 16, 4, Kits.HEAL, null);
                    for (Vfx.Piece pc : ring) vfx().later(pc, 8, () -> vfx().fade(List.of(pc), 6));
                }
                return true;
            }
        });

        r.add(new Skill(plugin, "tonic", "調合瓶", 14, Skill.Kind.INSTANT, Material.SPLASH_POTION,
                "瓶を投げて割る。味方は4回復、敵は3秒回復できなくなる") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                kits.throwItem(p, Material.SPLASH_POTION, 1.1, at -> {
                    Fx.sound(at, Sound.ENTITY_SPLASH_POTION_BREAK, 1.5f, 1f);
                    var ring = vfx().ring(at, 3.5, bd(Material.LIME_STAINED_GLASS), 16, 4, Kits.HEAL, null);
                    for (Vfx.Piece pc : ring) vfx().later(pc, 8, () -> vfx().fade(List.of(pc), 6));
                    for (GamePlayer m : alliesNear(gp, at, 3.5)) healAlly(plugin, gp, m, 4);
                    for (GamePlayer e : enemiesNear(gp, at, 3.5)) {
                        e.antiHealUntil = now() + 60;
                        Player ep = e.player();
                        if (ep != null) {
                            plugin.glyphHud().notice(ep, Component.text("⚠ 3秒間 回復できない", NamedTextColor.RED));
                            Fx.burst(ep.getLocation().add(0, 1, 0), Particle.WITCH, 10, 0.4, 0.05);
                        }
                    }
                });
                return true;
            }
        });

        r.add(new Skill(plugin, "revive", "蘇生", 0, Skill.Kind.INSTANT, Material.TOTEM_OF_UNDYING,
                "直近8秒以内に倒れた味方を、倒れた場所で2人まで生き返らせる") {
            { lockTicks = 20; }

            @Override
            public boolean cast(GamePlayer gp, Player p) {
                List<GamePlayer> down = new ArrayList<>();
                for (GamePlayer m : game().team(gp.team)) {
                    if (m.state == GamePlayer.State.DEAD && m.deathLoc != null && now() - m.deathTick <= 160) down.add(m);
                }
                if (down.isEmpty()) {
                    plugin.glyphHud().notice(p, Component.text("生き返らせられる味方がいない", NamedTextColor.GRAY));
                    return false;
                }
                down.sort(Comparator.comparingDouble(m -> m.deathLoc.getWorld() == p.getWorld() ? m.deathLoc.distanceSquared(p.getLocation()) : 1e9));
                Fx.sound(p.getLocation(), Sound.ITEM_TOTEM_USE, 1.2f, 1.2f);
                for (GamePlayer m : down.subList(0, Math.min(2, down.size()))) {
                    Location at = m.deathLoc.clone();
                    Vfx.Piece beam = vfx().pillar(at, bd(Material.LIME_STAINED_GLASS), 1.0f, 12f, 30, Kits.HEAL);
                    vfx().later(beam, 18, () -> vfx().fade(List.of(beam), 10));
                    later(10, () -> {
                        if (m.state != GamePlayer.State.DEAD) return;
                        game().respawn(m, at);
                        Player mp = m.player();
                        if (mp != null) {
                            mp.sendMessage(Component.text("✚ " + p.getName() + " に蘇生された", NamedTextColor.GREEN));
                            Fx.sound(mp, Sound.ITEM_TOTEM_USE, 1f, 1.4f);
                        }
                    });
                }
                return true;
            }
        });

        // ================================================================ XIX 太陽

        r.add(new Skill(plugin, "march_banner", "進軍旗", 18, Skill.Kind.INSTANT, Material.YELLOW_BANNER,
                "足元に旗を立て、6秒間周りの味方の占領速度を2倍にする。矢で壊せる") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                if (!grounded(p)) return false;
                Location at = Kits.feet(p);
                Gadget g = plugin.gadgets().spawn("war_banner", gp, at, bd(Material.GOLD_BLOCK), new Vector(0.3, 2.4, 0.3), 3, 120);
                Fx.sound(at, Sound.ITEM_GOAT_HORN_SOUND_2, 2f, 1.2f);
                var ring = vfx().ring(at, 8, bd(Material.YELLOW_STAINED_GLASS), 120, 6, Kits.GOLD, null);
                Vfx.Piece cloth = vfx().box(at, bd(Material.YELLOW_WOOL),
                        Vfx.centered(new Vector3f(0.9f, 0.6f, 0.05f), new Quaternionf(), new Vector3f(0.5f, 2.05f, 0)), 120, null, null);
                g.onRemove = () -> { vfx().kill(ring); cloth.d.remove(); };
                return true;
            }
        });

        r.add(new Skill(plugin, "sunspot", "陽だまり", 16, Skill.Kind.INSTANT, Material.SUNFLOWER,
                "足元に回復エリアを作る（4秒、毎秒1回復）") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                Location at = Kits.feet(p);
                Fx.sound(at, Sound.BLOCK_BEACON_POWER_SELECT, 1.2f, 1.6f);
                var ring = vfx().ring(at, 4, bd(Material.YELLOW_STAINED_GLASS), 80, 5, Color.fromRGB(0xFFE27A), null);
                Vfx.Piece disc = vfx().box(at, bd(Material.YELLOW_STAINED_GLASS),
                        Vfx.centered(new Vector3f(0.01f, 0.02f, 0.01f), new Quaternionf(), new Vector3f(0, 0.04f, 0)), 80, null, null);
                vfx().later(disc, 1, () -> Vfx.morph(disc, Vfx.centered(new Vector3f(5.6f, 0.02f, 5.6f), new Quaternionf().rotationY(0.785f), new Vector3f(0, 0.04f, 0)), 6));
                repeat(20, 80, t -> {
                    for (GamePlayer m : alliesNear(gp, at, 4)) healAlly(plugin, gp, m, 1);
                }, () -> { vfx().fade(ring, 6); vfx().fade(List.of(disc), 6); });
                return true;
            }
        });

        r.add(new Skill(plugin, "scorching", "灼熱", 0, Skill.Kind.INSTANT, Material.BLAZE_POWDER,
                "8秒間、周り10ブロックの味方の矢が燃える（当たると燃焼ダメージ）") {
            { lockTicks = 0; }

            @Override
            public boolean cast(GamePlayer gp, Player p) {
                gp.ultActiveUntil = now() + 160;
                Fx.sound(p.getLocation(), Sound.ITEM_FIRECHARGE_USE, 2f, 0.6f);
                game().alertTeam(gp.team, Component.text("灼熱！ 太陽の近くで撃つ矢が燃える", NamedTextColor.GOLD), p.getLocation());
                Vfx.Piece sun = vfx().box(p.getLocation(), bd(Material.SHROOMLIGHT),
                        Vfx.centered(new Vector3f(0.6f), new Quaternionf(), new Vector3f(0, 2.7f, 0)), 160, Color.fromRGB(0xFFB13B), null);
                sun.d.setTeleportDuration(1);
                List<Vfx.Piece> rays = new ArrayList<>();
                for (int i = 0; i < 8; i++) {
                    Vfx.Piece ray = vfx().box(p.getLocation(), bd(Material.ORANGE_STAINED_GLASS), Vfx.centered(new Vector3f(0.1f, 0.1f, 0.5f), new Quaternionf(), new Vector3f()), 160, null, null);
                    ray.d.setTeleportDuration(1);
                    rays.add(ray);
                }
                repeat(1, 160, t -> {
                    if (!gp.alive()) { sun.d.remove(); vfx().kill(rays); return; }
                    Location l = p.getLocation();
                    l.setYaw(0);
                    l.setPitch(0);
                    sun.d.teleport(l);
                    for (int i = 0; i < rays.size(); i++) {
                        double a = Math.PI * 2 * i / rays.size() + t * 0.08;
                        Vfx.Piece ray = rays.get(i);
                        ray.d.teleport(l);
                        ray.d.setTransformation(Vfx.centered(new Vector3f(0.1f, 0.1f, 0.5f), new Quaternionf().rotationY((float) -a + (float) Math.PI / 2),
                                new Vector3f((float) Math.cos(a) * 0.75f, 2.7f, (float) Math.sin(a) * 0.75f)));
                    }
                    if (t % 20 == 0) {
                        var ring = vfx().ring(p.getLocation(), 10, bd(Material.ORANGE_STAINED_GLASS), 10, 0, null, null);
                        for (Vfx.Piece pc : ring) vfx().later(pc, 2, () -> vfx().fade(List.of(pc), 7));
                    }
                }, () -> { sun.d.remove(); vfx().kill(rays); });
                return true;
            }
        });

        // ================================================================ X 運命の輪

        r.add(new Skill(plugin, "gravity_orb", "重力球", 16, Skill.Kind.ARROW, Material.ENDER_PEARL,
                "着弾点に1.5秒、周りの敵を吸い寄せる渦を作る") {
            @Override
            public void onImpact(GamePlayer gp, Impact imp) {
                Location c = imp.location().clone().add(0, 0.5, 0);
                Fx.sound(c, Sound.BLOCK_PORTAL_TRIGGER, 1f, 2f);
                Vfx.Piece core = vfx().box(c, bd(Material.CRYING_OBSIDIAN), Vfx.centered(new Vector3f(0.6f), new Quaternionf(), new Vector3f()), 30, Kits.VIOLET, null);
                var ring = vfx().ring(Kits.dropToGround(c), 5, bd(Material.PURPLE_STAINED_GLASS), 30, 3, Kits.VIOLET, null);
                repeat(1, 30, t -> {
                    core.d.setTransformation(Vfx.centered(new Vector3f(0.6f), new Quaternionf().rotationXYZ(t * 0.3f, t * 0.4f, 0), new Vector3f()));
                    for (GamePlayer e : enemiesNear(gp, c, 5.5)) if (movable(e)) SkillUtil.pull(e, c, 0.35);
                }, () -> { vfx().fade(ring, 5); core.d.remove(); });
            }
        });

        r.add(new Skill(plugin, "rewind", "巻き戻し", 18, Skill.Kind.INSTANT, Material.RECOVERY_COMPASS,
                "見ている味方（いなければ自分）を、3秒前の位置と体力へ戻す") {
            { lockTicks = 0; }

            @Override
            public boolean cast(GamePlayer gp, Player p) {
                GamePlayer target = gp;
                RayTraceResult hit = p.getWorld().rayTraceEntities(p.getEyeLocation(), p.getEyeLocation().getDirection(), 25, 0.6,
                        e -> e instanceof Player o && o != p);
                if (hit != null && hit.getHitEntity() instanceof Player o) {
                    GamePlayer og = game().get(o);
                    if (og != null && og.team == gp.team && og.alive()) target = og;
                }
                Player tp = target.player();
                if (tp == null || target.history.isEmpty()) return false;
                Object[] snap = target.history.peekFirst();
                Location back = ((Location) snap[0]).clone();
                double hp = (Double) snap[1];
                back.setYaw(tp.getLocation().getYaw());
                back.setPitch(tp.getLocation().getPitch());
                Vfx.Piece trail = vfx().beam(tp.getLocation().add(0, 1, 0), back.clone().add(0, 1, 0), bd(Material.CYAN_STAINED_GLASS), 0.3f, 14, Color.fromRGB(0x7FE7FF), null);
                vfx().later(trail, 4, () -> vfx().fade(List.of(trail), 8));
                Fx.sound(tp.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, 1.2f, 1.6f);
                tp.teleport(back);
                tp.setFallDistance(0);
                if (hp > tp.getHealth() && target.antiHealUntil <= now()) tp.setHealth(Math.min(game().maxHealth(tp), hp));
                target.history.clear();
                Fx.sound(back, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1.2f, 1.6f);
                if (target != gp) plugin.glyphHud().notice(tp, Component.text("運命の輪に巻き戻された", NamedTextColor.AQUA));
                return true;
            }
        });

        r.add(new Skill(plugin, "fate_wheel", "運命の転輪", 0, Skill.Kind.INSTANT, Material.HEART_OF_THE_SEA,
                "予告の後、近くの拠点の中心（なければ自分の場所）に大きな渦を作り、2.5秒敵をまとめて吸い寄せる") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                CapturePoint cp = game().nearestPoint(p.getLocation(), plugin.settings().captureRadius + 10);
                Location c = cp != null ? cp.center.clone().add(0, 0.5, 0) : Kits.feet(p).add(0, 0.5, 0);
                Fx.sound(c, Sound.BLOCK_CONDUIT_ACTIVATE, 3f, 0.6f);
                var warn = kits.warnRing(c.clone().add(0, -0.5, 0), 8, 20);
                later(20, () -> {
                    vfx().kill(warn);
                    var outer = vfx().ring(c.clone().add(0, -0.5, 0), 8, bd(Material.PURPLE_STAINED_GLASS), 52, 0, Kits.VIOLET, null);
                    var inner = vfx().ring(c.clone().add(0, -0.3, 0), 4, bd(Material.MAGENTA_STAINED_GLASS), 52, 0, null, null);
                    List<Vfx.Piece> spokes = new ArrayList<>();
                    for (int i = 0; i < 6; i++) {
                        double a = Math.PI * 2 * i / 6;
                        spokes.add(vfx().beam(c.clone().add(0, -0.4, 0), c.clone().add(Math.cos(a) * 8, -0.4, Math.sin(a) * 8), bd(Material.PURPLE_STAINED_GLASS), 0.12f, 52, null, null));
                    }
                    Fx.sound(c, Sound.ENTITY_WARDEN_SONIC_CHARGE, 2f, 1.2f);
                    repeat(1, 50, t -> {
                        for (int i = 0; i < spokes.size(); i++) {
                            double a = Math.PI * 2 * i / spokes.size() + t * 0.12;
                            spokes.get(i).d.setTransformation(Vfx.beamTf(new Vector(Math.cos(a), 0, Math.sin(a)), 0.12f, 8));
                        }
                        for (GamePlayer e : enemiesNear(gp, c, 8.5)) if (movable(e)) SkillUtil.pull(e, c, 0.55);
                    }, () -> { vfx().fade(outer, 5); vfx().fade(inner, 5); vfx().fade(spokes, 5); });
                });
                return true;
            }
        });
    }
}

package io.github.savamiso2.bowconquest.skill;

import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.gadget.Gadget;
import io.github.savamiso2.bowconquest.game.GamePlayer;
import io.github.savamiso2.bowconquest.util.Fx;
import io.github.savamiso2.bowconquest.util.Vfx;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Axis;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 狙撃: 隠者・魔術師・星。 */
final class SniperKit {
    private SniperKit() {}

    static void register(SkillRegistry r, BowConquestPlugin plugin, Kits kits) {
        // ================================================================ IX 隠者

        r.add(new Skill(plugin, "hookshot", "鉤縄", 10, Skill.Kind.INSTANT, Material.LEAD,
                "狙った壁や天井に飛びつく") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                RayTraceResult hit = p.getWorld().rayTraceBlocks(p.getEyeLocation(), p.getEyeLocation().getDirection(), 28);
                if (hit == null || hit.getHitBlock() == null) {
                    plugin.glyphHud().notice(p, Component.text("届く壁がない", NamedTextColor.GRAY));
                    return false;
                }
                Location target = hit.getHitPosition().toLocation(p.getWorld());
                Fx.sound(p.getLocation(), Sound.ENTITY_FISHING_BOBBER_THROW, 1.4f, 0.6f);
                Vfx.Piece rope = vfx().beam(p.getLocation().add(0, 1.2, 0), target, Vfx.chain(Axis.Z), 0.3f, 30, null, null);
                gp.lockUntil = Math.max(gp.lockUntil, now() + 12);
                repeat(1, 30, t -> {
                    if (!gp.alive() || !rope.alive()) { rope.d.remove(); return; }
                    Vector d = target.toVector().subtract(p.getLocation().add(0, 1, 0).toVector());
                    if (d.length() < 1.6) { rope.d.remove(); return; }
                    p.setVelocity(d.normalize().multiply(1.15).add(new Vector(0, 0.06, 0)));
                    p.setFallDistance(0);
                    vfx().aim(rope, p.getLocation().add(0, 1.2, 0), target, 0.3f);
                }, rope.d::remove);
                return true;
            }
        });

        r.add(new Skill(plugin, "lantern_trap", "灯火の罠", 18, Skill.Kind.INSTANT, Material.LANTERN,
                "足元にランタンを置く。近づいた敵は光って遅くなる。矢1本で壊れる") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                if (!grounded(p)) return false;
                plugin.gadgets().limit(gp.id, id, 2);
                Location at = Kits.feet(p);
                Gadget g = plugin.gadgets().spawn(id, gp, at, bd(Material.SOUL_LANTERN), new Vector(0.5, 0.6, 0.5), 1, 40 * 20);
                Fx.sound(at, Sound.BLOCK_LANTERN_PLACE, 1f, 0.8f);
                g.onTick = gg -> {
                    if (gg.age < 20) return;
                    for (GamePlayer e : game().aliveNear(gg.location.clone().add(0, 0.5, 0), 3, gp.team.other())) {
                        Player ep = e.player();
                        if (ep == null || Math.abs(ep.getLocation().getY() - gg.location.getY()) > 2) continue;
                        game().reveal(e, 60, name);
                        ep.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 1, false, true, true));
                        game().alertTeam(gp.team, Component.text("灯火の罠に敵がかかった", NamedTextColor.LIGHT_PURPLE), gg.location);
                        Fx.sound(gg.location, Sound.ENTITY_BLAZE_SHOOT, 1.2f, 1.4f);
                        var ring = vfx().ring(gg.location, 3, bd(Material.LIGHT_BLUE_STAINED_GLASS), 20, 4, Color.fromRGB(0x6FD3FF), null);
                        for (Vfx.Piece pc : ring) vfx().later(pc, 10, () -> vfx().fade(List.of(pc), 8));
                        plugin.gadgets().remove(gg, false);
                        return;
                    }
                };
                return true;
            }
        });

        r.add(new Skill(plugin, "lone_shot", "孤高の一矢", 0, Skill.Kind.INSTANT, Material.SPYGLASS,
                "2秒溜める1発。壁3ブロックまで貫いて18ダメージ。溜めている間は敵にも赤い照準線が見える") {
            { lockTicks = 0; }

            @Override
            public boolean cast(GamePlayer gp, Player p) {
                gp.sniperUntil = now() + 40;
                gp.ultActiveUntil = now() + 40;
                gp.lockUntil = Math.max(gp.lockUntil, now() + 41);
                p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 3, false, false, true));
                Fx.sound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1.6f, 1.8f);
                Vfx.Piece laser = vfx().beam(p.getEyeLocation(), p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(40)),
                        bd(Material.RED_CONCRETE), 0.05f, 42, Color.RED, null);
                repeat(1, 40, t -> {
                    if (!gp.alive()) { laser.d.remove(); return; }
                    Location eye = p.getEyeLocation();
                    RayTraceResult rt = p.getWorld().rayTraceBlocks(eye, eye.getDirection(), 60);
                    Location end = rt != null ? rt.getHitPosition().toLocation(p.getWorld()) : eye.clone().add(eye.getDirection().multiply(60));
                    vfx().aim(laser, eye.clone().add(0, -0.15, 0), end, 0.05f + t * 0.0015f);
                    if (t % 10 == 0) Fx.sound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1.2f, 0.8f + t * 0.03f);
                }, () -> {
                    laser.d.remove();
                    if (gp.alive()) fire(gp, p);
                });
                return true;
            }

            void fire(GamePlayer gp, Player p) {
                Location eye = p.getEyeLocation();
                Vector dir = eye.getDirection().normalize();
                Fx.sound(eye, Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 1.8f);
                Fx.sound(eye, Sound.ITEM_TRIDENT_RIPTIDE_3, 2f, 1.4f);
                Set<Block> walls = new HashSet<>();
                Location at = eye.clone();
                Location end = eye.clone().add(dir.clone().multiply(80));
                for (double t = 0; t < 80; t += 0.25) {
                    at.add(dir.clone().multiply(0.25));
                    Block b = at.getBlock();
                    if (b.getType().isSolid()) {
                        walls.add(b);
                        if (walls.size() > 3) { end = at.clone(); break; }
                    }
                    for (GamePlayer e : game().team(gp.team.other())) {
                        Player ep = e.player();
                        if (ep == null || !e.alive() || ep.getWorld() != at.getWorld()) continue;
                        if (ep.getBoundingBox().expand(0.2).contains(at.toVector())) {
                            game().damage(e, gp, 18, name);
                            Fx.sound(p, Sound.ENTITY_ARROW_HIT_PLAYER, 1f, 0.6f);
                            end = at.clone();
                            t = 999;
                            break;
                        }
                    }
                }
                Vfx.Piece beam = vfx().beam(eye.clone().add(0, -0.15, 0), end, bd(Material.WHITE_CONCRETE), 0.25f, 12, Color.fromRGB(0xE0C8FF), null);
                vfx().later(beam, 2, () -> vfx().fade(List.of(beam), 8));
            }
        });

        // ================================================================ I 魔術師

        r.add(new Skill(plugin, "phantom", "幻影", 14, Skill.Kind.INSTANT, Material.ARMOR_STAND,
                "自分そっくりの分身を前に走らせる。分身を撃った敵は光る") {
            { lockTicks = 4; }

            @Override
            public boolean cast(GamePlayer gp, Player p) {
                Vector dir = flatLook(p);
                spawnDouble(plugin, gp, p, p.getLocation().add(dir.clone().multiply(0.8)), dir, 60);
                Fx.sound(p.getLocation(), Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1.2f, 1.2f);
                return true;
            }
        });

        Map<UUID, Vfx.Piece> phaseMarks = new HashMap<>();
        r.add(new Skill(plugin, "phase", "位相", 12, Skill.Kind.INSTANT, Material.ENDER_PEARL,
                "今いる場所に印を置く。4秒以内にもう一度押すと印の場所へ戻る") {
            { lockTicks = 0; }

            @Override
            public boolean cast(GamePlayer gp, Player p) {
                int slot = slotOf(gp);
                if (gp.recallLoc != null && gp.recallUntil > now()) {
                    Location back = gp.recallLoc.clone();
                    back.setYaw(p.getLocation().getYaw());
                    back.setPitch(p.getLocation().getPitch());
                    Fx.sound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.2f, 1.4f);
                    afterimage(p);
                    p.teleport(back);
                    p.setFallDistance(0);
                    Fx.sound(back, Sound.ENTITY_ENDERMAN_TELEPORT, 1.2f, 1.6f);
                    gp.recallLoc = null;
                    Vfx.Piece m = phaseMarks.remove(gp.id);
                    if (m != null) m.d.remove();
                    return true;
                }
                Location mark = p.getLocation();
                gp.recallLoc = mark;
                gp.recallUntil = now() + 80;
                Vfx.Piece pillar = vfx().pillar(mark, bd(Material.PURPLE_STAINED_GLASS), 0.6f, 2f, 80, Kits.VIOLET);
                Vfx.Piece old = phaseMarks.put(gp.id, pillar);
                if (old != null) old.d.remove();
                Fx.sound(mark, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1f, 1.6f);
                later(81, () -> {
                    if (gp.recallLoc == mark) {
                        gp.recallLoc = null;
                        plugin.skillService().startCooldown(gp, slot, cooldownTicks);
                    }
                });
                return false;
            }

            void afterimage(Player p) {
                Vfx.Piece ghost = vfx().box(p.getLocation(), bd(Material.PURPLE_STAINED_GLASS),
                        Vfx.centered(new Vector3f(0.6f, 1.8f, 0.6f), new Quaternionf(), new Vector3f(0, 0.9f, 0)), 12, Kits.VIOLET, null);
                vfx().later(ghost, 1, () -> vfx().fade(List.of(ghost), 10));
            }
        });

        r.add(new Skill(plugin, "kaleidoscope", "万華鏡", 0, Skill.Kind.INSTANT, Material.AMETHYST_CLUSTER,
                "周りに分身を5体出して同時に動かす。自分は1.5秒透明") {
            { lockTicks = 0; }

            @Override
            public boolean cast(GamePlayer gp, Player p) {
                for (int i = 0; i < 5; i++) {
                    double a = Math.PI * 2 * i / 5 + Math.random() * 0.5;
                    Vector dir = new Vector(Math.cos(a), 0, Math.sin(a));
                    spawnDouble(plugin, gp, p, p.getLocation().add(dir.clone().multiply(1.6)), dir, 80);
                }
                Fx.sound(p.getLocation(), Sound.ENTITY_ILLUSIONER_PREPARE_MIRROR, 2f, 1f);
                for (GamePlayer e : game().team(gp.team.other())) {
                    Player ep = e.player();
                    if (ep != null) ep.hideEntity(plugin, p);
                }
                later(30, () -> {
                    for (GamePlayer e : game().team(gp.team.other())) {
                        Player ep = e.player();
                        if (ep != null) ep.showEntity(plugin, p);
                    }
                });
                return true;
            }
        });

        // ================================================================ XVII 星

        Skill leap = new Skill(plugin, "star_leap", "跳躍", 9, Skill.Kind.INSTANT, Material.FIREWORK_STAR,
                "真上に大きく跳び、ゆっくり落ちる。2回まで溜まる") {
            { lockTicks = 0; }

            @Override
            public boolean cast(GamePlayer gp, Player p) {
                p.setVelocity(flatLook(p).multiply(0.3).setY(1.05));
                p.setFallDistance(0);
                p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 40, 0, false, false, true));
                Fx.sound(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1.4f, 1.2f);
                // 足元に星形の光
                Location c = p.getLocation().add(0, 0.1, 0);
                for (int i = 0; i < 5; i++) {
                    double a = Math.PI * 2 * i / 5;
                    Vfx.Piece ray = vfx().beam(c, c.clone().add(Math.cos(a) * 0.2, 0, Math.sin(a) * 0.2), bd(Material.GOLD_BLOCK), 0.12f, 10, Kits.GOLD, null);
                    Vector3f to = new Vector3f((float) Math.cos(a), 0, (float) Math.sin(a));
                    vfx().later(ray, 1, () -> Vfx.morph(ray, Vfx.beamTf(new Vector(to.x, 0, to.z), 0.12f, 1.4f), 4));
                    vfx().later(ray, 5, () -> vfx().fade(List.of(ray), 4));
                }
                return true;
            }
        };
        leap.maxCharges = 2;
        r.add(leap);

        r.add(new Skill(plugin, "star_mark", "星の印", 14, Skill.Kind.ARROW, Material.NETHER_STAR,
                "当てた敵に星の印。4秒間、味方全員の矢がその敵に+2") {
            @Override
            public void onImpact(GamePlayer gp, Impact imp) {
                GamePlayer v = imp.hitPlayer();
                if (v == null) return;
                Player vp = v.player();
                if (vp == null) return;
                v.starMarkTeam = gp.team;
                v.starMarkUntil = now() + 80;
                plugin.glyphHud().notice(vp, Component.text("⚠ 星の印を付けられた", NamedTextColor.GOLD));
                game().alertTeam(gp.team, Component.text("★ " + vp.getName() + " に星の印（味方の矢+2）", NamedTextColor.GOLD), vp.getLocation());
                Vfx.Piece star = vfx().box(vp.getLocation(), bd(Material.GOLD_BLOCK),
                        Vfx.centered(new Vector3f(0.35f), new Quaternionf().rotationXYZ(0.785f, 0, 0.785f), new Vector3f(0, 2.5f, 0)), 80, Kits.GOLD, null);
                star.d.setTeleportDuration(1);
                vfx().onTick(star, q -> {
                    if (!v.alive() || v.starMarkUntil <= now()) { q.d.remove(); return; }
                    Location l = vp.getLocation();
                    l.setYaw(0);
                    l.setPitch(0);
                    q.d.teleport(l);
                    q.d.setTransformation(Vfx.centered(new Vector3f(0.35f), new Quaternionf().rotationY(q.age() * 0.15f).rotateXYZ(0.785f, 0, 0.785f), new Vector3f(0, 2.5f, 0)));
                });
            }
        });

        r.add(new Skill(plugin, "meteor_shower", "流星群", 0, Skill.Kind.INSTANT, Material.FIRE_CHARGE,
                "4秒間空中に浮き、撃った矢が3本に分かれる。浮いている間は目立つ") {
            { lockTicks = 0; }

            @Override
            public boolean cast(GamePlayer gp, Player p) {
                gp.ultActiveUntil = now() + 80;
                p.setVelocity(p.getVelocity().setY(0.9));
                Fx.sound(p.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 1.5f, 0.6f);
                var halo = vfx().ring(p.getLocation(), 1.1, bd(Material.GOLD_BLOCK), 82, 5, Kits.GOLD, null);
                for (Vfx.Piece h : halo) h.d.setTeleportDuration(1);
                repeat(1, 80, t -> {
                    if (!gp.alive()) { vfx().kill(halo); return; }
                    p.setFallDistance(0);
                    if (t > 8) p.setVelocity(p.getVelocity().multiply(new Vector(0.92, 0, 0.92)).setY(-0.005));
                    Location l = p.getLocation().add(0, -0.2, 0);
                    l.setYaw(0);
                    l.setPitch(0);
                    for (Vfx.Piece h : halo) h.d.teleport(l);
                    if (t % 6 == 0) Fx.burst(p.getLocation(), Particle.END_ROD, 2, 0.4, 0.01);
                }, () -> {
                    vfx().kill(halo);
                    p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 30, 0, false, false, true));
                });
                return true;
            }
        });
    }

    /** 魔術師の分身。dir の向きに走り、敵の矢が当たると消えて撃った敵を光らせる。 */
    static void spawnDouble(BowConquestPlugin plugin, GamePlayer gp, Player p, Location at, Vector dir, int life) {
        Location l = Kits.dropToGround(at.clone().add(0, 1, 0));
        l.setDirection(dir);
        Entity doll = p.getWorld().spawn(l, Mannequin.class, m -> {
            m.setProfile(io.papermc.paper.datacomponent.item.ResolvableProfile.resolvableProfile(p.getPlayerProfile()));
            m.setDescription(null);
            m.setPersistent(false);
            m.getEquipment().setItemInMainHand(new ItemStack(Material.BOW));
            m.customName(p.name());
            m.setCustomNameVisible(false);
        });
        plugin.gadgets().hitHandlerTeams.put(doll.getUniqueId(), gp.team);
        plugin.gadgets().hitHandlers.put(doll.getUniqueId(), by -> {
            Fx.burst(doll.getLocation().add(0, 1, 0), Particle.POOF, 20, 0.3, 0.05);
            Fx.sound(doll.getLocation(), Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1.5f, 1f);
            doll.remove();
            plugin.game().reveal(by, 60, "幻影");
            Player bp = by.player();
            if (bp != null) plugin.glyphHud().notice(bp, Component.text("分身だった！", NamedTextColor.LIGHT_PURPLE));
        });
        Vector step = dir.clone().normalize().multiply(0.26);
        plugin.skillTicker().repeat(1, life, t -> {
            if (!doll.isValid()) return;
            Vector v = doll.getVelocity();
            doll.setVelocity(new Vector(step.getX(), Math.min(v.getY(), 0.2), step.getZ()));
            Location dl = doll.getLocation();
            if (t % 12 == 0 && dl.clone().add(step.clone().normalize()).getBlock().getType().isSolid()
                    && Passives.grounded(p)) doll.setVelocity(doll.getVelocity().setY(0.42));
        }, () -> {
            if (plugin.gadgets().hitHandlers.remove(doll.getUniqueId()) != null) {
                Fx.burst(doll.getLocation().add(0, 1, 0), Particle.POOF, 10, 0.3, 0.05);
                doll.remove();
            }
        });
    }
}

package io.github.savamiso2.bowconquest.skill;

import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.gadget.Gadget;
import io.github.savamiso2.bowconquest.gadget.TempBlocks;
import io.github.savamiso2.bowconquest.game.CapturePoint;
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
import org.bukkit.block.BlockFace;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/** 防衛: 皇帝・吊るされた男・正義。 */
final class DefenseKit {
    private DefenseKit() {}

    static void register(SkillRegistry r, BowConquestPlugin plugin, Kits kits) {
        // ================================================================ IV 皇帝

        r.add(new Skill(plugin, "royal_shield", "王の盾", 10, Skill.Kind.INSTANT, Material.SHIELD,
                "押すと前に盾を構えて矢を止める（最大3秒、弓は引けない）。もう一度押すと下ろし、止めた矢の数だけ次の1発が強くなる") {
            { lockTicks = 0; }

            @Override
            public boolean cast(GamePlayer gp, Player p) {
                int slot = slotOf(gp);
                if (gp.shieldUp) {
                    lower(gp, p, slot);
                    return false;
                }
                gp.shieldUp = true;
                gp.shieldUpUntil = now() + 60;
                gp.shieldBlocked = 0;
                gp.lockUntil = Math.max(gp.lockUntil, now() + 60);
                Fx.sound(p.getLocation(), Sound.ITEM_ARMOR_EQUIP_IRON, 1.5f, 0.7f);
                Vector3f size = new Vector3f(2.2f, 2.1f, 0.12f);
                Vfx.Piece plate = vfx().box(p.getLocation(), bd(Material.LIGHT_BLUE_STAINED_GLASS), Vfx.centered(size, new Quaternionf(), new Vector3f()), 62, Color.fromRGB(0x6FB3C8), null);
                Vfx.Piece frame = vfx().box(p.getLocation(), bd(Material.IRON_BLOCK), Vfx.centered(new Vector3f(2.3f, 0.12f, 0.16f), new Quaternionf(), new Vector3f()), 62, null, null);
                plate.d.setTeleportDuration(1);
                frame.d.setTeleportDuration(1);
                repeat(1, 60, t -> {
                    if (!gp.shieldUp || !gp.alive()) { plate.d.remove(); frame.d.remove(); return; }
                    Vector fwd = flatLook(p);
                    Location c = p.getLocation().add(fwd.clone().multiply(1.3)).add(0, 1.05, 0);
                    c.setYaw(0);
                    c.setPitch(0);
                    plate.d.teleport(c);
                    frame.d.teleport(c);
                    Quaternionf rot = new Quaternionf().rotationY((float) Math.atan2(fwd.getX(), fwd.getZ()));
                    plate.d.setTransformation(Vfx.centered(size, rot, new Vector3f()));
                    frame.d.setTransformation(Vfx.centered(new Vector3f(2.3f, 0.12f, 0.16f), new Quaternionf(rot), new Vector3f(0, 1.05f, 0)));
                    block(gp, p, c, fwd);
                }, () -> {
                    plate.d.remove();
                    frame.d.remove();
                    if (gp.shieldUp) lower(gp, p, slot);
                });
                return false;
            }

            void block(GamePlayer gp, Player p, Location c, Vector fwd) {
                Vector side = fwd.clone().crossProduct(new Vector(0, 1, 0)).normalize();
                for (AbstractArrow a : c.getWorld().getNearbyEntitiesByType(AbstractArrow.class, c, 4)) {
                    if (a.isInBlock() || !(a.getShooter() instanceof Player s)) continue;
                    GamePlayer sp = game().get(s);
                    if (sp == null || sp.team == gp.team) continue;
                    for (double k = 0; k <= 1; k += 0.25) {
                        Vector pos = a.getLocation().toVector().add(a.getVelocity().clone().multiply(k));
                        Vector rel = pos.clone().subtract(c.toVector());
                        if (Math.abs(rel.dot(fwd)) < 0.45 && Math.abs(rel.dot(side)) < 1.15 && Math.abs(rel.getY()) < 1.1) {
                            a.remove();
                            gp.shieldBlocked++;
                            Fx.sound(c, Sound.ITEM_SHIELD_BLOCK, 1.4f, 1f);
                            Fx.burst(pos.toLocation(c.getWorld()), Particle.CRIT, 6, 0.1, 0.1);
                            break;
                        }
                    }
                }
            }

            void lower(GamePlayer gp, Player p, int slot) {
                gp.shieldUp = false;
                gp.lockUntil = now() + 2;
                gp.emperorBonus = Math.min(4, gp.shieldBlocked);
                if (gp.emperorBonus > 0)
                    plugin.glyphHud().notice(p, Component.text("反撃: 次の1発 +" + gp.emperorBonus, NamedTextColor.AQUA));
                Fx.sound(p.getLocation(), Sound.ITEM_ARMOR_EQUIP_CHAIN, 1.2f, 1.2f);
                plugin.skillService().startCooldown(gp, slot, cooldownTicks);
            }
        });

        r.add(new Skill(plugin, "edict_stake", "勅令の杭", 16, Skill.Kind.INSTANT, Material.LIGHTNING_ROD,
                "足元に杭を立てる。4秒間、周り5ブロックの味方の被ダメージを2割減らす。矢3本で壊れる") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                if (!grounded(p)) return false;
                Location at = Kits.feet(p);
                Gadget g = plugin.gadgets().spawn(id, gp, at, bd(Material.POLISHED_DEEPSLATE_WALL), new Vector(0.4, 1.6, 0.4), 3, 80);
                Fx.sound(at, Sound.BLOCK_ANVIL_LAND, 1.2f, 1.4f);
                var ring = vfx().ring(at, 5, bd(Material.LIGHT_BLUE_STAINED_GLASS), 80, 5, Color.fromRGB(0x6FB3C8), null);
                g.onRemove = () -> vfx().kill(ring);
                g.onTick = gg -> {
                    for (GamePlayer m : alliesNear(gp, gg.location, 5)) {
                        m.damageReduction = 0.2;
                        m.damageReductionUntil = now() + 5;
                    }
                };
                return true;
            }
        });

        r.add(new Skill(plugin, "royal_castle", "王城", 0, Skill.Kind.INSTANT, Material.CHISELED_STONE_BRICKS,
                "予告の後、自分の周りを円形の城壁で囲う。中の敵は5秒出られない") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                Location c = Kits.feet(p);
                var warn = kits.warnRing(c, 5, 20);
                Fx.sound(c, Sound.BLOCK_BELL_USE, 2f, 0.6f);
                later(20, () -> {
                    vfx().kill(warn);
                    Block center = c.getBlock();
                    List<Block> cells = new ArrayList<>();
                    Set<Block> seen = new HashSet<>();
                    for (int i = 0; i < 48; i++) {
                        double a = Math.PI * 2 * i / 48;
                        Block col = center.getRelative((int) Math.round(Math.cos(a) * 5), 0, (int) Math.round(Math.sin(a) * 5));
                        for (int k = 0; k < 3 && col.getRelative(BlockFace.DOWN).getType().isAir(); k++) col = col.getRelative(BlockFace.DOWN);
                        for (int k = 0; k < 2 && col.getType().isSolid(); k++) col = col.getRelative(BlockFace.UP);
                        if (!seen.add(col)) continue;
                        for (int h = 0; h < 3; h++) cells.add(col.getRelative(BlockFace.UP, h));
                    }
                    plugin.tempBlocks().place(cells, bd(Material.STONE_BRICKS), 100, 0, gp.team);
                    vfx().shockwave(c, 5, bd(Material.STONE_BRICKS));
                    Fx.sound(c, Sound.BLOCK_ANVIL_LAND, 2.5f, 0.5f);
                    // 城壁の上に旗の柱
                    for (int i = 0; i < 4; i++) {
                        double a = Math.PI / 2 * i + Math.PI / 4;
                        Location top = Kits.dropToGround(c.clone().add(Math.cos(a) * 5, 4, Math.sin(a) * 5)).add(0, 3, 0);
                        vfx().pillar(top, bd(gp.team == io.github.savamiso2.bowconquest.game.Team.RED ? Material.RED_WOOL : Material.BLUE_WOOL), 0.25f, 1.4f, 100, null);
                    }
                });
                return true;
            }
        });

        // ================================================================ XII 吊るされた男

        r.add(new Skill(plugin, "hang_trap", "吊り罠", 12, Skill.Kind.INSTANT, Material.COBWEB,
                "罠を投げて置く。踏んだ敵は1秒宙に吊られて動けない") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                kits.throwItem(p, Material.COBWEB, 1.0, at -> {
                    plugin.gadgets().limit(gp.id, id, 2);
                    Gadget g = plugin.gadgets().spawn(id, gp, at, bd(Material.COBWEB), new Vector(1.2, 0.12, 1.2), 1, 30 * 20);
                    Fx.sound(at, Sound.BLOCK_WOOL_PLACE, 1f, 0.6f);
                    g.onTick = gg -> {
                        if (gg.age < 10) return;
                        for (GamePlayer e : game().aliveNear(gg.location.clone().add(0, 0.3, 0), 1.2, gp.team.other())) {
                            Player ep = e.player();
                            if (ep == null || Math.abs(ep.getLocation().getY() - gg.location.getY()) > 0.9) continue;
                            plugin.gadgets().remove(gg, false);
                            if (!root(gp, e, 22)) return;
                            Location up = ep.getLocation().add(0, 0.9, 0);
                            ep.teleport(up);
                            e.hangY = up.getY();
                            plugin.glyphHud().notice(ep, Component.text("吊るされた！", NamedTextColor.RED));
                            Fx.sound(gg.location, Sound.BLOCK_CHAIN_PLACE, 2f, 0.6f);
                            game().alertTeam(gp.team, Component.text("吊り罠に敵がかかった", NamedTextColor.AQUA), gg.location);
                            Vfx.Piece rope = vfx().beam(up.clone().add(0, 4, 0), up.clone().add(0, 1.6, 0), Vfx.chain(Axis.Z), 0.4f, 22, null, null);
                            later(22, () -> { e.hangY = Double.NaN; rope.d.remove(); });
                            return;
                        }
                    };
                });
                return true;
            }
        });

        r.add(new Skill(plugin, "ice_wall", "氷の壁", 16, Skill.Kind.INSTANT, Material.PACKED_ICE,
                "目の前に横5×縦3の氷の壁を立てる。矢5本で壊れ、6秒で溶ける") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                List<Block> cells = SkillUtil.wall(p.getLocation(), cardinal(p), 2, 5, 3);
                TempBlocks.Group g = plugin.tempBlocks().place(cells, plugin.settings().block("ice-wall", Material.PACKED_ICE), 120, 5, gp.team);
                if (g.blocks.isEmpty()) return false;
                Fx.cast(p.getLocation(), Kits.ICE, Sound.BLOCK_GLASS_PLACE);
                Random rnd = new Random();
                int total = g.blocks.size();
                g.onTick = gg -> {
                    int left = gg.expireAt - now();
                    if (left < 60 && left % 6 == 0 && !gg.blocks.isEmpty() && gg.blocks.size() > total * left / 60.0) {
                        Block b = gg.blocks.get(rnd.nextInt(gg.blocks.size()));
                        plugin.tempBlocks().removeBlock(b);
                        Fx.sound(b.getLocation(), Sound.BLOCK_GLASS_BREAK, 0.6f, 1.5f);
                    }
                };
                return true;
            }
        });

        r.add(new Skill(plugin, "time_stop", "時止め", 0, Skill.Kind.INSTANT, Material.CLOCK,
                "自分の周り半径6の球の中で3秒、敵も矢も20%の速さになる。止まった矢は終わると一斉に動き出す") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                Location c = p.getLocation().add(0, 0.5, 0);
                double rad = 6;
                Fx.sound(c, Sound.BLOCK_BEACON_DEACTIVATE, 2.5f, 0.5f);
                Fx.sound(c, Sound.BLOCK_NOTE_BLOCK_BASEDRUM, 2.5f, 0.5f);
                var dome = vfx().dome(c.clone().add(0, -0.5, 0), rad, bd(Material.LIGHT_BLUE_STAINED_GLASS), 62, null);
                var floor = vfx().ring(c.clone().add(0, -0.5, 0), rad, bd(Material.CYAN_STAINED_GLASS), 62, 4, Kits.ICE, null);
                Map<UUID, Vector> frozen = new HashMap<>();
                Map<UUID, AbstractArrow> arrows = new HashMap<>();
                repeat(1, 60, t -> {
                    for (AbstractArrow a : c.getWorld().getNearbyEntitiesByType(AbstractArrow.class, c, rad)) {
                        if (a.isInBlock() || frozen.containsKey(a.getUniqueId())) continue;
                        frozen.put(a.getUniqueId(), a.getVelocity());
                        arrows.put(a.getUniqueId(), a);
                        a.setGravity(false);
                    }
                    for (var en : frozen.entrySet()) {
                        AbstractArrow a = arrows.get(en.getKey());
                        if (a != null && a.isValid() && !a.isInBlock()) a.setVelocity(en.getValue().clone().multiply(0.03));
                    }
                    for (GamePlayer e : enemiesNear(gp, c, rad)) {
                        Player ep = e.player();
                        if (ep == null) continue;
                        ep.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 6, 4, false, false, true));
                        ep.setVelocity(ep.getVelocity().multiply(0.2));
                        plugin.postFx().pulse(ep, io.github.savamiso2.bowconquest.hud.PostFx.FROST, 6);
                    }
                    if (t % 20 == 0) Fx.sound(c, Sound.BLOCK_NOTE_BLOCK_HAT, 2f, 0.5f);
                }, () -> {
                    vfx().fade(dome, 6);
                    vfx().fade(floor, 6);
                    Fx.sound(c, Sound.BLOCK_BEACON_ACTIVATE, 2.5f, 1.6f);
                    for (var en : frozen.entrySet()) {
                        AbstractArrow a = arrows.get(en.getKey());
                        if (a == null || !a.isValid()) continue;
                        a.setGravity(true);
                        if (!a.isInBlock()) a.setVelocity(en.getValue());
                    }
                });
                return true;
            }
        });

        // ================================================================ XI 正義

        r.add(new Skill(plugin, "verdict_arrow", "断罪の矢", 11, Skill.Kind.ARROW, Material.IRON_SWORD,
                "拠点の中にいる敵に当てると、拠点の外まで押し出す") {
            @Override
            public void onImpact(GamePlayer gp, Impact imp) {
                GamePlayer v = imp.hitPlayer();
                if (v == null || !movable(v)) return;
                Player vp = v.player();
                if (vp == null) return;
                CapturePoint cp = game().pointAt(vp.getLocation());
                Vector out;
                double power;
                if (cp != null) {
                    out = vp.getLocation().toVector().subtract(cp.center.toVector()).setY(0);
                    if (out.lengthSquared() < 1e-3) out = imp.arrow().getVelocity().setY(0);
                    power = 1.3 + (cp.radius - Math.min(cp.radius, out.length())) * 0.22;
                    plugin.glyphHud().notice(vp, Component.text("拠点から押し出された！", NamedTextColor.RED));
                } else {
                    out = imp.arrow().getVelocity().setY(0);
                    power = 0.9;
                }
                if (out.lengthSquared() < 1e-3) out = new Vector(1, 0, 0);
                Vector v2 = out.normalize().multiply(power).setY(0.5);
                later(1, () -> vp.setVelocity(v2));
                Fx.sound(vp.getLocation(), Sound.BLOCK_ANVIL_LAND, 1.2f, 1.6f);
                Vfx.Piece blade = vfx().beam(vp.getLocation().add(0, 3, 0), vp.getLocation().add(0, 0.2, 0), bd(Material.WHITE_CONCRETE), 0.15f, 8, Color.fromRGB(0xEAF4FF), null);
                vfx().later(blade, 2, () -> vfx().fade(List.of(blade), 5));
            }
        });

        r.add(new Skill(plugin, "scales", "天秤", 16, Skill.Kind.ARROW, Material.GOLD_INGOT,
                "当てた敵と自分の位置を入れ替える") {
            @Override
            public void onImpact(GamePlayer gp, Impact imp) {
                GamePlayer v = imp.hitPlayer();
                Player sp = gp.player();
                if (v == null || sp == null || !movable(v)) return;
                Player vp = v.player();
                if (vp == null) return;
                Location a = sp.getLocation(), b = vp.getLocation();
                Location na = b.clone(), nb = a.clone();
                na.setYaw(a.getYaw());
                na.setPitch(a.getPitch());
                nb.setYaw(b.getYaw());
                nb.setPitch(b.getPitch());
                Vfx.Piece link = vfx().beam(a.clone().add(0, 1, 0), b.clone().add(0, 1, 0), bd(Material.GOLD_BLOCK), 0.12f, 10, Kits.GOLD, null);
                vfx().later(link, 3, () -> vfx().fade(List.of(link), 6));
                later(1, () -> {
                    sp.teleport(na);
                    vp.teleport(nb);
                    sp.setFallDistance(0);
                    vp.setFallDistance(0);
                    Fx.sound(na, Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1.5f, 0.8f);
                    Fx.sound(nb, Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1.5f, 0.8f);
                    plugin.glyphHud().notice(vp, Component.text("天秤で入れ替えられた！", NamedTextColor.RED));
                });
            }
        });

        r.add(new Skill(plugin, "sanctuary", "聖域", 0, Skill.Kind.INSTANT, Material.BEACON,
                "近くの拠点を6秒ドームで覆う。敵は入れず占領も止まり、敵の矢は中に届かない") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                CapturePoint cp = game().nearestPoint(p.getLocation(), plugin.settings().captureRadius + 8);
                if (cp == null) {
                    plugin.glyphHud().notice(p, Component.text("拠点の近くで使う", NamedTextColor.GRAY));
                    return false;
                }
                cp.lockdownUntil = now() + 120;
                cp.lockdownTeam = gp.team;
                double r0 = cp.radius + 0.5;
                Fx.sound(cp.center, Sound.BLOCK_BEACON_ACTIVATE, 3f, 0.6f);
                Material glass = gp.team == io.github.savamiso2.bowconquest.game.Team.RED ? Material.RED_STAINED_GLASS : Material.BLUE_STAINED_GLASS;
                var dome = vfx().dome(cp.center, r0, bd(glass), 120, null);
                repeat(1, 120, t -> {
                    for (GamePlayer e : game().aliveNear(cp.center, r0 + 1, gp.team.other())) {
                        Player ep = e.player();
                        if (ep == null) continue;
                        Vector out = ep.getLocation().toVector().subtract(cp.center.toVector()).setY(0);
                        if (out.lengthSquared() < 1e-3) out = new Vector(1, 0, 0);
                        ep.setVelocity(out.normalize().multiply(0.6).setY(0.2));
                    }
                    for (AbstractArrow a : cp.center.getWorld().getNearbyEntitiesByType(AbstractArrow.class, cp.center, r0 + 1.5)) {
                        if (a.isInBlock() || !(a.getShooter() instanceof Player s)) continue;
                        GamePlayer sp = game().get(s);
                        if (sp == null || sp.team == gp.team) continue;
                        double d = a.getLocation().distance(cp.center);
                        if (d <= r0 + 0.6 && d >= r0 - 1.2) {
                            Fx.burst(a.getLocation(), Particle.ELECTRIC_SPARK, 6, 0.1, 0.05);
                            Fx.sound(a.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_HIT, 1f, 1.4f);
                            a.remove();
                        }
                    }
                }, () -> vfx().fade(dome, 6));
                return true;
            }
        });
    }
}

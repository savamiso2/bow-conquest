package io.github.savamiso2.bowconquest.skill;

import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.gadget.Gadget;
import io.github.savamiso2.bowconquest.game.GamePlayer;
import io.github.savamiso2.bowconquest.util.Fx;
import io.github.savamiso2.bowconquest.util.Vfx;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.entity.WindCharge;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** 偵察: 女教皇・月・愚者。 */
final class ReconKit {
    private ReconKit() {}

    static void register(SkillRegistry r, BowConquestPlugin plugin, Kits kits) {
        // ================================================================ II 女教皇

        r.add(new Skill(plugin, "sonar_arrow", "聴診矢", 15, Skill.Kind.ARROW, Material.SPECTRAL_ARROW,
                "刺さると2回波を出し、周り12ブロックの敵を味方に見せる。刺さった矢は撃ち落とせる") {
            @Override
            public void onImpact(GamePlayer gp, Impact imp) {
                Location at = imp.location().clone();
                Gadget g = plugin.gadgets().spawn(id, gp, at.clone().add(0, -0.25, 0), bd(Material.AMETHYST_CLUSTER), new Vector(0.5, 0.5, 0.5), 1, 45);
                Fx.sound(at, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 2f, 1.2f);
                pulse(gp, at);
                later(30, () -> { if (!g.dead) pulse(gp, at); });
            }

            void pulse(GamePlayer gp, Location at) {
                Fx.sound(at, Sound.BLOCK_SCULK_SENSOR_CLICKING, 2f, 1.4f);
                var ring = vfx().ring(Kits.dropToGround(at), 12, bd(Material.YELLOW_STAINED_GLASS), 18, 10, Kits.GOLD, null);
                for (Vfx.Piece pc : ring) vfx().later(pc, 12, () -> vfx().fade(List.of(pc), 5));
                for (GamePlayer e : enemiesNear(gp, at, 12)) game().reveal(e, 50, name);
            }
        });

        r.add(new Skill(plugin, "scan_eye", "透視の眼", 18, Skill.Kind.INSTANT, Material.ENDER_EYE,
                "前方の扇形を一瞬調べて、中の敵を3秒見せる。調べたことは敵にも分かる") {
            { lockTicks = 4; }

            @Override
            public boolean cast(GamePlayer gp, Player p) {
                Location eye = p.getEyeLocation();
                Vector look = eye.getDirection().normalize();
                Fx.sound(p.getLocation(), Sound.ENTITY_ENDER_EYE_DEATH, 1.6f, 0.7f);
                // 扇の骨
                for (int i = -2; i <= 2; i++) {
                    Vector d = look.clone().rotateAroundY(Math.toRadians(i * 16));
                    Vfx.Piece ray = vfx().beam(eye.clone().add(0, -0.3, 0), eye.clone().add(0, -0.3, 0).add(d.multiply(2)), bd(Material.YELLOW_STAINED_GLASS), 0.06f, 14, Kits.GOLD, null);
                    Vector far = look.clone().rotateAroundY(Math.toRadians(i * 16));
                    vfx().later(ray, 1, () -> Vfx.morph(ray, Vfx.beamTf(far, 0.06f, 26f), 6));
                    vfx().later(ray, 8, () -> vfx().fade(List.of(ray), 5));
                }
                for (GamePlayer e : enemiesNear(gp, p.getLocation(), 30)) {
                    Player ep = e.player();
                    if (ep == null) continue;
                    Vector to = ep.getLocation().add(0, 1, 0).toVector().subtract(eye.toVector());
                    if (to.lengthSquared() < 1e-3 || to.normalize().dot(look) < Math.cos(Math.toRadians(35))) continue;
                    game().reveal(e, 60, name);
                }
                return true;
            }
        });

        r.add(new Skill(plugin, "beast_hunt", "獣の狩り", 0, Skill.Kind.INSTANT, Material.BONE,
                "8秒間、自分だけ壁越しに敵が見え、足が速くなる。倒すと時間が延びる") {
            { lockTicks = 0; }

            @Override
            public boolean cast(GamePlayer gp, Player p) {
                gp.ultActiveUntil = now() + 160;
                p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 160, 1, false, true, true));
                Fx.sound(p.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 1.4f, 1.3f);
                List<Player> me = List.of(p);
                for (GamePlayer e : game().team(gp.team.other())) {
                    Player ep = e.player();
                    if (ep == null) continue;
                    Vfx.Piece mark = vfx().box(ep.getLocation(), bd(Material.RED_STAINED_GLASS),
                            Vfx.centered(new Vector3f(0.7f, 1.9f, 0.7f), new Quaternionf(), new Vector3f(0, 0.95f, 0)), 400, Color.fromRGB(0xFF4040), me);
                    mark.d.setTeleportDuration(1);
                    vfx().onTick(mark, q -> {
                        if (!gp.alive() || gp.ultActiveUntil <= now()) { q.d.remove(); return; }
                        boolean show = e.alive() && ep.isOnline() && ep.getWorld() == p.getWorld();
                        if (!show) {
                            q.d.setTransformation(Vfx.centered(new Vector3f(0.001f), new Quaternionf(), new Vector3f()));
                            return;
                        }
                        Location l = ep.getLocation();
                        l.setYaw(0);
                        l.setPitch(0);
                        q.d.teleport(l);
                        q.d.setTransformation(Vfx.centered(new Vector3f(0.7f, 1.9f, 0.7f), new Quaternionf(), new Vector3f(0, 0.95f, 0)));
                    });
                }
                return true;
            }
        });

        // ================================================================ XVIII 月

        r.add(new Skill(plugin, "hunter_mark", "狩人の印", 12, Skill.Kind.ARROW, Material.SCULK_VEIN,
                "当てた敵に印。印のある敵に次の1発が当たると+4") {
            @Override
            public void onImpact(GamePlayer gp, Impact imp) {
                GamePlayer v = imp.hitPlayer();
                if (v == null) return;
                Player vp = v.player();
                if (vp == null) return;
                v.moonMarkBy = gp.id;
                v.moonMarkUntil = now() + 120;
                plugin.glyphHud().notice(vp, Component.text("⚠ 狩人の印を付けられた", TextColor.color(0xA97AE0)));
                Fx.sound(vp.getLocation(), Sound.BLOCK_SCULK_SHRIEKER_SHRIEK, 0.8f, 1.6f);
                Vfx.Piece m = vfx().box(vp.getLocation(), bd(Material.SCULK),
                        Vfx.centered(new Vector3f(0.3f), new Quaternionf(), new Vector3f(0, 2.4f, 0)), 120, Kits.VIOLET, null);
                m.d.setTeleportDuration(1);
                vfx().onTick(m, q -> {
                    if (!v.alive() || v.moonMarkUntil <= now()) { q.d.remove(); return; }
                    Location l = vp.getLocation();
                    l.setYaw(0);
                    l.setPitch(0);
                    q.d.teleport(l);
                    q.d.setTransformation(Vfx.centered(new Vector3f(0.3f), new Quaternionf().rotationXYZ(q.age() * 0.1f, q.age() * 0.13f, 0), new Vector3f(0, 2.4f, 0)));
                });
            }
        });

        r.add(new Skill(plugin, "shadow_walk", "影渡り", 14, Skill.Kind.INSTANT, Material.BLACK_DYE,
                "2秒間、当たらない影になって速く動く。弓は引けない") {
            { lockTicks = 40; }

            @Override
            public boolean cast(GamePlayer gp, Player p) {
                gp.invulnUntil = now() + 40;
                p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 40, 2, false, false, true));
                Fx.sound(p.getLocation(), Sound.ENTITY_PHANTOM_FLAP, 1.4f, 0.6f);
                Vfx.Piece shade = vfx().box(p.getLocation(), bd(Material.BLACK_STAINED_GLASS),
                        Vfx.centered(new Vector3f(0.8f, 2f, 0.8f), new Quaternionf(), new Vector3f(0, 1f, 0)), 40, null, null);
                shade.d.setTeleportDuration(1);
                vfx().onTick(shade, q -> {
                    if (!gp.alive()) { q.d.remove(); return; }
                    Location l = p.getLocation();
                    l.setYaw(0);
                    l.setPitch(0);
                    q.d.teleport(l);
                    if (q.age() % 3 == 0) Fx.burst(p.getLocation().add(0, 1, 0), Particle.SMOKE, 4, 0.3, 0.01);
                });
                return true;
            }
        });

        r.add(new Skill(plugin, "new_moon", "新月", 0, Skill.Kind.INSTANT, Material.BLACK_CONCRETE,
                "敵全員の視界が5秒暗くなる。その間にもう一度Fで、照準の先の敵の背後へ飛ぶ") {
            { lockTicks = 0; }

            @Override
            public boolean cast(GamePlayer gp, Player p) {
                gp.ultActiveUntil = now() + 100;
                gp.ultRecastUntil = now() + 100;
                Fx.sound(p.getLocation(), Sound.AMBIENT_CAVE, 3f, 0.6f);
                for (GamePlayer e : game().team(gp.team.other())) {
                    Player ep = e.player();
                    if (ep == null || !e.alive()) continue;
                    ep.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 100, 0, false, false, true));
                    plugin.postFx().pulse(ep, io.github.savamiso2.bowconquest.hud.PostFx.SMOKE, 100);
                    plugin.glyphHud().notice(ep, Component.text("⚠ 新月 ― 闇が来る", TextColor.color(0xA97AE0)));
                }
                plugin.glyphHud().notice(p, Component.text("もう一度Fで敵の背後へ", NamedTextColor.LIGHT_PURPLE));
                return true;
            }

            @Override
            public void recast(GamePlayer gp, Player p) {
                RayTraceResult hit = p.getWorld().rayTraceEntities(p.getEyeLocation(), p.getEyeLocation().getDirection(), 40, 0.8,
                        e -> e instanceof Player o && o != p && game().get(o) != null && game().get(o).team != gp.team && game().get(o).alive());
                if (hit == null || !(hit.getHitEntity() instanceof Player target)) {
                    plugin.glyphHud().notice(p, Component.text("照準の先に敵がいない", NamedTextColor.GRAY));
                    return;
                }
                var block = p.getWorld().rayTraceBlocks(p.getEyeLocation(), target.getEyeLocation().toVector().subtract(p.getEyeLocation().toVector()),
                        p.getEyeLocation().distance(target.getEyeLocation()));
                if (block != null && block.getHitBlock() != null) {
                    plugin.glyphHud().notice(p, Component.text("見えている敵にだけ飛べる", NamedTextColor.GRAY));
                    return;
                }
                gp.ultRecastUntil = 0;
                Vector back = target.getLocation().getDirection().setY(0);
                if (back.lengthSquared() < 1e-3) back = new Vector(1, 0, 0);
                Location dest = target.getLocation().subtract(back.normalize().multiply(1.6));
                if (dest.getBlock().getType().isSolid() || dest.clone().add(0, 1, 0).getBlock().getType().isSolid()) dest = target.getLocation();
                dest.setDirection(target.getLocation().toVector().subtract(dest.toVector()));
                Vfx.Piece hole = vfx().pillar(p.getLocation(), bd(Material.BLACK_CONCRETE), 0.9f, 2.2f, 14, null);
                vfx().later(hole, 6, () -> vfx().fade(List.of(hole), 7));
                p.teleport(dest);
                gp.lockUntil = 0;
                Fx.sound(dest, Sound.ENTITY_ENDERMAN_TELEPORT, 1.5f, 0.5f);
                Fx.burst(dest.clone().add(0, 1, 0), Particle.SQUID_INK, 20, 0.4, 0.05);
            }
        });

        // ================================================================ 0 愚者

        r.add(new Skill(plugin, "gust", "突風", 8, Skill.Kind.INSTANT, Material.WIND_CHARGE,
                "風の玉を撃つ。足元に撃てば自分が飛び、敵に当てれば押し出せる") {
            { lockTicks = 4; }

            @Override
            public boolean cast(GamePlayer gp, Player p) {
                p.launchProjectile(WindCharge.class, p.getEyeLocation().getDirection().multiply(1.6));
                Fx.sound(p.getLocation(), Sound.ENTITY_BREEZE_SHOOT, 1.2f, 1.2f);
                return true;
            }
        });

        r.add(new Skill(plugin, "fortune_arrow", "運試しの矢", 12, Skill.Kind.INSTANT, Material.PAPER,
                "押すたびに「遅く・光る・吹き飛ぶ」が順番に切り替わり、次に撃った矢にその効果が乗る") {
            { lockTicks = 0; }

            @Override
            public boolean cast(GamePlayer gp, Player p) {
                gp.foolCard = (gp.foolCard + 1) % 3;
                NamedTextColor[] cols = {NamedTextColor.AQUA, NamedTextColor.YELLOW, NamedTextColor.RED};
                plugin.glyphHud().notice(p, Component.text("運試し: 次の矢は「" + Passives.CARD_NAMES[gp.foolCard] + "」", cols[gp.foolCard]));
                Fx.sound(p, Sound.ITEM_BOOK_PAGE_TURN, 1f, 1.2f + gp.foolCard * 0.2f);
                Material[] looks = {Material.LIGHT_BLUE_STAINED_GLASS, Material.YELLOW_STAINED_GLASS, Material.RED_STAINED_GLASS};
                Location front = p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(1.2)).add(0, -0.3, 0);
                Vfx.Piece card = vfx().box(front, bd(looks[gp.foolCard]),
                        Vfx.centered(new Vector3f(0.35f, 0.5f, 0.03f), new Quaternionf().rotationY((float) Math.toRadians(-p.getLocation().getYaw())), new Vector3f()), 10, null, List.of(p));
                vfx().later(card, 4, () -> vfx().fade(List.of(card), 5));
                return false; // クールダウンは矢を撃ったときに始まる
            }
        });

        r.add(new Skill(plugin, "departure_wind", "旅立ちの風", 0, Skill.Kind.INSTANT, Material.FEATHER,
                "8秒間、味方全員が速くなり二段ジャンプでき、矢もまっすぐ飛ぶ") {
            { lockTicks = 0; }

            @Override
            public boolean cast(GamePlayer gp, Player p) {
                gp.ultActiveUntil = now() + 160;
                game().setTailwind(gp.team, 160);
                Fx.sound(p.getLocation(), Sound.ENTITY_BREEZE_IDLE_AIR, 3f, 0.8f);
                game().alertTeam(gp.team, Component.text("旅立ちの風！ 8秒間 速く・二段ジャンプ・矢がまっすぐ", NamedTextColor.AQUA), p.getLocation());
                for (GamePlayer m : game().team(gp.team)) {
                    Player mp = m.player();
                    if (mp == null || !m.alive()) continue;
                    m.doubleJumpUntil = now() + 160;
                    mp.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 160, 1, false, true, true));
                    List<Vfx.Piece> ring = vfx().ring(mp.getLocation(), 0.9, bd(Material.WHITE_STAINED_GLASS), 160, 4, Color.fromRGB(0xDDF7FF), null);
                    List<Vfx.Piece> rr = new ArrayList<>(ring);
                    for (Vfx.Piece pc : rr) pc.d.setTeleportDuration(2);
                    repeat(2, 160, t -> {
                        if (!m.alive()) { vfx().kill(rr); return; }
                        Location l = mp.getLocation();
                        l.setYaw(0);
                        l.setPitch(0);
                        for (Vfx.Piece pc : rr) pc.d.teleport(l);
                    }, () -> vfx().kill(rr));
                }
                return true;
            }
        });
    }
}

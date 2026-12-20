package io.github.savamiso2.bowconquest.skill;

import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.game.GamePlayer;
import io.github.savamiso2.bowconquest.util.Fx;
import io.github.savamiso2.bowconquest.util.Keys;
import io.github.savamiso2.bowconquest.util.Vfx;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Axis;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** 突撃: 戦車・悪魔・塔。 */
final class AssaultKit {
    private AssaultKit() {}

    static void register(SkillRegistry r, BowConquestPlugin plugin, Kits kits) {
        // ================================================================ VII 戦車

        r.add(new Skill(plugin, "lunge", "突進", 9, Skill.Kind.INSTANT, Material.MINECART,
                "前に6ブロック突っ込む。敵にぶつかると打ち上げ、2秒以内の1発が即フルチャージ") {
            { lockTicks = 6; }

            @Override
            public boolean cast(GamePlayer gp, Player p) {
                Vector dir = flatLook(p);
                Fx.sound(p.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 0.7f, 1.6f);
                Set<UUID> hit = new HashSet<>();
                repeat(1, 6, t -> {
                    if (!gp.alive()) return;
                    p.setVelocity(dir.clone().multiply(1.25).setY(Math.min(0.1, p.getVelocity().getY())));
                    p.setFallDistance(0);
                    trail(p, gp.team.color);
                    for (GamePlayer e : enemiesNear(gp, p.getLocation(), 1.6)) {
                        if (!hit.add(e.id)) continue;
                        Player ep = e.player();
                        if (ep == null) continue;
                        game().damage(e, gp, 2, name);
                        if (movable(e)) ep.setVelocity(dir.clone().multiply(0.6).setY(0.6));
                        gp.freeFull = true;
                        gp.freeFullUntil = now() + 40;
                        Fx.sound(ep.getLocation(), Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1.4f, 0.7f);
                        plugin.glyphHud().notice(p, Component.text("ヒット！ 次の1発がフルチャージ", NamedTextColor.GOLD));
                    }
                });
                return true;
            }

            void trail(Player p, Color c) {
                Location at = p.getLocation().add(0, 0.05, 0);
                Vector d = flatLook(p);
                Vfx.Piece pc = vfx().beam(at.clone().subtract(d.clone().multiply(0.8)), at, bd(Material.RED_STAINED_GLASS), 0.5f, 10, null, null);
                vfx().later(pc, 2, () -> vfx().fade(List.of(pc), 7));
            }
        });

        r.add(new Skill(plugin, "iron_hide", "鉄の装甲", 14, Skill.Kind.INSTANT, Material.IRON_CHESTPLATE,
                "4秒間シールド4。その間は足止めと引き寄せが効かない") {
            { lockTicks = 0; }

            @Override
            public boolean cast(GamePlayer gp, Player p) {
                gp.shield = 4;
                gp.shieldUntil = now() + 80;
                gp.unstoppableUntil = now() + 80;
                Fx.sound(p.getLocation(), Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.6f, 0.8f);
                // 体の周りを回る鉄板4枚
                for (int i = 0; i < 4; i++) {
                    double base = Math.PI / 2 * i;
                    Vfx.Piece pc = vfx().box(p.getLocation(), bd(Material.IRON_BLOCK),
                            Vfx.centered(new Vector3f(0.5f, 0.7f, 0.08f), new Quaternionf(), new Vector3f()), 80, null, null);
                    pc.d.setTeleportDuration(1);
                    vfx().onTick(pc, q -> {
                        if (!gp.alive() || gp.shield <= 0 || gp.shieldUntil <= now()) { q.d.remove(); return; }
                        double a = base + q.age() * 0.18;
                        Location c = p.getLocation().add(0, 1.0, 0);
                        c.setYaw(0);
                        c.setPitch(0);
                        q.d.teleport(c);
                        Quaternionf rot = new Quaternionf().rotationY((float) (-a + Math.PI / 2));
                        q.d.setTransformation(Vfx.centered(new Vector3f(0.5f, 0.7f, 0.08f), rot,
                                new Vector3f((float) Math.cos(a) * 0.75f, 0, (float) Math.sin(a) * 0.75f)));
                    });
                }
                return true;
            }
        });

        r.add(new Skill(plugin, "triumph", "凱旋", 0, Skill.Kind.INSTANT, Material.GOLDEN_HORSE_ARMOR,
                "3秒間止まらない突進。ぶつかった敵を跳ね飛ばし、後ろの味方も速くなる。進路は光る線で予告") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                gp.ultActiveUntil = now() + 60;
                gp.unstoppableUntil = now() + 60;
                gp.lockUntil = now() + 60;
                Fx.sound(p.getLocation(), Sound.EVENT_RAID_HORN, 3f, 1.2f);
                Set<UUID> hit = new HashSet<>();
                Set<UUID> buffed = new HashSet<>();
                Vfx.Piece lane = vfx().beam(p.getLocation().add(0, 0.1, 0), p.getLocation().add(flatLook(p).multiply(8)).add(0, 0.1, 0),
                        bd(Material.YELLOW_STAINED_GLASS), 0.9f, 62, Kits.GOLD, null);
                repeat(1, 60, t -> {
                    if (!gp.alive()) { lane.d.remove(); return; }
                    Vector dir = flatLook(p);
                    p.setVelocity(dir.clone().multiply(0.72).setY(Math.min(p.getVelocity().getY(), 0.42)));
                    p.setFallDistance(0);
                    Location at = p.getLocation().add(0, 0.08, 0);
                    vfx().aim(lane, at, at.clone().add(dir.clone().multiply(8)), 0.9f);
                    if (t % 2 == 0) p.getWorld().spawnParticle(Particle.BLOCK, p.getLocation(), 4, 0.3, 0, 0.3, 0, Material.GOLD_BLOCK.createBlockData());
                    for (GamePlayer e : enemiesNear(gp, p.getLocation(), 1.8)) {
                        if (!hit.add(e.id)) continue;
                        Player ep = e.player();
                        if (ep == null) continue;
                        game().damage(e, gp, 5, name);
                        Vector side = ep.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
                        if (side.lengthSquared() < 1e-3) side = dir.clone();
                        if (movable(e)) ep.setVelocity(side.normalize().multiply(1.2).add(dir.clone().multiply(0.6)).setY(0.75));
                        Fx.sound(ep.getLocation(), Sound.ENTITY_IRON_GOLEM_ATTACK, 1.6f, 0.8f);
                    }
                    for (GamePlayer m : alliesNear(gp, p.getLocation(), 6)) {
                        if (m == gp || !buffed.add(m.id)) continue;
                        Player mp = m.player();
                        if (mp != null) mp.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 60, 1, false, true, true));
                    }
                }, () -> lane.d.remove());
                return true;
            }
        });

        // ================================================================ XV 悪魔

        r.add(new Skill(plugin, "chain_arrow", "鎖矢", 12, Skill.Kind.ARROW, Material.IRON_CHAIN,
                "当てた敵を自分の前まで引き寄せる。外すと1秒以上弓を引けない") {
            @Override
            public void onImpact(GamePlayer gp, Impact imp) {
                Player sp = gp.player();
                if (sp == null) return;
                if (imp.hitPlayer() == null) {
                    gp.lockUntil = Math.max(gp.lockUntil, now() + 25);
                    plugin.glyphHud().notice(sp, Component.text("鎖矢を外した", NamedTextColor.GRAY));
                    Fx.sound(sp, Sound.BLOCK_CHAIN_FALL, 1f, 0.6f);
                    return;
                }
                GamePlayer v = imp.hitPlayer();
                Player vp = v.player();
                if (vp == null) return;
                Fx.sound(vp.getLocation(), Sound.BLOCK_CHAIN_PLACE, 2f, 0.6f);
                Vfx.Piece chain = vfx().beam(sp.getLocation().add(0, 1.1, 0), vp.getLocation().add(0, 1.1, 0), Vfx.chain(Axis.Z), 0.45f, 12, null, null);
                vfx().onTick(chain, q -> vfx().aim(q, sp.getLocation().add(0, 1.1, 0), vp.getLocation().add(0, 1.1, 0), 0.45f));
                if (!movable(v)) return;
                Location front = sp.getLocation().add(flatLook(sp).multiply(2));
                repeat(1, 8, t -> {
                    Vector d = front.toVector().subtract(vp.getLocation().toVector());
                    if (d.length() < 1.2) return;
                    vp.setVelocity(d.normalize().multiply(Math.min(1.5, 0.4 + d.length() * 0.15)).setY(0.18));
                });
            }
        });

        r.add(new Skill(plugin, "blood_pact", "血の契約", 16, Skill.Kind.INSTANT, Material.REDSTONE,
                "体力を4払い、次の3発が命中で2回復・ダメージ+2") {
            { lockTicks = 0; }

            @Override
            public boolean cast(GamePlayer gp, Player p) {
                if (p.getHealth() <= 5) {
                    plugin.glyphHud().notice(p, Component.text("体力が足りない", NamedTextColor.GRAY));
                    return false;
                }
                p.setHealth(p.getHealth() - 4);
                gp.contractShots = 3;
                Fx.sound(p.getLocation(), Sound.ENTITY_WITHER_SHOOT, 0.8f, 1.6f);
                // 足元に赤い紋が浮き上がる
                var ring = vfx().ring(p.getLocation(), 1.3, bd(Material.RED_CONCRETE), 24, 4, Color.fromRGB(0x8B0000), null);
                for (Vfx.Piece pc : ring) vfx().later(pc, 14, () -> vfx().fade(List.of(pc), 8));
                return true;
            }
        });

        r.add(new Skill(plugin, "hell_pact", "地獄の契約", 0, Skill.Kind.ARROW, Material.CRIMSON_NYLIUM,
                "当てた敵と鎖でつながり、5秒間お互い10ブロック以上離れられない") {
            @Override
            public void onImpact(GamePlayer gp, Impact imp) {
                GamePlayer v = imp.hitPlayer();
                Player sp = gp.player();
                if (v == null || sp == null) return;
                Player vp = v.player();
                if (vp == null) return;
                gp.tetherWith = v.id;
                gp.tetherUntil = now() + 100;
                gp.ultActiveUntil = now() + 100;
                plugin.glyphHud().notice(vp, Component.text("⚠ 悪魔と鎖でつながれた！", NamedTextColor.DARK_RED));
                Fx.sound(vp.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.9f, 1.4f);
                List<Vfx.Piece> links = new ArrayList<>();
                for (int i = 0; i < 2; i++) {
                    links.add(vfx().beam(sp.getLocation().add(0, 1, 0), vp.getLocation().add(0, 1, 0), Vfx.chain(Axis.Z), 0.6f, 102, Color.fromRGB(0xB0102A), null));
                }
                repeat(1, 100, t -> {
                    if (!gp.alive() || !v.alive() || gp.tetherWith == null) { vfx().kill(links); return; }
                    Location a = sp.getLocation().add(0, 1, 0), b = vp.getLocation().add(0, 1, 0);
                    for (Vfx.Piece l : links) vfx().aim(l, a, b, 0.6f);
                    double d = a.distance(b);
                    if (d > 10) {
                        Vector pull = a.toVector().subtract(b.toVector()).normalize();
                        if (movable(v)) vp.setVelocity(pull.clone().multiply(0.6 + (d - 10) * 0.12).setY(0.12));
                        sp.setVelocity(sp.getVelocity().add(pull.clone().multiply(-0.15)));
                        if (t % 10 == 0) Fx.sound(b, Sound.BLOCK_CHAIN_STEP, 1.5f, 0.5f);
                    }
                }, () -> {
                    gp.tetherWith = null;
                    vfx().kill(links);
                });
            }
        });

        // ================================================================ XVI 塔

        r.add(new Skill(plugin, "bounce_flash", "閃光矢", 15, Skill.Kind.ARROW, Material.GLOWSTONE_DUST,
                "壁で1回跳ね返ってから光る。角の向こうに投げ込める") {
            @Override
            public void onImpact(GamePlayer gp, Impact imp) {
                AbstractArrow a = imp.arrow();
                boolean bounced = a.getPersistentDataContainer().has(Keys.ARROW_BOUNCED);
                if (imp.block() != null && imp.face() != null && !bounced && imp.hitPlayer() == null) {
                    Player sp = gp.player();
                    Vector v = a.getVelocity();
                    if (sp != null && v.lengthSquared() > 0.05) {
                        BlockFace f = imp.face();
                        Vector n = new Vector(f.getModX(), f.getModY(), f.getModZ());
                        Vector out = v.clone().subtract(n.clone().multiply(2 * v.dot(n))).multiply(0.75);
                        Location from = imp.location().clone().add(n.clone().multiply(0.35));
                        Arrow next = from.getWorld().spawnArrow(from, out.clone().normalize(), (float) out.length(), 0f);
                        next.setShooter(sp);
                        next.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
                        next.getPersistentDataContainer().set(Keys.ARROW_SKILL, PersistentDataType.STRING, id);
                        next.getPersistentDataContainer().set(Keys.ARROW_BOUNCED, PersistentDataType.BYTE, (byte) 1);
                        next.getPersistentDataContainer().set(Keys.ARROW_FIXED_DAMAGE, PersistentDataType.DOUBLE, 1.0);
                        next.setGlowing(true);
                        Fx.sound(from, Sound.BLOCK_AMETHYST_BLOCK_HIT, 1.5f, 1.6f);
                        return;
                    }
                }
                kits.flash(gp, imp.location().clone().add(0, 0.4, 0));
            }
        });

        r.add(new Skill(plugin, "collapse", "崩落", 13, Skill.Kind.INSTANT, Material.CRACKED_STONE_BRICKS,
                "跳んで地面を叩く。周り4ブロックの敵を打ち上げ、0.6秒弓を引けなくする") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                if (grounded(p)) p.setVelocity(p.getVelocity().setY(0.75));
                gp.lockUntil = Math.max(gp.lockUntil, now() + 40);
                Fx.sound(p.getLocation(), Sound.ENTITY_RAVAGER_STEP, 1.5f, 0.6f);
                boolean[] slammed = {false};
                repeat(1, 40, t -> {
                    if (!gp.alive() || slammed[0]) return;
                    p.setFallDistance(0);
                    if (t == 8) p.setVelocity(new Vector(0, -1.6, 0));
                    if (t > 9 && grounded(p)) {
                        slammed[0] = true;
                        gp.lockUntil = now() + 4;
                        Location c = p.getLocation();
                        vfx().shockwave(c, 4, bd(Material.DEEPSLATE_TILES));
                        Fx.sound(c, Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 0.6f);
                        Fx.sound(c, Sound.BLOCK_DEEPSLATE_BREAK, 2f, 0.5f);
                        for (GamePlayer e : enemiesNear(gp, c, 4.5)) {
                            Player ep = e.player();
                            if (ep == null) continue;
                            game().damage(e, gp, 2, name);
                            if (movable(e)) ep.setVelocity(ep.getVelocity().setY(0.75));
                            e.lockUntil = Math.max(e.lockUntil, now() + 12);
                        }
                    }
                });
                return true;
            }
        });

        r.add(new Skill(plugin, "judgement", "天罰", 0, Skill.Kind.INSTANT, Material.LIGHTNING_ROD,
                "6秒間、フルチャージの矢が当たった場所に雷が落ちる") {
            { lockTicks = 0; }

            @Override
            public boolean cast(GamePlayer gp, Player p) {
                gp.ultActiveUntil = now() + 120;
                Fx.sound(p.getLocation(), Sound.ITEM_TRIDENT_THUNDER, 1.5f, 1.2f);
                // 頭の上の雷雲
                for (int i = 0; i < 5; i++) {
                    float s = 0.6f + (float) Math.random() * 0.5f;
                    Vector3f off = new Vector3f((float) (Math.random() - 0.5) * 1.4f, 2.6f + (float) Math.random() * 0.3f, (float) (Math.random() - 0.5) * 1.4f);
                    Vfx.Piece c = vfx().box(p.getLocation(), bd(Material.GRAY_CONCRETE_POWDER),
                            Vfx.centered(new Vector3f(s, s * 0.5f, s), new Quaternionf(), off), 120, null, null);
                    c.d.setTeleportDuration(2);
                    vfx().onTick(c, q -> {
                        if (!gp.alive()) { q.d.remove(); return; }
                        if (q.age() % 2 == 0) {
                            Location l = p.getLocation();
                            l.setYaw(0);
                            l.setPitch(0);
                            q.d.teleport(l);
                        }
                        if (q.age() % 25 == 0) Fx.burst(p.getLocation().add(0, 2.5, 0), Particle.ELECTRIC_SPARK, 6, 0.6, 0.05);
                    });
                }
                return true;
            }
        });
    }
}

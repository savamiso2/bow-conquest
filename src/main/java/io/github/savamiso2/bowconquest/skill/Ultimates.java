package io.github.savamiso2.bowconquest.skill;

import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.gadget.Gadget;
import io.github.savamiso2.bowconquest.game.CapturePoint;
import io.github.savamiso2.bowconquest.game.GamePlayer;
import io.github.savamiso2.bowconquest.util.Fx;
import io.github.savamiso2.bowconquest.util.Keys;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * ウルト（F）。大ダメージはここだけ。どれも予告があり、読めば避けられる。
 */
public final class Ultimates {
    private final BowConquestPlugin plugin;
    private static final Color WARN = Color.fromRGB(0xFF5A3C);

    Ultimates(SkillRegistry r, BowConquestPlugin plugin) {
        this.plugin = plugin;

        // VII 戦車
        r.add(new Skill(plugin, "all_out_charge", "一斉突撃", 0, Skill.Kind.INSTANT, Material.GOLDEN_HORSE_ARMOR, "チームの復活待ちを全員ゼロにし、5秒足が速くなる") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                Fx.sound(p.getLocation(), Sound.EVENT_RAID_HORN, 3f, 1.1f);
                for (GamePlayer m : game().team(gp.team)) game().respawnNow(m);
                later(2, () -> {
                    for (GamePlayer m : game().team(gp.team)) {
                        Player mp = m.player();
                        if (mp != null && m.alive()) mp.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 100, 1, false, true, true));
                    }
                });
                return true;
            }
        });

        // XV 悪魔
        r.add(new Skill(plugin, "blast_arrow", "爆裂矢", 0, Skill.Kind.ARROW, Material.TNT, "着弾で爆発し、範囲ダメージとノックバック。ブロックは壊れない") {
            @Override
            public void onImpact(GamePlayer gp, Impact imp) {
                Location c = imp.location();
                Fx.burst(c, Particle.EXPLOSION_EMITTER, 1, 0, 0);
                Fx.sound(c, Sound.ENTITY_GENERIC_EXPLODE, 2.5f, 0.9f);
                for (GamePlayer e : enemiesNear(gp, c, 5)) {
                    Player ep = e.player();
                    if (ep == null) continue;
                    double d = ep.getLocation().add(0, 0.9, 0).distance(c);
                    double dmg = Math.max(3, 11 * (1 - d / 6));
                    Vector k = ep.getLocation().toVector().subtract(c.toVector()).setY(0);
                    k = k.lengthSquared() < 1e-3 ? new Vector(0, 0.6, 0) : k.normalize().multiply(1.1).setY(0.6);
                    game().damage(e, gp, dmg, name, k);
                }
            }
        });

        // XVI 塔
        r.add(new Skill(plugin, "thunder_arrow", "雷の矢", 0, Skill.Kind.ARROW, Material.LIGHTNING_ROD, "着弾点に1.5秒後に雷を落とす") {
            @Override
            public void onImpact(GamePlayer gp, Impact imp) {
                Location c = dropToGround(imp.location().clone().add(0, 0.5, 0));
                Fx.sound(c, Sound.BLOCK_BEACON_POWER_SELECT, 2.5f, 1.8f);
                repeat(2, 30, t -> {
                    Fx.ring(c, 3, WARN, 36);
                    Fx.burst(c.clone().add(0, 0.2, 0), Particle.ELECTRIC_SPARK, 8, 1.2, 0.05);
                }, () -> {
                    c.getWorld().strikeLightningEffect(c);
                    for (GamePlayer e : enemiesNear(gp, c.clone().add(0, 1, 0), 3.2)) game().damage(e, gp, 12, name);
                });
            }
        });

        // IX 隠者
        r.add(new Skill(plugin, "sniper_stance", "狙撃の構え", 0, Skill.Kind.INSTANT, Material.SPYGLASS, "8秒間、ズームしてフルチャージの威力が1.5倍。動きは遅くなる") {
            {
                lockTicks = 0;
            }

            @Override
            public boolean cast(GamePlayer gp, Player p) {
                gp.sniperUntil = now() + 160;
                p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 160, 2, false, false, true));
                Fx.sound(p.getLocation(), Sound.ITEM_SPYGLASS_USE, 2f, 0.6f);
                repeat(4, 160, t -> { if (gp.alive()) Fx.dust(p.getEyeLocation().add(p.getEyeLocation().getDirection()), Color.fromRGB(0x9B6BF2), 0.8f, 1, 0); });
                return true;
            }
        });

        // I 魔術師
        r.add(new Skill(plugin, "triple_light", "光の三矢", 0, Skill.Kind.INSTANT, Material.END_ROD, "10秒間、壁を貫く光の矢を3発撃てる。1発12ダメージ") {
            {
                lockTicks = 0;
            }

            @Override
            public boolean cast(GamePlayer gp, Player p) {
                gp.lightShots = 3;
                gp.lightUntil = now() + 200;
                Fx.sound(p.getLocation(), Sound.BLOCK_BEACON_AMBIENT, 3f, 1.6f);
                repeat(5, 200, t -> {
                    if (gp.lightShots > 0 && gp.alive()) Fx.burst(p.getLocation().add(0, 1.2, 0), Particle.END_ROD, 2, 0.4, 0.01);
                });
                return true;
            }
        });

        // XVII 星
        r.add(new Skill(plugin, "arrow_rain", "矢の雨", 0, Skill.Kind.ARROW, Material.ARROW, "撃った矢の着弾点に予告の円を出し、2秒後に3秒間矢が降る") {
            @Override
            public void onImpact(GamePlayer gp, Impact imp) {
                Location c = dropToGround(imp.location().clone().add(0, 0.5, 0));
                Player shooter = gp.player();
                Fx.sound(c, Sound.ENTITY_ELDER_GUARDIAN_CURSE, 1.5f, 1.6f);
                repeat(4, 40, t -> Fx.ring(c, 5, WARN, 48), () -> {
                    Fx.sound(c, Sound.ITEM_CROSSBOW_SHOOT, 3f, 0.6f);
                    repeat(2, 60, t -> {
                        if (shooter == null || !shooter.isOnline()) return;
                        for (int i = 0; i < 3; i++) {
                            double a = Math.random() * Math.PI * 2, rr = Math.sqrt(Math.random()) * 5;
                            Location from = c.clone().add(Math.cos(a) * rr, 16, Math.sin(a) * rr);
                            Arrow ar = c.getWorld().spawnArrow(from, new Vector(0, -1, 0), 2.2f, 0f);
                            ar.setShooter(shooter);
                            ar.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
                            ar.getPersistentDataContainer().set(Keys.ARROW_FIXED_DAMAGE, PersistentDataType.DOUBLE, 3.0);
                        }
                    });
                });
            }
        });

        // II 女教皇
        r.add(new Skill(plugin, "hawk_eye", "鷹の目", 0, Skill.Kind.INSTANT, Material.ENDER_EYE, "敵全員の位置を一瞬だけ味方全員に見せる") {
            {
                lockTicks = 0;
            }

            @Override
            public boolean cast(GamePlayer gp, Player p) {
                Fx.sound(p.getLocation(), Sound.ENTITY_ENDER_EYE_DEATH, 2f, 0.6f);
                for (GamePlayer e : game().team(gp.team.other())) if (e.alive()) game().reveal(e, 30, name);
                return true;
            }
        });

        // XVIII 月
        r.add(new Skill(plugin, "clairvoyance", "千里眼", 0, Skill.Kind.INSTANT, Material.SPIDER_EYE, "10秒間、味方全員に敵の輪郭が見える") {
            {
                lockTicks = 0;
            }

            @Override
            public boolean cast(GamePlayer gp, Player p) {
                Fx.sound(p.getLocation(), Sound.AMBIENT_CAVE, 2f, 1.4f);
                for (GamePlayer e : game().team(gp.team.other())) if (e.alive()) game().reveal(e, 200, name);
                return true;
            }
        });

        // 0 愚者
        r.add(new Skill(plugin, "tailwind", "追い風", 0, Skill.Kind.INSTANT, Material.WIND_CHARGE, "10秒間、味方全員の矢が速く真っ直ぐ飛ぶ。狙う必要はそのまま") {
            {
                lockTicks = 0;
            }

            @Override
            public boolean cast(GamePlayer gp, Player p) {
                game().setTailwind(gp.team, 200);
                Fx.sound(p.getLocation(), Sound.ENTITY_BREEZE_IDLE_AIR, 3f, 0.8f);
                game().alertTeam(gp.team, Component.text("追い風！ 10秒間、矢が真っ直ぐ飛ぶ", NamedTextColor.AQUA), p.getLocation());
                repeat(4, 200, t -> {
                    for (GamePlayer m : game().team(gp.team)) {
                        Player mp = m.player();
                        if (mp != null && m.alive()) Fx.burst(mp.getLocation().add(0, 1, 0), Particle.SMALL_GUST, 1, 0.3, 0);
                    }
                });
                return true;
            }
        });

        // IV 皇帝
        r.add(new Skill(plugin, "iron_fortress", "鉄壁の陣", 0, Skill.Kind.INSTANT, Material.IRON_BLOCK, "自分の周りに盾壁を円形に並べる（6秒）。上からは撃てる") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                Block center = p.getLocation().getBlock();
                List<Block> cells = new ArrayList<>();
                Set<Block> seen = new HashSet<>();
                for (int i = 0; i < 40; i++) {
                    double a = Math.PI * 2 * i / 40;
                    Block col = center.getRelative((int) Math.round(Math.cos(a) * 4), 0, (int) Math.round(Math.sin(a) * 4));
                    for (int k = 0; k < 3 && col.getRelative(BlockFace.DOWN).getType().isAir(); k++) col = col.getRelative(BlockFace.DOWN);
                    for (int k = 0; k < 2 && col.getType().isSolid(); k++) col = col.getRelative(BlockFace.UP);
                    if (!seen.add(col)) continue;
                    cells.add(col);
                    cells.add(col.getRelative(BlockFace.UP));
                }
                plugin.tempBlocks().place(cells, plugin.settings().block("temp-wall", Material.POLISHED_TUFF), 120, 0, gp.team);
                Fx.sound(p.getLocation(), Sound.BLOCK_ANVIL_LAND, 2f, 0.7f);
                return true;
            }
        });

        // XII 吊るされた男
        r.add(new Skill(plugin, "frost_field", "氷結領域", 0, Skill.Kind.INSTANT, Material.BLUE_ICE, "予告の後、半径8の地面が凍り、中の敵は5秒遅くなる") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                Location c = targetGround(p, 40);
                Color ice = Color.fromRGB(0xBFEFFF);
                Fx.sound(c, Sound.BLOCK_POWDER_SNOW_STEP, 3f, 0.5f);
                repeat(4, 20, t -> Fx.ring(c, 8, WARN, 60), () -> {
                    Fx.sound(c, Sound.BLOCK_GLASS_BREAK, 3f, 0.6f);
                    repeat(5, 100, t -> {
                        Fx.ring(c, 8, ice, 50);
                        c.getWorld().spawnParticle(Particle.SNOWFLAKE, c.clone().add(0, 0.5, 0), 30, 5, 0.3, 5, 0.01, null, true);
                        for (GamePlayer e : enemiesNear(gp, c, 8)) {
                            Player ep = e.player();
                            if (ep != null) {
                                ep.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 15, 2, false, false, true));
                                plugin.postFx().pulse(ep, io.github.savamiso2.bowconquest.hud.PostFx.FROST, 15);
                            }
                        }
                    });
                });
                return true;
            }
        });

        // XI 正義
        r.add(new Skill(plugin, "lockdown", "拠点封鎖", 0, Skill.Kind.INSTANT, Material.BEACON, "拠点を6秒ドームで覆い、敵は入れず占領も止まる") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                CapturePoint cp = game().nearestPoint(p.getLocation(), plugin.settings().captureRadius + 8);
                if (cp == null) {
                    p.sendActionBar(Component.text("拠点の近くで使う", NamedTextColor.GRAY));
                    return false;
                }
                cp.lockdownUntil = now() + 120;
                cp.lockdownTeam = gp.team;
                Fx.sound(cp.center, Sound.BLOCK_BEACON_ACTIVATE, 3f, 0.6f);
                double r0 = cp.radius + 0.5;
                repeat(1, 120, t -> {
                    if (t % 4 == 0) {
                        for (int i = 0; i < 24; i++) {
                            double th = Math.random() * Math.PI * 2, ph = Math.random() * Math.PI / 2;
                            Location l = cp.center.clone().add(Math.cos(th) * Math.cos(ph) * r0, Math.sin(ph) * r0, Math.sin(th) * Math.cos(ph) * r0);
                            Fx.dust(l, gp.team.color, 1.3f, 1, 0);
                        }
                    }
                    for (GamePlayer e : game().aliveNear(cp.center, r0 + 1, gp.team.other())) {
                        Player ep = e.player();
                        if (ep == null) continue;
                        Vector out = ep.getLocation().toVector().subtract(cp.center.toVector()).setY(0);
                        if (out.lengthSquared() < 1e-3) out = new Vector(1, 0, 0);
                        ep.setVelocity(out.normalize().multiply(0.6).setY(0.2));
                    }
                });
                return true;
            }
        });

        // XIV 節制
        r.add(new Skill(plugin, "full_resupply", "全軍補給", 0, Skill.Kind.INSTANT, Material.CHEST, "味方全員の矢が満タンになり、体力が8回復する") {
            {
                lockTicks = 0;
            }

            @Override
            public boolean cast(GamePlayer gp, Player p) {
                for (GamePlayer m : game().team(gp.team)) {
                    Player mp = m.player();
                    if (mp == null || !m.alive()) continue;
                    game().fillArrows(mp);
                    game().heal(m, 8);
                    Fx.burst(mp.getLocation().add(0, 1, 0), Particle.HEART, 4, 0.4, 0);
                    Fx.sound(mp, Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.3f);
                }
                return true;
            }
        });

        // XIX 太陽
        r.add(new Skill(plugin, "war_banner", "進軍旗", 0, Skill.Kind.INSTANT, Material.YELLOW_BANNER, "旗を立て、10秒間周りの味方の占領速度が2倍、足も少し速くなる。矢で壊せる") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                if (!grounded(p)) return false;
                Location at = p.getLocation().getBlock().getLocation().add(0.5, 0, 0.5);
                Gadget g = plugin.gadgets().spawn(id, gp, at, Material.GOLD_BLOCK.createBlockData(), new Vector(0.4, 2.6, 0.4), 4, 200);
                Fx.sound(at, Sound.ITEM_GOAT_HORN_SOUND_2, 3f, 1f);
                g.onTick = gg -> {
                    if (gg.age % 10 != 0) return;
                    Fx.ring(gg.location, 8, Color.fromRGB(0xF5C542), 50);
                    for (GamePlayer m : alliesNear(gp, gg.location, 8)) {
                        Player mp = m.player();
                        if (mp != null) mp.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 15, 0, false, false, true));
                    }
                };
                return true;
            }
        });

        // X 運命の輪
        r.add(new Skill(plugin, "maelstrom", "大渦", 0, Skill.Kind.INSTANT, Material.HEART_OF_THE_SEA, "予告の後、拠点の中心（なければ狙った所）に3秒間敵を吸い寄せる渦を作る") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                CapturePoint cp = game().nearestPoint(p.getLocation(), plugin.settings().captureRadius + 10);
                Location c = cp != null ? cp.center.clone().add(0, 0.5, 0) : targetGround(p, 30).add(0, 0.5, 0);
                Fx.sound(c, Sound.BLOCK_CONDUIT_ACTIVATE, 3f, 0.6f);
                repeat(4, 20, t -> Fx.ring(c, 7, WARN, 50), () -> repeat(1, 60, t -> {
                    double a = t * 0.4;
                    for (int i = 0; i < 3; i++) {
                        double aa = a + i * Math.PI * 2 / 3;
                        for (double rr = 1; rr < 7; rr += 1.5) {
                            Fx.burst(c.clone().add(Math.cos(aa + rr * 0.3) * rr, 0.2, Math.sin(aa + rr * 0.3) * rr), Particle.BUBBLE_POP, 1, 0, 0);
                        }
                    }
                    for (GamePlayer e : enemiesNear(gp, c, 7.5)) SkillUtil.pull(e, c, 0.5);
                }));
                return true;
            }
        });
    }

    /** 光の三矢の1発。壁を抜けて最初に当たった敵に入る。 */
    public void fireLight(GamePlayer gp, Player p, float force) {
        gp.lightShots--;
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        double dmg = force >= plugin.settings().fullCharge ? 12 : 6;
        Fx.sound(eye, Sound.ENTITY_GUARDIAN_ATTACK, 2.5f, 1.8f);
        Location at = eye.clone();
        Set<GamePlayer> enemies = new HashSet<>(plugin.game().team(gp.team.other()));
        for (double t = 0; t < 70; t += 0.5) {
            at.add(dir.clone().multiply(0.5));
            if (((int) (t * 2)) % 2 == 0) at.getWorld().spawnParticle(Particle.END_ROD, at, 1, 0, 0, 0, 0, null, true);
            for (GamePlayer e : enemies) {
                Player ep = e.player();
                if (ep == null || !e.alive() || ep.getWorld() != at.getWorld()) continue;
                if (ep.getBoundingBox().expand(0.25).contains(at.toVector())) {
                    plugin.game().damage(e, gp, dmg, "光の三矢");
                    Fx.sound(p, Sound.ENTITY_ARROW_HIT_PLAYER, 1f, 1.2f);
                    Fx.burst(at, Particle.FLASH, 1, 0, 0);
                    return;
                }
            }
        }
        if (gp.lightShots <= 0) p.sendActionBar(Component.text("光の三矢を撃ち切った", NamedTextColor.GRAY));
    }

}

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
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

/** 支援・拠点。チームで動く理由になる。 */
final class SupportSkills {
    private SupportSkills() {}

    private static final Color HEAL = Color.fromRGB(0x46C46E);

    static void register(SkillRegistry r, BowConquestPlugin plugin) {
        r.add(new Skill(plugin, "supply_box", "補給箱", 22, Skill.Kind.INSTANT, Material.BARREL, "置くと近くの味方の矢が1秒に1本補充される。15秒で消える") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                if (!grounded(p)) return false;
                plugin.gadgets().limit(gp.id, id, 1);
                Location at = p.getLocation().getBlock().getLocation().add(0.5, 0, 0.5);
                Gadget g = plugin.gadgets().spawn(id, gp, at, Material.BARREL.createBlockData(), new Vector(0.8, 0.8, 0.8), 3, 15 * 20);
                Fx.cast(at, HEAL, Sound.BLOCK_BARREL_OPEN);
                g.onTick = gg -> {
                    if (gg.age % 20 != 0) return;
                    Fx.ring(gg.location, 4, HEAL, 24);
                    for (GamePlayer ally : alliesNear(gp, gg.location, 4)) {
                        Player ap = ally.player();
                        if (ap == null || game().arrows(ap) >= plugin.settings().maxArrows) continue;
                        game().giveArrows(ap, 1);
                        Fx.sound(ap, Sound.ENTITY_ITEM_PICKUP, 0.5f, 1.4f);
                    }
                };
                return true;
            }
        });

        Skill aid = new Skill(plugin, "first_aid", "応急手当", 16, Skill.Kind.INSTANT, Material.GOLDEN_APPLE, "2秒かけて自分か見ている味方を6回復。その間は弓を引けない") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                GamePlayer target = gp;
                RayTraceResult hit = p.getWorld().rayTraceEntities(p.getEyeLocation(), p.getEyeLocation().getDirection(), 6, 0.4,
                        e -> e instanceof Player o && o != p);
                if (hit != null && hit.getHitEntity() instanceof Player o) {
                    GamePlayer og = game().get(o);
                    if (og != null && og.team == gp.team && og.alive()) target = og;
                }
                GamePlayer t = target;
                Fx.cast(p.getLocation(), HEAL, Sound.ITEM_BOTTLE_FILL);
                repeat(5, 40, k -> {
                    Player tp = t.player();
                    if (tp != null && t.alive()) Fx.burst(tp.getLocation().add(0, 1, 0), Particle.HAPPY_VILLAGER, 3, 0.4, 0);
                }, () -> {
                    if (!gp.alive() || !t.alive()) return;
                    game().heal(t, 6);
                    Player tp = t.player();
                    if (tp != null) {
                        Fx.burst(tp.getLocation().add(0, 1, 0), Particle.HEART, 4, 0.4, 0);
                        Fx.sound(tp.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.6f);
                    }
                });
                return true;
            }
        };
        aid.lockTicks = 40;
        r.add(aid);

        r.add(new Skill(plugin, "forward_flag", "前線の旗", 30, Skill.Kind.INSTANT, Material.WHITE_BANNER, "置くとチームの復活地点になる。1回だけ、矢4本で壊れる") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                if (!grounded(p)) return false;
                Gadget old = plugin.gadgets().flagOf(gp.team);
                if (old != null) plugin.gadgets().remove(old, false);
                Location at = p.getLocation().getBlock().getLocation().add(0.5, 0, 0.5);
                Material banner = gp.team == io.github.savamiso2.bowconquest.game.Team.RED ? Material.RED_WOOL : Material.BLUE_WOOL;
                Gadget g = plugin.gadgets().spawn(id, gp, at, banner.createBlockData(), new Vector(0.35, 2.2, 0.35), 4, 0);
                Fx.cast(at, gp.team.color, Sound.BLOCK_WOOL_PLACE);
                game().alertTeam(gp.team, Component.text("前線の旗が立った（復活地点に選べる）", NamedTextColor.GREEN), at);
                g.onBroken = () -> game().alertTeam(gp.team, Component.text("前線の旗が壊された", NamedTextColor.RED), at);
                g.onTick = gg -> { if (gg.age % 20 == 0) Fx.dust(gg.location.clone().add(0, 2.4, 0), gp.team.color, 1.5f, 4, 0.2); };
                return true;
            }
        });

        r.add(new Skill(plugin, "rally", "占領の号令", 14, Skill.Kind.INSTANT, Material.GOAT_HORN, "自分がいる拠点の占領速度を1人分足す（5秒）") {
            {
                lockTicks = 0;
            }

            @Override
            public boolean cast(GamePlayer gp, Player p) {
                CapturePoint cp = game().pointAt(p.getLocation());
                if (cp == null) {
                    p.sendActionBar(Component.text("拠点の中で使う", NamedTextColor.GRAY));
                    return false;
                }
                gp.rallyUntil = now() + 100;
                Fx.sound(p.getLocation(), Sound.ITEM_GOAT_HORN_SOUND_0, 2f, 1.2f);
                repeat(10, 100, t -> { if (gp.alive()) Fx.ring(p.getLocation(), 1.2, gp.team.color, 16); });
                return true;
            }
        });

        r.add(new Skill(plugin, "guard_ring", "守りの輪", 18, Skill.Kind.INSTANT, Material.TOTEM_OF_UNDYING, "拠点の中（なければ周り6ブロック）の味方の被ダメを3秒2割減らす") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                CapturePoint cp = game().pointAt(p.getLocation());
                Location center = cp != null ? cp.center : p.getLocation();
                double radius = cp != null ? cp.radius + 0.5 : 6;
                for (GamePlayer ally : alliesNear(gp, center, radius + 1)) {
                    ally.damageReduction = 0.2;
                    ally.damageReductionUntil = now() + 60;
                }
                Fx.cast(p.getLocation(), gp.team.color, Sound.ITEM_SHIELD_BLOCK);
                repeat(5, 60, t -> Fx.ring(center, radius, gp.team.color, 40));
                return true;
            }
        });

        r.add(new Skill(plugin, "decoy", "囮人形", 15, Skill.Kind.INSTANT, Material.ARMOR_STAND, "自分そっくりの人形を立てる。矢が当たると消える") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                Location at = p.getLocation().add(flatLook(p).multiply(1.5));
                at = dropToGround(at.add(0, 1, 0));
                at.setYaw(p.getLocation().getYaw());
                Entity doll = p.getWorld().spawn(at, Mannequin.class, m -> {
                    m.setProfile(io.papermc.paper.datacomponent.item.ResolvableProfile.resolvableProfile(p.getPlayerProfile()));
                    m.setDescription(null);
                    m.setImmovable(true);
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
                    Player bp = by.player();
                    if (bp != null) bp.sendActionBar(Component.text("囮だった！", NamedTextColor.LIGHT_PURPLE));
                });
                Fx.sound(p.getLocation(), Sound.ENTITY_ILLUSIONER_PREPARE_MIRROR, 1f, 1.2f);
                later(200, () -> {
                    if (plugin.gadgets().hitHandlers.remove(doll.getUniqueId()) != null) {
                        Fx.burst(doll.getLocation().add(0, 1, 0), Particle.POOF, 10, 0.3, 0.05);
                        doll.remove();
                    }
                });
                return true;
            }
        });
    }
}

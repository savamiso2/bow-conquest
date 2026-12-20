package io.github.savamiso2.bowconquest.combat;

import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.Settings;
import io.github.savamiso2.bowconquest.game.GameManager;
import io.github.savamiso2.bowconquest.game.GamePlayer;
import io.github.savamiso2.bowconquest.skill.Skill;
import io.github.savamiso2.bowconquest.util.Fx;
import io.github.savamiso2.bowconquest.util.Keys;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerPickupArrowEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

/**
 * 弓の撃ち合い。ダメージはバニラ計算を使わず、チャージ量と当たった高さで固定値を入れる。
 */
public final class CombatListener implements Listener {
    private final BowConquestPlugin plugin;

    public CombatListener(BowConquestPlugin plugin) {
        this.plugin = plugin;
    }

    private GameManager game() {
        return plugin.game();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        GamePlayer gp = game().get(p);
        if (gp == null || !game().inMatch()) return;
        if (!game().running() || !gp.alive() || gp.lockUntil > game().tick()) {
            e.setCancelled(true);
            return;
        }
        if (!(e.getProjectile() instanceof AbstractArrow arrow)) return;
        plugin.skillService().onShoot(gp, p, arrow, e.getForce());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onHit(ProjectileHitEvent e) {
        if (!(e.getEntity() instanceof AbstractArrow arrow)) {
            // 投げて設置するスキル（雪玉の見た目を変えたもの）
            if (plugin.kits().landed(e.getEntity(), e.getHitBlock(), e.getHitBlockFace())) {
                e.setCancelled(true);
                e.getEntity().remove();
            }
            return;
        }
        if (!(arrow.getShooter() instanceof Player shooter)) return;
        GamePlayer sp = game().get(shooter);
        if (sp == null || !game().running()) return;
        if (e.getHitBlock() != null && plugin.tempBlocks().hit(e.getHitBlock(), sp.team)) {
            // 一時ブロックに刺さった矢は残さない
            plugin.skillTicker().later(1, arrow::remove);
        }
        Skill s = plugin.skillService().skillOf(arrow);
        Entity hitEntity = e.getHitEntity();
        GamePlayer victim = hitEntity instanceof Player hp ? game().get(hp) : null;
        if (victim != null && victim.team == sp.team) {
            e.setCancelled(true);
            if (s != null && victim != sp && s.onAllyHit(sp, victim, arrow)) {
                arrow.getPersistentDataContainer().remove(Keys.ARROW_SKILL);
                arrow.remove();
            }
            return;
        }
        Location impactAt = hitEntity != null ? hitEntity.getLocation().add(0, 1, 0) : arrow.getLocation();
        plugin.passives().onArrowImpact(sp, arrow, impactAt);
        if (s != null) {
            Location at = e.getHitBlock() != null && e.getHitBlockFace() != null
                    ? arrow.getLocation()
                    : hitEntity != null ? hitEntity.getLocation().add(0, 1, 0) : arrow.getLocation();
            s.onImpact(sp, new Skill.Impact(arrow, at, e.getHitBlock(), e.getHitBlockFace(), victim));
            arrow.getPersistentDataContainer().remove(Keys.ARROW_SKILL);
            if (s.removeArrowOnImpact() && hitEntity == null) plugin.skillTicker().later(1, arrow::remove);
        }
        if (arrow.getPersistentDataContainer().has(Keys.ARROW_FIXED_DAMAGE) && hitEntity == null) {
            plugin.skillTicker().later(1, arrow::remove);
        }
    }

    /** 試合中のプレイヤーへのダメージは全部ここで受けて、GameManager#damage に回す。 */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        Entity victimEntity = e.getEntity();
        // 囮人形など
        if (e instanceof EntityDamageByEntityEvent ed && plugin.gadgets().hitHandlers.containsKey(victimEntity.getUniqueId())) {
            e.setCancelled(true);
            GamePlayer by = attackerOf(ed.getDamager());
            if (by != null && by.team != plugin.gadgets().hitHandlerTeams.get(victimEntity.getUniqueId())) {
                plugin.gadgets().hitHandlers.remove(victimEntity.getUniqueId()).accept(by);
                if (ed.getDamager() instanceof AbstractArrow a) a.remove();
            }
            return;
        }
        if (!(victimEntity instanceof Player p)) return;
        GamePlayer victim = game().get(p);
        if (victim == null || !game().inMatch()) return;
        e.setCancelled(true);
        if (!game().running() || !victim.alive()) return;

        if (e instanceof EntityDamageByEntityEvent ed) {
            if (ed.getDamager() instanceof AbstractArrow arrow) {
                arrowHit(victim, p, arrow);
            }
            // 素手・アイテムでの殴りはダメージ0（左クリックはスキル1に使う）
            return;
        }
        switch (e.getCause()) {
            case FALL -> game().damage(victim, null, e.getDamage(), "落下");
            case VOID, KILL -> game().kill(victim, null, "奈落に落ちた");
            default -> {}
        }
    }

    private GamePlayer attackerOf(Entity damager) {
        if (damager instanceof AbstractArrow a && a.getShooter() instanceof Player sp) return game().get(sp);
        if (damager instanceof Player pl) return game().get(pl);
        return null;
    }

    private void arrowHit(GamePlayer victim, Player p, AbstractArrow arrow) {
        if (!(arrow.getShooter() instanceof Player shooter)) return;
        GamePlayer attacker = game().get(shooter);
        if (attacker == null || attacker.team == victim.team) return;
        Settings c = plugin.settings();
        PersistentDataContainer pdc = arrow.getPersistentDataContainer();
        double dmg;
        boolean head = false;
        Double fixed = pdc.get(Keys.ARROW_FIXED_DAMAGE, PersistentDataType.DOUBLE);
        if (fixed != null) {
            dmg = fixed;
        } else {
            float force = pdc.getOrDefault(Keys.ARROW_FORCE, PersistentDataType.FLOAT, 1f);
            if (force >= c.fullCharge) {
                double eye = p.getEyeLocation().getY();
                head = arrow.getLocation().getY() >= eye - c.headBand;
                dmg = head ? c.dmgFullHead : c.dmgFullBody;
                if (pdc.has(Keys.ARROW_SNIPER)) dmg *= 1.5;
            } else if (force >= c.halfCharge) {
                dmg = c.dmgHalf;
            } else {
                dmg = c.dmgWeak;
            }
        }
        Vector dir = arrow.getVelocity().setY(0);
        Vector knock = dir.lengthSquared() > 1e-4 ? dir.normalize().multiply(c.hitKnockback).setY(0.15) : null;
        dmg = plugin.passives().arrowDamage(attacker, victim, arrow, dmg);
        boolean landed = game().damage(victim, attacker, dmg, head ? "ヘッドショット" : "弓", knock);
        if (landed) {
            plugin.passives().afterArrowHit(attacker, victim, arrow);
            attacker.trackTarget = victim.id;
            attacker.trackUntil = game().tick() + 400;
            if (head) {
                Fx.sound(shooter, Sound.BLOCK_NOTE_BLOCK_BELL, 1f, 2f);
                Fx.sound(shooter, Sound.ENTITY_ARROW_HIT_PLAYER, 1f, 0.6f);
                plugin.glyphHud().notice(shooter, Component.text("ヘッドショット！ " + (int) dmg, NamedTextColor.GOLD));
                Fx.sound(p, Sound.ENTITY_ITEM_BREAK, 0.8f, 1.6f);
            } else {
                Fx.sound(shooter, Sound.ENTITY_ARROW_HIT_PLAYER, 1f, 1.2f);
            }
        }
        if (pdc.has(Keys.ARROW_SKILL)) return; // 貫通矢などは onImpact 側で処理済み
        arrow.remove();
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(PlayerPickupArrowEvent e) {
        GamePlayer gp = game().get(e.getPlayer());
        if (gp == null || !game().inMatch()) return;
        AbstractArrow a = e.getArrow();
        boolean own = a.getShooter() instanceof Player s && s.getUniqueId().equals(e.getPlayer().getUniqueId());
        if (!own || !(a instanceof Arrow) || a.getPersistentDataContainer().has(Keys.ARROW_SKILL)
                || a.getPersistentDataContainer().has(Keys.ARROW_FIXED_DAMAGE)
                || game().arrows(e.getPlayer()) >= plugin.settings().maxArrows) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onFood(FoodLevelChangeEvent e) {
        if (e.getEntity() instanceof Player p && game().get(p) != null && game().inMatch()) {
            e.setCancelled(true);
            p.setFoodLevel(20);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onRegen(EntityRegainHealthEvent e) {
        if (!(e.getEntity() instanceof Player p) || game().get(p) == null || !game().inMatch()) return;
        if (e.getRegainReason() == EntityRegainHealthEvent.RegainReason.SATIATED
                || e.getRegainReason() == EntityRegainHealthEvent.RegainReason.REGEN
                || e.getRegainReason() == EntityRegainHealthEvent.RegainReason.EATING) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(PlayerDeathEvent e) {
        GamePlayer gp = game().get(e.getPlayer());
        if (gp == null || !game().inMatch()) return;
        // 通常はここに来ない（ダメージは全部止めている）。/kill などの保険。
        e.setCancelled(true);
        game().kill(gp, null, "力尽きた");
    }
}

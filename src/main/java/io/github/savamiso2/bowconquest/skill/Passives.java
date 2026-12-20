package io.github.savamiso2.bowconquest.skill;

import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.arcana.Arcana;
import io.github.savamiso2.bowconquest.game.CapturePoint;
import io.github.savamiso2.bowconquest.game.GameManager;
import io.github.savamiso2.bowconquest.game.GamePlayer;
import io.github.savamiso2.bowconquest.util.Fx;
import io.github.savamiso2.bowconquest.util.Keys;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

/**
 * キャラごとの特性（パッシブ）と、スキルがまたがって効く処理（印、燃焼、チャージ回復など）。
 * ダメージの補正はすべてここを通すので、数値の調整はこのファイルだけ見ればよい。
 */
public final class Passives {
    public static final String[] CARD_NAMES = {"遅く", "光る", "吹き飛ぶ"};

    private final BowConquestPlugin plugin;

    public Passives(BowConquestPlugin plugin) {
        this.plugin = plugin;
    }

    private GameManager game() {
        return plugin.game();
    }

    private static boolean is(GamePlayer gp, Arcana a) {
        return gp != null && gp.arcana == a;
    }

    // ------------------------------------------------------------------ 毎tick

    public void tickPlayer(GamePlayer gp, Player p, int now) {
        // チャージ式スキルの回復
        if (gp.arcana != null) {
            for (int slot = 0; slot < 2; slot++) {
                Skill s = plugin.skills().get(slot == 0 ? gp.arcana.skill1 : gp.arcana.skill2);
                if (s == null || s.maxCharges <= 1 || gp.charges[slot] < 0) continue;
                if (gp.cooldownUntil[slot] <= now && gp.charges[slot] < s.maxCharges) {
                    gp.charges[slot]++;
                    if (gp.charges[slot] < s.maxCharges) plugin.skillService().startCooldown(gp, slot, s.cooldownTicks);
                    else gp.charges[slot] = -1;
                }
            }
        }
        // 巻き戻し用の履歴（3秒ぶん）
        if (now % 5 == 0) {
            gp.history.addLast(new Object[]{p.getLocation(), p.getHealth()});
            while (gp.history.size() > 13) gp.history.removeFirst();
        }
        if (gp.shieldUntil > 0 && now >= gp.shieldUntil) {
            gp.shield = 0;
            gp.shieldUntil = 0;
        }
        // 燃焼（太陽のウルト）
        if (gp.burnUntil > now && now % 20 == 0) {
            game().damage(gp, game().get(gp.burnBy), 1, "燃焼");
            Fx.burst(p.getLocation().add(0, 1, 0), Particle.FLAME, 6, 0.3, 0.02);
        }
        // 戦車: 2秒走るとフルチャージ
        if (is(gp, Arcana.CHARIOT)) {
            if (p.isSprinting()) {
                if (++gp.runTicks == 40 && !gp.freeFull) {
                    gp.freeFull = true;
                    Fx.sound(p, Sound.ITEM_CROSSBOW_LOADING_END, 0.7f, 1.8f);
                }
            } else gp.runTicks = 0;
        }
        if (gp.freeFullUntil > 0 && now >= gp.freeFullUntil) {
            gp.freeFullUntil = 0;
            if (!is(gp, Arcana.CHARIOT) || gp.runTicks < 40) gp.freeFull = false;
        }
        // 隠者: しゃがみ続けると索敵に映らない
        if (is(gp, Arcana.HERMIT)) {
            if (p.isSneaking()) {
                if (++gp.crouchTicks == 30) {
                    p.removePotionEffect(PotionEffectType.GLOWING);
                    Fx.sound(p, Sound.BLOCK_CANDLE_EXTINGUISH, 0.8f, 0.8f);
                    plugin.glyphHud().notice(p, Component.text("静寂: 索敵に映らない", NamedTextColor.LIGHT_PURPLE));
                }
            } else gp.crouchTicks = 0;
        }
        // 二段ジャンプ（愚者の特性、愚者のウルト）
        boolean dj = is(gp, Arcana.FOOL) || gp.doubleJumpUntil > now;
        if (p.getGameMode() == GameMode.ADVENTURE) {
            if (dj) {
                if (grounded(p)) gp.airJump = true;
                if (gp.airJump && !p.getAllowFlight()) p.setAllowFlight(true);
            } else if (p.getAllowFlight()) {
                p.setAllowFlight(false);
                p.setFlying(false);
            }
        }
        // 月: 最後に当てた敵の足跡が見える
        if (is(gp, Arcana.MOON) && now % 3 == 0 && gp.trackUntil > now) {
            GamePlayer t = game().get(gp.trackTarget);
            Player tp = t == null ? null : t.player();
            if (tp != null && t.alive() && tp.getWorld() == p.getWorld()) {
                Fx.dustTo(p, tp.getLocation().add(0, 0.05, 0), Color.fromRGB(0xFFD84A), 1.2f, 2, 0.15);
            }
        }
    }

    /** 愚者の二段ジャンプ。true なら処理した。 */
    public boolean doubleJump(GamePlayer gp, Player p) {
        int now = game().tick();
        if (!gp.alive() || !(is(gp, Arcana.FOOL) || gp.doubleJumpUntil > now) || !gp.airJump) return false;
        gp.airJump = false;
        p.setFlying(false);
        p.setAllowFlight(false);
        Vector v = p.getVelocity();
        Vector look = p.getLocation().getDirection().setY(0);
        if (look.lengthSquared() > 1e-4) look.normalize().multiply(0.25);
        p.setVelocity(new Vector(v.getX() + look.getX(), 0.62, v.getZ() + look.getZ()));
        p.setFallDistance(0);
        Fx.sound(p.getLocation(), Sound.ENTITY_BREEZE_JUMP, 0.8f, 1.4f);
        Fx.burst(p.getLocation(), Particle.SMALL_GUST, 4, 0.3, 0);
        return true;
    }

    static boolean grounded(Player p) {
        Location l = p.getLocation();
        for (double dx : new double[]{-0.3, 0.3}) for (double dz : new double[]{-0.3, 0.3}) {
            if (l.clone().add(dx, -0.08, dz).getBlock().getType().isSolid()) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ ダメージ

    /** 受けるダメージの補正（どのダメージにも効く）。 */
    public double incoming(GamePlayer victim, GamePlayer attacker, double amount) {
        Player p = victim.player();
        if (p == null) return amount;
        CapturePoint cp = game().pointAt(p.getLocation());
        if (is(victim, Arcana.EMPEROR) && cp != null) amount -= 1;
        if (is(victim, Arcana.JUSTICE) && cp != null) {
            int mine = 0, theirs = 0;
            for (GamePlayer o : game().aliveNear(cp.center, cp.radius + 0.5, null)) {
                if (o.team == victim.team) mine++;
                else theirs++;
            }
            if (theirs > mine) amount -= 1;
        }
        if (is(victim, Arcana.HIGH_PRIESTESS) && attacker != null && attacker != victim) {
            game().reveal(attacker, 40, "予知");
        }
        return Math.max(amount > 0 ? 0.5 : 0, amount);
    }

    /** 矢のダメージの補正（撃った側・印など）。 */
    public double arrowDamage(GamePlayer attacker, GamePlayer victim, AbstractArrow arrow, double dmg) {
        int now = game().tick();
        PersistentDataContainer pdc = arrow.getPersistentDataContainer();
        dmg += pdc.getOrDefault(Keys.ARROW_BONUS, PersistentDataType.DOUBLE, 0.0);
        Player ap = attacker.player(), vp = victim.player();
        if (is(attacker, Arcana.TOWER) && ap != null && vp != null && ap.getLocation().getY() > vp.getLocation().getY() + 2.5) dmg += 1;
        if (is(attacker, Arcana.HANGED_MAN) && victim.rootedUntil > now && attacker.id.equals(victim.rootedBy)) dmg += 1;
        if (victim.moonMarkUntil > now && attacker.id.equals(victim.moonMarkBy)) {
            dmg += 4;
            victim.moonMarkUntil = 0;
            if (vp != null) {
                Fx.sound(vp.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 1.4f, 0.6f);
                Fx.burst(vp.getLocation().add(0, 1.2, 0), Particle.SCULK_SOUL, 10, 0.3, 0.05);
            }
        }
        if (victim.starMarkUntil > now && victim.starMarkTeam == attacker.team) dmg += 2;
        return dmg;
    }

    /** 矢が敵に入った後。 */
    public void afterArrowHit(GamePlayer attacker, GamePlayer victim, AbstractArrow arrow) {
        int now = game().tick();
        Player ap = attacker.player(), vp = victim.player();
        PersistentDataContainer pdc = arrow.getPersistentDataContainer();
        if (is(attacker, Arcana.DEVIL) && vp != null && victim.alive() && vp.getHealth() <= game().maxHealth(vp) / 2) game().heal(attacker, 1);
        if (pdc.has(Keys.ARROW_CONTRACT)) game().heal(attacker, 2);
        if (is(attacker, Arcana.SUN) && ap != null) {
            for (GamePlayer m : game().aliveNear(ap.getLocation(), 6, attacker.team)) {
                game().heal(m, 1);
                Player mp = m.player();
                if (mp != null) Fx.burst(mp.getLocation().add(0, 1.8, 0), Particle.WAX_ON, 3, 0.2, 0);
            }
        }
        if (pdc.has(Keys.ARROW_BURN) && victim.alive()) {
            victim.burnUntil = now + 60;
            victim.burnBy = attacker.id;
        }
        Integer card = pdc.get(Keys.ARROW_CARD, PersistentDataType.INTEGER);
        if (card != null && vp != null && victim.alive()) {
            switch (card) {
                case 0 -> {
                    vp.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 50, 2, false, true, true));
                    plugin.postFx().pulse(vp, io.github.savamiso2.bowconquest.hud.PostFx.FROST, 30);
                }
                case 1 -> game().reveal(victim, 80, "運試しの矢");
                default -> {
                    Vector d = arrow.getVelocity().setY(0);
                    if (d.lengthSquared() < 1e-4) d = new Vector(1, 0, 0);
                    Vector v = d.normalize().multiply(1.9).setY(0.55);
                    plugin.skillTicker().later(1, () -> vp.setVelocity(v));
                }
            }
        }
        if (is(attacker, Arcana.MOON)) {
            attacker.trackTarget = victim.id;
            attacker.trackUntil = now + 120;
        }
    }

    /** 矢がどこかに当たったとき（ブロックでも敵でも）。 */
    public void onArrowImpact(GamePlayer shooter, AbstractArrow arrow, Location at) {
        if (arrow.getPersistentDataContainer().has(Keys.ARROW_THUNDER)) {
            arrow.getPersistentDataContainer().remove(Keys.ARROW_THUNDER);
            plugin.kits().towerStrike(shooter, at);
        }
    }

    // ------------------------------------------------------------------ 射撃

    public void onShoot(GamePlayer gp, Player p, AbstractArrow arrow, float force) {
        int now = game().tick();
        PersistentDataContainer pdc = arrow.getPersistentDataContainer();
        if (gp.freeFull) {
            gp.freeFull = false;
            gp.freeFullUntil = 0;
            gp.runTicks = 0;
            force = 1f;
            pdc.set(Keys.ARROW_FORCE, PersistentDataType.FLOAT, 1f);
            arrow.setVelocity(arrow.getVelocity().normalize().multiply(3.0));
            arrow.setCritical(true);
        }
        double bonus = 0;
        if (gp.contractShots > 0) {
            gp.contractShots--;
            bonus += 2;
            pdc.set(Keys.ARROW_CONTRACT, PersistentDataType.BYTE, (byte) 1);
            plugin.glyphHud().notice(p, Component.text("血の契約 残り" + gp.contractShots, NamedTextColor.DARK_RED));
        }
        if (gp.emperorBonus > 0) {
            bonus += gp.emperorBonus;
            gp.emperorBonus = 0;
            arrow.setCritical(true);
        }
        if (bonus > 0) pdc.set(Keys.ARROW_BONUS, PersistentDataType.DOUBLE, bonus);
        if (gp.freeArrow) {
            gp.freeArrow = false;
            plugin.skillTicker().later(1, () -> game().giveArrows(p, 1));
        }
        if (gp.foolCard >= 0) {
            pdc.set(Keys.ARROW_CARD, PersistentDataType.INTEGER, gp.foolCard);
            Color[] cols = {Color.fromRGB(0x85DEFF), Color.fromRGB(0xFFD84A), Color.fromRGB(0xE2595E)};
            Color col = cols[gp.foolCard];
            gp.foolCard = -1;
            Skill q = plugin.skills().get(gp.arcana.skill2);
            if (q != null) plugin.skillService().startCooldown(gp, 1, q.cooldownTicks);
            plugin.skillTicker().repeat(1, 60, t -> {
                if (arrow.isValid() && !arrow.isInBlock()) Fx.dust(arrow.getLocation(), col, 1.2f, 2, 0.02);
            }, null);
        }
        // 星: 空中なら矢が速い
        if (is(gp, Arcana.STAR) && !grounded(p)) arrow.setVelocity(arrow.getVelocity().multiply(1.15));
        // 塔のウルト: フルチャージの矢に雷
        if (is(gp, Arcana.TOWER) && gp.ultActiveUntil > now && force >= plugin.settings().fullCharge) {
            pdc.set(Keys.ARROW_THUNDER, PersistentDataType.BYTE, (byte) 1);
            arrow.setGlowing(true);
        }
        // 太陽のウルト: 近くの味方の矢が燃える
        if (sunBlessed(gp, p, now)) {
            pdc.set(Keys.ARROW_BURN, PersistentDataType.BYTE, (byte) 1);
            arrow.setFireTicks(200);
        }
        // 星のウルト: 3本に分かれる
        if (is(gp, Arcana.STAR) && gp.ultActiveUntil > now) {
            Vector v = arrow.getVelocity();
            for (int side = -1; side <= 1; side += 2) {
                Vector sv = v.clone().rotateAroundY(Math.toRadians(7 * side));
                Arrow extra = p.getWorld().spawnArrow(arrow.getLocation(), sv.clone().normalize(), (float) sv.length(), 0f);
                extra.setShooter(p);
                extra.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
                extra.setCritical(arrow.isCritical());
                extra.getPersistentDataContainer().set(Keys.ARROW_FORCE, PersistentDataType.FLOAT, force);
                extra.getPersistentDataContainer().set(Keys.ARROW_FIXED_DAMAGE, PersistentDataType.DOUBLE,
                        force >= plugin.settings().fullCharge ? 4.0 : 2.0);
            }
        }
    }

    private boolean sunBlessed(GamePlayer gp, Player p, int now) {
        for (GamePlayer m : game().team(gp.team)) {
            if (!is(m, Arcana.SUN) || m.ultActiveUntil <= now || !m.alive()) continue;
            Player sp = m.player();
            if (sp != null && sp.getWorld() == p.getWorld() && sp.getLocation().distanceSquared(p.getLocation()) <= 100) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ その他

    /** スキル（ウルト以外）を使った後。 */
    public void afterSkill(GamePlayer gp) {
        if (is(gp, Arcana.MAGICIAN)) gp.freeArrow = true;
    }

    /** ウルトを使ったとき。 */
    public void onUlt(GamePlayer gp) {
        if (is(gp, Arcana.WHEEL_OF_FORTUNE)) {
            gp.cooldownUntil[0] = gp.cooldownUntil[1] = 0;
            gp.charges[0] = gp.charges[1] = -1;
        }
    }

    /** 敵を倒したとき（女教皇のウルトは時間が延びる）。 */
    public void onKill(GamePlayer killer) {
        int now = game().tick();
        if (is(killer, Arcana.HIGH_PRIESTESS) && killer.ultActiveUntil > now) {
            killer.ultActiveUntil += 60;
            Player p = killer.player();
            if (p != null) p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, killer.ultActiveUntil - now, 1, false, true, true));
        }
    }

    /** 索敵スキルに映らないか（隠者の静寂）。 */
    public boolean hidden(GamePlayer gp) {
        return is(gp, Arcana.HERMIT) && gp.crouchTicks >= 30;
    }

    /** 足止め・引き寄せが効かないか（戦車の鉄の装甲、凱旋）。 */
    public boolean unstoppable(GamePlayer gp) {
        return gp.unstoppableUntil > game().tick();
    }
}

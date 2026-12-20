package io.github.savamiso2.bowconquest.skill;

import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.game.GameManager;
import io.github.savamiso2.bowconquest.game.GamePlayer;
import io.github.savamiso2.bowconquest.util.Fx;
import io.github.savamiso2.bowconquest.util.Keys;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

/** 左クリック／Q／F の入力をスキルにつなぐ。矢に乗るスキルの発射処理もここ。 */
public final class SkillService {
    public static final int SLOT_1 = 0, SLOT_2 = 1, SLOT_ULT = 2;

    private final BowConquestPlugin plugin;

    public SkillService(BowConquestPlugin plugin) {
        this.plugin = plugin;
    }

    private GameManager game() {
        return plugin.game();
    }

    public void use(Player p, int slot) {
        GameManager g = game();
        GamePlayer gp = g.get(p);
        if (!g.running() || gp == null || !gp.alive() || gp.arcana == null) return;
        int now = g.tick();
        String id = switch (slot) {
            case SLOT_1 -> gp.arcana.skill1;
            case SLOT_2 -> gp.arcana.skill2;
            default -> gp.arcana.ult;
        };
        Skill s = plugin.skills().get(id);
        if (s == null) return;
        if (slot == SLOT_ULT) {
            if (gp.ultRecastUntil > now) {
                s.recast(gp, p);
                return;
            }
            if (gp.armed == s && gp.armedIsUlt) {
                disarm(gp, p);
                return;
            }
            if (!g.ultReady(gp)) {
                plugin.glyphHud().notice(p, Component.text("ウルトがまだ溜まっていない（" + (int) (gp.ult / plugin.settings().ultNeeded * 100) + "%）", NamedTextColor.GRAY));
                Fx.sound(p, Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.7f);
                return;
            }
            if (s.kind == Skill.Kind.ARROW) {
                arm(gp, p, s, true, slot);
                return;
            }
            if (s.cast(gp, p)) {
                gp.ult = 0;
                gp.lockUntil = Math.max(gp.lockUntil, now + s.lockTicks);
                announceUlt(gp, p, s);
            }
            return;
        }
        if (gp.armed == s && !gp.armedIsUlt) {
            disarm(gp, p);
            return;
        }
        if (s.maxCharges > 1) {
            if (charges(gp, slot, s) <= 0) {
                plugin.glyphHud().notice(p, Component.text(s.name + " はあと " + String.format("%.1f", (gp.cooldownUntil[slot] - now) / 20.0) + "秒", NamedTextColor.GRAY));
                return;
            }
            if (s.cast(gp, p)) {
                gp.charges[slot] = charges(gp, slot, s) - 1;
                if (gp.cooldownUntil[slot] <= now) {
                    gp.cooldownUntil[slot] = now + s.cooldownTicks;
                    gp.cooldownTotal[slot] = s.cooldownTicks;
                }
                gp.lockUntil = Math.max(gp.lockUntil, now + s.lockTicks);
                plugin.passives().afterSkill(gp);
            }
            return;
        }
        if (gp.cooldownUntil[slot] > now) {
            plugin.glyphHud().notice(p, Component.text(s.name + " はあと " + String.format("%.1f", (gp.cooldownUntil[slot] - now) / 20.0) + "秒", NamedTextColor.GRAY));
            return;
        }
        if (s.kind == Skill.Kind.ARROW) {
            arm(gp, p, s, false, slot);
            return;
        }
        if (s.cast(gp, p)) {
            startCooldown(gp, slot, s.cooldownTicks);
            gp.lockUntil = Math.max(gp.lockUntil, now + s.lockTicks);
            plugin.passives().afterSkill(gp);
        }
    }

    public static int charges(GamePlayer gp, int slot, Skill s) {
        return gp.charges[slot] < 0 ? s.maxCharges : gp.charges[slot];
    }

    /** スキルのクールダウンを始める（再発動スキルが自分で呼ぶこともある）。 */
    public void startCooldown(GamePlayer gp, int slot, int ticks) {
        gp.cooldownUntil[slot] = game().tick() + ticks;
        gp.cooldownTotal[slot] = ticks;
    }

    /** HUD用: 使えるまでの残りtick（チャージが残っていれば0）。 */
    public int cooldownLeft(GamePlayer gp, int slot, int now) {
        if (gp.arcana != null) {
            Skill s = plugin.skills().get(slot == 0 ? gp.arcana.skill1 : gp.arcana.skill2);
            if (s != null && s.maxCharges > 1 && charges(gp, slot, s) > 0) return 0;
        }
        return Math.max(0, gp.cooldownUntil[slot] - now);
    }

    private void arm(GamePlayer gp, Player p, Skill s, boolean ult, int slot) {
        gp.armed = s;
        gp.armedIsUlt = ult;
        gp.armedSlot = slot;
        plugin.glyphHud().notice(p, Component.text("次の矢: " + s.name + (ult ? "（ウルト）" : ""), ult ? NamedTextColor.GOLD : NamedTextColor.AQUA));
        Fx.sound(p, Sound.ITEM_CROSSBOW_LOADING_END, 1, ult ? 0.8f : 1.4f);
    }

    private void disarm(GamePlayer gp, Player p) {
        gp.armed = null;
        gp.armedIsUlt = false;
        gp.armedSlot = -1;
        plugin.glyphHud().notice(p, Component.text("装填を解除", NamedTextColor.GRAY));
        Fx.sound(p, Sound.ITEM_CROSSBOW_LOADING_START, 1, 0.6f);
    }

    /** ウルトは必ず予告する（敵にも聞こえる音とメッセージ）。 */
    public void announceUlt(GamePlayer gp, Player p, Skill s) {
        plugin.feed().ult(gp, s);
        plugin.passives().onUlt(gp);
        Fx.sound(p.getLocation(), Sound.ENTITY_ILLUSIONER_CAST_SPELL, 2.5f, 0.8f);
        Fx.dust(p.getLocation().add(0, 1.2, 0), gp.team.color, 2f, 30, 0.6);
        for (GamePlayer o : game().players()) {
            Player op = o.player();
            if (op == null) continue;
            if (o.team == gp.team && !plugin.settings().modelsEnabled) op.sendMessage(Component.text("★ " + p.getName() + " が " + s.name + " を使った", gp.team.text));
            else if (op.getWorld() == p.getWorld() && op.getLocation().distanceSquared(p.getLocation()) < 60 * 60)
                plugin.glyphHud().notice(op, Component.text("⚠ 敵のウルト: " + s.name, NamedTextColor.RED));
        }
    }

    /** 矢を撃った瞬間。チャージ量と、乗っているスキルを矢に記録する。 */
    public void onShoot(GamePlayer gp, Player p, AbstractArrow arrow, float force) {
        GameManager g = game();
        int now = g.tick();
        PersistentDataContainer pdc = arrow.getPersistentDataContainer();
        pdc.set(Keys.ARROW_FORCE, PersistentDataType.FLOAT, force);
        arrow.setPickupStatus(AbstractArrow.PickupStatus.ALLOWED);
        gp.invulnUntil = 0;
        plugin.passives().onShoot(gp, p, arrow, force);
        if (g.tailwind(gp.team)) {
            arrow.setVelocity(arrow.getVelocity().multiply(1.5));
            arrow.setGravity(false);
            Fx.sound(p.getLocation(), Sound.ENTITY_BREEZE_WIND_BURST, 0.6f, 1.5f);
            plugin.skillTicker().later(25, () -> { if (arrow.isValid()) arrow.setGravity(true); });
        }
        Skill s = gp.armed;
        if (s == null) return;
        boolean ult = gp.armedIsUlt;
        int slot = gp.armedSlot;
        gp.armed = null;
        gp.armedIsUlt = false;
        gp.armedSlot = -1;
        pdc.set(Keys.ARROW_SKILL, PersistentDataType.STRING, s.id);
        arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
        if (ult) {
            pdc.set(Keys.ARROW_ULT, PersistentDataType.BYTE, (byte) 1);
            gp.ult = 0;
            announceUlt(gp, p, s);
            arrow.setGlowing(true);
        } else if (slot >= 0) {
            startCooldown(gp, slot, s.cooldownTicks);
            plugin.passives().afterSkill(gp);
        }
        s.onLaunch(gp, p, arrow);
        trail(arrow, ult ? gp.team.color : Color.fromRGB(0x9BE7FF), pdc.has(Keys.ARROW_SKILL) && s.silentTrail);
    }

    /** スキル矢の軌跡（静音矢は出さない）。 */
    private void trail(AbstractArrow arrow, Color color, boolean silent) {
        if (silent) return;
        plugin.skillTicker().repeat(1, 100, t -> {
            if (!arrow.isValid() || arrow.isInBlock()) return;
            Fx.dust(arrow.getLocation(), color, 1.1f, 2, 0.02);
        }, null);
    }

    public Skill skillOf(AbstractArrow arrow) {
        String id = arrow.getPersistentDataContainer().get(Keys.ARROW_SKILL, PersistentDataType.STRING);
        return id == null ? null : plugin.skills().get(id);
    }
}

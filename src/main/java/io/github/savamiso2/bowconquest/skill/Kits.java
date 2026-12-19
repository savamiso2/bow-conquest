package io.github.savamiso2.bowconquest.skill;

import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.game.GamePlayer;
import io.github.savamiso2.bowconquest.util.Fx;
import io.github.savamiso2.bowconquest.util.Vfx;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * スキルセット v2（15キャラ × スキル2＋ウルト1）。役割ごとのファイルに分けて登録する。
 * ここには複数のスキルから使う共通の処理を置く。
 */
public final class Kits {
    public static final Color WARN = Color.fromRGB(0xFF5A3C);
    public static final Color GOLD = Color.fromRGB(0xFFD84A);
    public static final Color HEAL = Color.fromRGB(0x7FD48A);
    public static final Color ICE = Color.fromRGB(0x9FE4FF);
    public static final Color VIOLET = Color.fromRGB(0xA97AE0);

    private final BowConquestPlugin plugin;
    /** 投げて設置するスキルの投擲物（雪玉の見た目を差し替えたもの）→ 落ちた場所で呼ぶ処理。 */
    public final java.util.Map<java.util.UUID, java.util.function.Consumer<Location>> thrown = new java.util.HashMap<>();

    Kits(SkillRegistry r, BowConquestPlugin plugin) {
        this.plugin = plugin;
        AssaultKit.register(r, plugin, this);
        SniperKit.register(r, plugin, this);
        ReconKit.register(r, plugin, this);
        DefenseKit.register(r, plugin, this);
        SupportKit.register(r, plugin, this);
    }

    /** 塔のウルト: 予告の輪のあと雷が落ちる。 */
    public void towerStrike(GamePlayer shooter, Location at) {
        Location c = dropToGround(at.clone().add(0, 0.5, 0));
        Vfx vfx = plugin.vfx();
        var ring = vfx.ring(c, 2.5, Material.YELLOW_STAINED_GLASS.createBlockData(), 12, 4, GOLD, null);
        Fx.sound(c, Sound.BLOCK_BEACON_POWER_SELECT, 1.6f, 1.9f);
        plugin.skillTicker().later(10, () -> {
            vfx.kill(ring);
            c.getWorld().strikeLightningEffect(c);
            bolt(c);
            for (GamePlayer e : plugin.game().aliveNear(c.clone().add(0, 1, 0), 2.6, shooter.team.other())) {
                plugin.game().damage(e, shooter, 6, "天罰");
            }
        });
    }

    /** 光る縦の稲妻（ジグザグの棒を3本）。 */
    public void bolt(Location ground) {
        Vfx vfx = plugin.vfx();
        Location top = ground.clone().add(0, 9, 0);
        Location prev = top;
        for (int i = 1; i <= 3; i++) {
            Location next = i == 3 ? ground.clone() : top.clone().add((Math.random() - 0.5) * 1.6, -3 * i, (Math.random() - 0.5) * 1.6);
            Vfx.Piece p = vfx.beam(prev, next, Material.WHITE_CONCRETE.createBlockData(), 0.18f, 8, Color.fromRGB(0xFFF6B0), null);
            vfx.later(p, 3, () -> vfx.fade(java.util.List.of(p), 4));
            prev = next;
        }
    }

    /** 閃光: 見ていた敵の目をくらませる。 */
    public void flash(GamePlayer gp, Location at) {
        Vfx vfx = plugin.vfx();
        Fx.sound(at, Sound.BLOCK_NOTE_BLOCK_CHIME, 2f, 2f); // 予告音：目をそらせば防げる
        Vfx.Piece core = vfx.box(at, Material.WHITE_CONCRETE.createBlockData(),
                Vfx.centered(new Vector3f(0.25f), new Quaternionf().rotationXYZ(0.6f, 0.6f, 0), new Vector3f()), 20, Color.WHITE, null);
        plugin.skillTicker().later(10, () -> {
            Vfx.morph(core, Vfx.centered(new Vector3f(1.6f), new Quaternionf().rotationXYZ(0.6f, 1.4f, 0), new Vector3f()), 2);
            vfx.later(core, 3, () -> vfx.fade(java.util.List.of(core), 5));
            Fx.burst(at, Particle.FLASH, 1, 0, 0);
            Fx.sound(at, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 2f, 1.5f);
            for (GamePlayer e : plugin.game().aliveNear(at, 24, gp.team.other())) {
                Player ep = e.player();
                if (ep == null) continue;
                Vector toFlash = at.toVector().subtract(ep.getEyeLocation().toVector());
                double dist = toFlash.length();
                if (dist < 0.1) continue;
                double cos = ep.getEyeLocation().getDirection().dot(toFlash.normalize());
                if (cos < 0.5) continue;
                var block = ep.getWorld().rayTraceBlocks(ep.getEyeLocation(), toFlash, dist - 0.3);
                if (block != null && block.getHitBlock() != null) continue;
                ep.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 40, 0, false, false, true));
                plugin.postFx().pulse(ep, io.github.savamiso2.bowconquest.hud.PostFx.FLASHED, 40);
            }
        });
    }

    /** 投げて設置する。落ちた場所（地面の上）で onLand を呼ぶ。 */
    public void throwItem(Player p, Material look, double speed, java.util.function.Consumer<Location> onLand) {
        org.bukkit.entity.Snowball ball = p.launchProjectile(org.bukkit.entity.Snowball.class,
                p.getEyeLocation().getDirection().multiply(speed));
        ball.setItem(new org.bukkit.inventory.ItemStack(look));
        thrown.put(ball.getUniqueId(), onLand);
        Fx.sound(p.getLocation(), Sound.ENTITY_SNOWBALL_THROW, 1f, 0.7f);
        plugin.skillTicker().later(100, () -> {
            if (thrown.remove(ball.getUniqueId()) != null && ball.isValid()) {
                Location at = dropToGround(ball.getLocation());
                ball.remove();
                onLand.accept(at);
            }
        });
    }

    /** CombatListener から: 投擲物が何かに当たった。 */
    public boolean landed(org.bukkit.entity.Projectile proj, org.bukkit.block.Block block, org.bukkit.block.BlockFace face) {
        var h = thrown.remove(proj.getUniqueId());
        if (h == null) return false;
        Location at;
        if (block != null && face == org.bukkit.block.BlockFace.UP) at = block.getLocation().add(0.5, 1, 0.5);
        else at = dropToGround(proj.getLocation().add(face != null ? new Vector(face.getModX(), 0, face.getModZ()).multiply(0.4) : new Vector()));
        h.accept(at);
        return true;
    }

    /** 予告の輪（敵にも見える）。 */
    public java.util.List<Vfx.Piece> warnRing(Location c, double r, int life) {
        return plugin.vfx().ring(c, r, Material.RED_STAINED_GLASS.createBlockData(), life, 6, WARN, null);
    }

    static Location dropToGround(Location l) {
        Location c = l.clone();
        for (int i = 0; i < 30 && c.getBlockY() > c.getWorld().getMinHeight(); i++) {
            if (c.clone().subtract(0, 1, 0).getBlock().getType().isSolid()) break;
            c.subtract(0, 1, 0);
        }
        c.setY(Math.floor(c.getY()));
        return c;
    }

    /** 自分の足元（ブロックの中心、地面の上）。 */
    static Location feet(Player p) {
        return dropToGround(p.getLocation().getBlock().getLocation().add(0.5, 0.2, 0.5));
    }
}

package io.github.savamiso2.bowheist.game;

import io.github.savamiso2.bowheist.BowHeistPlugin;
import io.github.savamiso2.bowheist.K;
import io.github.savamiso2.bowheist.hud.Sfx;
import io.github.savamiso2.bowheist.loot.Items;
import io.papermc.paper.event.player.PlayerArmSwingEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerAttemptPickupItemEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerPickupArrowEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/** プレイヤーの操作と戦闘。 */
public final class PlayerListener implements Listener {
    private final BowHeistPlugin plugin;
    private final Match match;

    public PlayerListener(BowHeistPlugin plugin, Match match) {
        this.plugin = plugin;
        this.match = match;
    }

    /** その人が今いる試合。ロビーの練習場にいれば、そちらの Match。 */
    private Match of(Player p) {
        Match t = plugin.lobby() == null ? null : plugin.lobby().training(p);
        return t != null && t.raider(p) != null ? t : match;
    }

    private Raider active(Player p) {
        Match m = of(p);
        return m.running() ? m.raider(p) : null;
    }

    // ------------------------------------------------------------------ join / quit

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        match.rejoin(e.getPlayer());
    }

    @EventHandler
    public void onLoaded(io.papermc.paper.event.player.PlayerClientLoadedWorldEvent e) {
        if (plugin.lobby() != null) plugin.lobby().welcome(e.getPlayer());
    }

    /** サーバー一覧のアイコン。サーバーに自分のアイコンがあれば、そちらのまま。 */
    @EventHandler
    public void onPing(org.bukkit.event.server.ServerListPingEvent e) {
        if (plugin.icon() != null && (plugin.getServer().getServerIcon() == null || plugin.getServer().getServerIcon().getData() == null)) e.setServerIcon(plugin.icon());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        if (plugin.lobby() != null) plugin.lobby().leave(e.getPlayer());
        match.quit(e.getPlayer());
    }

    // ------------------------------------------------------------------ lobby（ダメージ・空腹・物を落とす・ブロック操作をなくす）

    private boolean inLobby(Entity e) {
        return e instanceof Player p && plugin.lobby() != null && plugin.lobby().in(p) && p.getGameMode() != org.bukkit.GameMode.CREATIVE;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onLobbyDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && (match.god(p) || plugin.lobby() != null && plugin.lobby().in(p))) e.setCancelled(true);
    }

    /** 試し打ちの的: 倒れない。矢なら人に当たった時と同じダメージを数字で出す。 */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onTarget(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof org.bukkit.entity.Mannequin t) || !t.getScoreboardTags().contains(Lobby.TARGET)) return;
        e.setCancelled(true);
        if (!(e instanceof EntityDamageByEntityEvent by) || !(by.getDamager() instanceof AbstractArrow a) || !(a.getShooter() instanceof Player shooter)) return;
        boolean head = headshot(a, t);
        plugin.lobby().hitTarget(t.getLocation().add(0, 2.2, 0), arrowDamage(a, head), head);
        if (head) Sfx.to(shooter, "headshot", 1, 1);
        else shooter.playSound(shooter, org.bukkit.Sound.ENTITY_ARROW_HIT_PLAYER, 0.6f, 1);
        plugin.lobby().tutorial().hit(shooter, t, Arrow.byId(a.getPersistentDataContainer().getOrDefault(K.ARROW, PersistentDataType.STRING, Arrow.NORMAL.id)));
        a.remove();
    }

    private static boolean headshot(AbstractArrow a, org.bukkit.entity.LivingEntity victim) {
        return a.getLocation().getY() >= victim.getEyeLocation().getY() - 0.3;
    }

    /** 人に当たった時のダメージ。特殊矢は半分。 */
    private static double arrowDamage(AbstractArrow a, boolean head) {
        double dmg = (head ? 10 : 7) * a.getPersistentDataContainer().getOrDefault(K.FORCE, PersistentDataType.FLOAT, 1f);
        if (!Arrow.NORMAL.id.equals(a.getPersistentDataContainer().getOrDefault(K.ARROW, PersistentDataType.STRING, Arrow.NORMAL.id))) dmg *= 0.5;
        return Math.max(1, dmg);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onLobbyFood(FoodLevelChangeEvent e) {
        if (e.getEntity() instanceof Player p && plugin.lobby() != null && plugin.lobby().in(p)) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onLobbyDrop(PlayerDropItemEvent e) {
        if (inLobby(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onLobbyBreak(org.bukkit.event.block.BlockBreakEvent e) {
        if (inLobby(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onLobbyPlace(org.bukkit.event.block.BlockPlaceEvent e) {
        if (inLobby(e.getPlayer())) e.setCancelled(true);
    }

    // ------------------------------------------------------------------ combat

    /** 弓だけで戦う。殴ってもダメージも押し出しもない（左クリックは掴む操作なので、腕は振れる）。 */
    @EventHandler(ignoreCancelled = true)
    public void onPunch(io.papermc.paper.event.player.PrePlayerAttackEntityEvent e) {
        if (active(e.getPlayer()) != null) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onArrowHit(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player victim) || !(e.getDamager() instanceof AbstractArrow arrow)) return;
        Raider vr = active(victim);
        if (vr == null) return;
        if (!(arrow.getShooter() instanceof Player shooter)) return;
        Raider sr = active(shooter);
        if (sr != null && sr.side == vr.side && !shooter.equals(victim)) {
            e.setCancelled(true);
            return;
        }
        Arrow type = Arrow.byId(arrow.getPersistentDataContainer().getOrDefault(K.ARROW, PersistentDataType.STRING, "arrow"));
        boolean head = headshot(arrow, victim);
        if (type == Arrow.CUT) of(victim).cut(victim, vr);
        e.setDamage(arrowDamage(arrow, head));
        if (head) Sfx.to(shooter, "headshot", 1, 1);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Raider r = active(p);
        if (r == null) return;
        if (of(p).phase() != Match.Phase.ROUND || !r.alive()) {
            e.setCancelled(true);
            return;
        }
        if (e.getFinalDamage() >= p.getHealth()) {
            e.setCancelled(true);
            Player killer = null;
            if (e instanceof EntityDamageByEntityEvent be) {
                Entity d = be.getDamager();
                if (d instanceof Player dp) killer = dp;
                else if (d instanceof AbstractArrow a && a.getShooter() instanceof Player sp) killer = sp;
            }
            of(p).die(p, r, killer);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Raider r = active(p);
        if (r == null || !(e.getProjectile() instanceof AbstractArrow a)) return;
        if (!of(p).shoot(p, r, a, e.getForce())) {
            e.setCancelled(true);
            of(p).syncArrows(p, r);
        }
    }

    @EventHandler
    public void onProjectileHit(ProjectileHitEvent e) {
        if (!(e.getEntity() instanceof AbstractArrow a)) return;
        Match m = a.getShooter() instanceof Player sp ? of(sp) : match;
        if (!m.running() || m.gameWorld() != a.getWorld()) return;
        Location at = e.getHitBlock() != null ? a.getLocation() : e.getHitEntity() != null ? e.getHitEntity().getLocation() : a.getLocation();
        m.arrowLanded(a, at);
    }

    @EventHandler(ignoreCancelled = true)
    public void onFood(FoodLevelChangeEvent e) {
        if (e.getEntity() instanceof Player p && active(p) != null) e.setCancelled(true);
    }

    // ------------------------------------------------------------------ pick up

    @EventHandler(ignoreCancelled = true)
    public void onPickupItem(PlayerAttemptPickupItemEvent e) {
        Player p = e.getPlayer();
        Raider r = active(p);
        if (r == null) return;
        e.setCancelled(true);
        if (of(p).phase() != Match.Phase.ROUND || !r.alive()) return;
        Item item = e.getItem();
        if (Items.shardValue(item.getItemStack()) < 0) return;
        if (of(p).loot().pickup(r, item)) {
            item.remove();
            if (of(p).tick() - r.coinTick >= 4) {
                r.coinTick = of(p).tick();
                Sfx.to(p, "coins", 0.7, 1);
            }
        } else if (of(p).tick() - r.lastFullMsg > 40) {
            r.lastFullMsg = of(p).tick();
            Match.refuse(p);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickupArrow(PlayerPickupArrowEvent e) {
        if (active(e.getPlayer()) != null) e.setCancelled(true);
    }

    // ------------------------------------------------------------------ carrying

    /** 弓を持って左クリック: 掴む。持っている間にシフト+左クリック: 降ろす。 */
    @EventHandler
    public void onSwing(PlayerArmSwingEvent e) {
        Player p = e.getPlayer();
        Raider r = active(p);
        if (r == null || e.getHand() != org.bukkit.inventory.EquipmentSlot.HAND) return;
        if (p.getInventory().getItemInMainHand().getType() != org.bukkit.Material.BOW) return;
        of(p).swing(p, r);
    }

    // ------------------------------------------------------------------ keys

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        Player p = e.getPlayer();
        Raider r = active(p);
        if (r == null) return;
        e.setCancelled(true);
    }

    /** ホイール: 掴んでいる間は持つ距離、それ以外は矢の切り替え。9つの枠は全部同じ弓なので、どこを選んでもよい。 */
    @EventHandler(ignoreCancelled = true)
    public void onWheel(PlayerItemHeldEvent e) {
        Raider r = active(e.getPlayer());
        if (r == null) return;
        int down = Math.floorMod(e.getNewSlot() - e.getPreviousSlot() + 4, 9) - 4;
        if (down != 0) of(e.getPlayer()).wheel(e.getPlayer(), r, down);
    }

    /** 頭になっている間は見えない席に乗せて視点を動かしている。スニークで降りないようにする。 */
    @EventHandler(ignoreCancelled = true)
    public void onDismount(org.bukkit.event.entity.EntityDismountEvent e) {
        if (e.isCancellable() && e.getEntity() instanceof Player p && of(p).headSeat(p.getUniqueId(), e.getDismounted())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        Raider r = active(p);
        if (r == null) return;
        e.setCancelled(true);
        of(p).pressF(p, r);
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        Raider r = active(p);
        if (r == null) return;
        if (e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK) {
            r.lastUse = of(p).tick();
            boolean bow = e.getItem() != null && e.getItem().getType() == org.bukkit.Material.BOW;
            if (bow && r.carrying != null) {
                // 持っている間は弓を引けない。右クリックで投げる
                e.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
                e.setUseInteractedBlock(org.bukkit.event.Event.Result.DENY);
                of(p).shove(p, r);
                return;
            }
            if (bow && of(p).tick() - r.throwTick < 10) e.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
        }
        if (e.getClickedBlock() != null && e.getAction() == Action.RIGHT_CLICK_BLOCK) {
            // 樽などを開けないように
            e.setUseInteractedBlock(org.bukkit.event.Event.Result.DENY);
        }
    }

    // ------------------------------------------------------------------ inventories

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        LoadoutMenu lm = LoadoutMenu.of(e.getView().getTopInventory());
        if (lm != null) {
            e.setCancelled(true);
            if (e.getClickedInventory() == e.getView().getTopInventory() && of(p).phase() == Match.Phase.LOADOUT) {
                lm.click(p, e.getRawSlot());
            }
            return;
        }
        if (active(p) != null) e.setCancelled(true);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getWhoClicked() instanceof Player p && active(p) != null) e.setCancelled(true);
    }
}

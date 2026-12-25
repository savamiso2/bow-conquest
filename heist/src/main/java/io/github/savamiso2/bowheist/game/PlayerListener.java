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

    private Raider active(Player p) {
        return match.running() ? match.raider(p) : null;
    }

    // ------------------------------------------------------------------ join / quit

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        match.rejoin(e.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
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
        float force = arrow.getPersistentDataContainer().getOrDefault(K.FORCE, PersistentDataType.FLOAT, 1f);
        Arrow type = Arrow.byId(arrow.getPersistentDataContainer().getOrDefault(K.ARROW, PersistentDataType.STRING, "arrow"));
        boolean head = arrow.getLocation().getY() >= victim.getEyeLocation().getY() - 0.3;
        double dmg = (head ? 10 : 7) * force;
        if (type != Arrow.NORMAL) dmg *= 0.5; // 特殊矢は人には半分
        if (type == Arrow.CUT) match.cut(victim, vr);
        e.setDamage(Math.max(1, dmg));
        if (head) Sfx.to(shooter, "headshot", 1, 1);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Raider r = active(p);
        if (r == null) return;
        if (match.phase() != Match.Phase.ROUND || !r.alive()) {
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
            match.die(p, r, killer);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Raider r = active(p);
        if (r == null || !(e.getProjectile() instanceof AbstractArrow a)) return;
        if (!match.shoot(p, r, a, e.getForce())) {
            e.setCancelled(true);
            match.syncArrows(p, r);
        }
    }

    @EventHandler
    public void onProjectileHit(ProjectileHitEvent e) {
        if (!match.running() || !(e.getEntity() instanceof AbstractArrow a)) return;
        Location at = e.getHitBlock() != null ? a.getLocation() : e.getHitEntity() != null ? e.getHitEntity().getLocation() : a.getLocation();
        match.arrowLanded(a, at);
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
        if (match.phase() != Match.Phase.ROUND || !r.alive()) return;
        Item item = e.getItem();
        if (Items.shardValue(item.getItemStack()) < 0) return;
        if (match.loot().pickup(r, item)) {
            item.remove();
            Sfx.to(p, "coins", 0.7, 1);
        } else if (match.tick() - r.lastFullMsg > 40) {
            r.lastFullMsg = match.tick();
            match.notice(p, "欠片は" + Raider.MAX_SHARDS + "個まで。自分の搬入口に入ると預けられる", io.github.savamiso2.bowheist.hud.Hud.ALERT);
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
        match.swing(p, r);
    }

    // ------------------------------------------------------------------ keys

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        Player p = e.getPlayer();
        Raider r = active(p);
        if (r == null) return;
        e.setCancelled(true);
        ItemStack it = e.getItemDrop().getItemStack();
        if (it.getType() == org.bukkit.Material.BOW) {
            org.bukkit.Bukkit.getScheduler().runTask(plugin, () -> match.useBandage(p, r));
        }
    }

    /** ホイール: 掴んでいる間は持つ距離、それ以外は矢の切り替え。9つの枠は全部同じ弓なので、どこを選んでもよい。 */
    @EventHandler(ignoreCancelled = true)
    public void onWheel(PlayerItemHeldEvent e) {
        Raider r = active(e.getPlayer());
        if (r == null) return;
        int down = Math.floorMod(e.getNewSlot() - e.getPreviousSlot() + 4, 9) - 4;
        if (down != 0) match.wheel(e.getPlayer(), r, down);
    }

    /** 頭になっている間は見えない席に乗せて視点を動かしている。スニークで降りないようにする。 */
    @EventHandler(ignoreCancelled = true)
    public void onDismount(org.bukkit.event.entity.EntityDismountEvent e) {
        if (e.isCancellable() && e.getEntity() instanceof Player p && match.headSeat(p.getUniqueId(), e.getDismounted())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        Raider r = active(p);
        if (r == null) return;
        e.setCancelled(true);
        match.pressF(p, r);
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        Raider r = active(p);
        if (r == null) return;
        if (e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK) {
            r.lastUse = match.tick();
            boolean bow = e.getItem() != null && e.getItem().getType() == org.bukkit.Material.BOW;
            if (bow && r.carrying != null) {
                // 持っている間は弓を引けない。右クリックで投げる
                e.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
                e.setUseInteractedBlock(org.bukkit.event.Event.Result.DENY);
                match.shove(p, r);
                return;
            }
            if (bow && match.tick() - r.throwTick < 10) e.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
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
            if (e.getClickedInventory() == e.getView().getTopInventory() && match.phase() == Match.Phase.LOADOUT) {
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

package io.github.savamiso2.bowheist.game;

import io.github.savamiso2.bowheist.BowHeistPlugin;
import io.github.savamiso2.bowheist.K;
import io.github.savamiso2.bowheist.loot.Items;
import io.github.savamiso2.bowheist.loot.LootType;
import io.github.savamiso2.bowheist.pouch.PouchItem;
import io.github.savamiso2.bowheist.pouch.PouchMenu;
import io.github.savamiso2.bowheist.pouch.ShopMenu;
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
import org.bukkit.event.inventory.InventoryCloseEvent;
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
        String type = arrow.getPersistentDataContainer().getOrDefault(K.ARROW, PersistentDataType.STRING, "arrow");
        boolean head = arrow.getLocation().getY() >= victim.getEyeLocation().getY() - 0.3;
        double dmg = (head ? 10 : 7) * force;
        if (LootType.ARROW_SMOKE.id.equals(type) || LootType.ARROW_SOUND.id.equals(type)) dmg *= 0.5;
        e.setDamage(Math.max(1, dmg));
        if (head) shooter.playSound(shooter.getLocation(), org.bukkit.Sound.ENTITY_ARROW_HIT_PLAYER, 1f, 1.6f);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Raider r = active(p);
        if (r == null) return;
        if (match.phase() != Match.Phase.FLOOR || !r.inside()) {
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
        if (match.phase() != Match.Phase.FLOOR || !r.inside()) return;
        Item item = e.getItem();
        if (match.loot().pickup(r, item)) {
            item.remove();
            p.playSound(p.getLocation(), org.bukkit.Sound.ITEM_BUNDLE_INSERT, 0.7f, 1.2f);
            match.syncArrows(p, r);
        } else if (match.tick() - r.lastFullMsg > 40) {
            r.lastFullMsg = match.tick();
            p.sendActionBar(Component.text("ポーチがいっぱい（F で開いて整理・捨てる）", NamedTextColor.RED));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickupArrow(PlayerPickupArrowEvent e) {
        Player p = e.getPlayer();
        Raider r = active(p);
        if (r == null) return;
        e.setCancelled(true);
        if (match.pickupArrow(p, r, e.getArrow())) e.getArrow().remove();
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
            org.bukkit.Bukkit.getScheduler().runTask(plugin, () -> match.cycleArrow(p, r));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        Raider r = active(p);
        if (r == null) return;
        e.setCancelled(true);
        openMenu(p, r);
    }

    private void openMenu(Player p, Raider r) {
        switch (match.phase()) {
            case PREP, SHOP -> match.openShop(p, r);
            case FLOOR -> {
                if (r.inside()) match.openPouch(p, r);
            }
            default -> {}
        }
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
            if (e.getAction() == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock() != null
                    && match.loot().cacheAt(e.getClickedBlock()) != null) {
                e.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
                e.setUseInteractedBlock(org.bukkit.event.Event.Result.DENY);
                match.openCache(p, r, e.getClickedBlock());
                return;
            }
            if ("pouch".equals(Items.ui(e.getItem()))) {
                e.setCancelled(true);
                if (match.phase() == Match.Phase.FLOOR && r.inside() || match.phase() == Match.Phase.PREP || match.phase() == Match.Phase.SHOP) {
                    match.openPouch(p, r);
                }
            }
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
        Raider r = active(p);
        PouchMenu pm = PouchMenu.of(e.getView().getTopInventory());
        ShopMenu sm = ShopMenu.of(e.getView().getTopInventory());
        io.github.savamiso2.bowheist.loot.CacheMenu cm = io.github.savamiso2.bowheist.loot.CacheMenu.of(e.getView().getTopInventory());
        if (cm != null) {
            e.setCancelled(true);
            if (e.getClickedInventory() == e.getView().getTopInventory() && cm.raider().inside()) {
                if (cm.take(p, e.getRawSlot())) match.syncArrows(p, cm.raider());
            }
            return;
        }
        if (pm != null) {
            e.setCancelled(true);
            if (e.getClickedInventory() == e.getView().getTopInventory()) {
                pm.click(p, e.getRawSlot(), e.getClick(), match.pouchActions);
                if (r != null) match.syncArrows(p, r);
            }
            return;
        }
        if (sm != null) {
            e.setCancelled(true);
            if (e.getClickedInventory() != e.getView().getTopInventory()) return;
            String ui = Items.ui(e.getCurrentItem());
            if ("pouch".equals(ui)) {
                match.openPouch(p, sm.raider());
                return;
            }
            ShopMenu.Offer o = sm.offerAt(e.getRawSlot());
            if (o != null) {
                sm.buy(p, o, match::pay);
                match.syncArrows(p, sm.raider());
            }
            return;
        }
        if (r != null) e.setCancelled(true);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getWhoClicked() instanceof Player p && active(p) != null) e.setCancelled(true);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        io.github.savamiso2.bowheist.loot.CacheMenu cm = io.github.savamiso2.bowheist.loot.CacheMenu.of(e.getInventory());
        if (cm != null) cm.closed();
        PouchMenu pm = PouchMenu.of(e.getInventory());
        if (pm == null) return;
        pm.raider().selected = null;
        if (e.getPlayer() instanceof Player p) match.syncArrows(p, pm.raider());
    }
}

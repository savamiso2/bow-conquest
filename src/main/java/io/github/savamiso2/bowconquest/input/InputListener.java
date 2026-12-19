package io.github.savamiso2.bowconquest.input;

import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.game.GameManager;
import io.github.savamiso2.bowconquest.game.GamePlayer;
import io.github.savamiso2.bowconquest.skill.SkillService;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 操作：右クリック=弓、左クリック=スキル1、Q=スキル2、F=ウルト。
 * Qで物を捨てると腕を振るので、その直後の左クリック判定は捨てる。
 */
public final class InputListener implements Listener {
    private final BowConquestPlugin plugin;
    private final Map<UUID, Long> lastDrop = new HashMap<>();
    private final Map<UUID, Long> lastLeft = new HashMap<>();

    public InputListener(BowConquestPlugin plugin) {
        this.plugin = plugin;
    }

    private GameManager game() {
        return plugin.game();
    }

    private boolean playing(Player p) {
        GamePlayer gp = game().get(p);
        return gp != null && game().inMatch() && p.getGameMode() != GameMode.CREATIVE;
    }

    private long now(Player p) {
        return p.getWorld().getGameTime();
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        if (!playing(p)) return;
        if (e.getHand() == EquipmentSlot.OFF_HAND) return;
        Action a = e.getAction();
        if (a == Action.LEFT_CLICK_AIR || a == Action.LEFT_CLICK_BLOCK) {
            e.setCancelled(true);
            leftClick(p);
            return;
        }
        if (a == Action.RIGHT_CLICK_BLOCK) {
            e.setUseInteractedBlock(Event.Result.DENY);
        }
        if (a == Action.RIGHT_CLICK_AIR || a == Action.RIGHT_CLICK_BLOCK) {
            GamePlayer gp = game().get(p);
            if (e.getItem() != null && e.getItem().getType() == Material.BOW) {
                if (!game().running() || !gp.alive() || gp.lockUntil > game().tick()) {
                    e.setUseItemInHand(Event.Result.DENY);
                    return;
                }
                // 弓を引いたら復活直後の無敵は切れる
                gp.invulnUntil = 0;
            }
        }
    }

    /** エンティティを殴ったときも左クリック扱い（LEFT_CLICK_AIR は来ない）。 */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onMelee(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player p) || !playing(p)) return;
        e.setCancelled(true);
        leftClick(p);
    }

    private void leftClick(Player p) {
        long t = now(p);
        UUID id = p.getUniqueId();
        Long d = lastDrop.get(id);
        if (d != null && t - d <= 1) return;
        Long l = lastLeft.get(id);
        if (l != null && l == t) return;
        lastLeft.put(id, t);
        plugin.skillService().use(p, SkillService.SLOT_1);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onDrop(PlayerDropItemEvent e) {
        Player p = e.getPlayer();
        if (!playing(p)) return;
        e.setCancelled(true);
        lastDrop.put(p.getUniqueId(), now(p));
        plugin.skillService().use(p, SkillService.SLOT_2);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        if (!playing(p)) return;
        e.setCancelled(true);
        plugin.skillService().use(p, SkillService.SLOT_ULT);
    }

    @EventHandler(ignoreCancelled = true)
    public void onHeld(PlayerItemHeldEvent e) {
        GamePlayer gp = game().get(e.getPlayer());
        if (gp != null && game().running() && gp.alive()) {
            e.setCancelled(true); // 常に弓を持つ
            // 自陣で9キー（キャラカードの枠）を押したらキャラ変更
            if (e.getNewSlot() == 8 && game().inOwnBase(gp)) plugin.characterMenu().open(e.getPlayer());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onClick(InventoryClickEvent e) {
        if (e.getWhoClicked() instanceof Player p && playing(p)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrag(InventoryDragEvent e) {
        if (e.getWhoClicked() instanceof Player p && playing(p)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (playing(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (playing(e.getPlayer())) e.setCancelled(true);
    }

    /** 足止め網で止まっている間は横に動けない（向きは変えられる）。 */
    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        GamePlayer gp = game().get(e.getPlayer());
        if (gp == null || !game().running() || gp.rootedUntil <= game().tick()) return;
        Location from = e.getFrom(), to = e.getTo();
        if (!Double.isNaN(gp.hangY)) {
            Location fixed = from.clone();
            fixed.setYaw(to.getYaw());
            fixed.setPitch(to.getPitch());
            fixed.setY(gp.hangY);
            e.setTo(fixed);
            return;
        }
        if (from.getX() != to.getX() || from.getZ() != to.getZ() || to.getY() > from.getY()) {
            Location fixed = from.clone();
            fixed.setYaw(to.getYaw());
            fixed.setPitch(to.getPitch());
            if (to.getY() < from.getY()) fixed.setY(to.getY());
            e.setTo(fixed);
        }
    }

    /** 二段ジャンプ（飛行の切り替えを横取りする）。 */
    @EventHandler(priority = EventPriority.LOW)
    public void onFlight(org.bukkit.event.player.PlayerToggleFlightEvent e) {
        Player p = e.getPlayer();
        GamePlayer gp = game().get(p);
        if (gp == null || !game().inMatch() || p.getGameMode() != GameMode.ADVENTURE) return;
        e.setCancelled(true);
        p.setFlying(false);
        if (game().running()) plugin.passives().doubleJump(gp, p);
        else p.setAllowFlight(false);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        game().onJoin(e.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        lastDrop.remove(e.getPlayer().getUniqueId());
        lastLeft.remove(e.getPlayer().getUniqueId());
        game().onQuit(e.getPlayer());
    }
}

package io.github.savamiso2.bowconquest.gadget;

import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.game.GamePlayer;
import io.github.savamiso2.bowconquest.game.Team;
import io.github.savamiso2.bowconquest.util.Fx;
import net.kyori.adventure.key.Key;
import io.papermc.paper.datacomponent.DataComponentTypes;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class GadgetManager {
    private final BowConquestPlugin plugin;
    private final List<Gadget> gadgets = new ArrayList<>();
    /** 囮人形など、矢が当たったら反応するエンティティ。キーはエンティティのUUID。 */
    public final java.util.Map<UUID, java.util.function.Consumer<GamePlayer>> hitHandlers = new java.util.HashMap<>();
    public final java.util.Map<UUID, Team> hitHandlerTeams = new java.util.HashMap<>();

    public GadgetManager(BowConquestPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * 置き物を出す。size は見た目と当たり判定の大きさ（足元中心）。
     */
    public Gadget spawn(String type, GamePlayer owner, Location at, BlockData look, Vector size, int hp, int lifetimeTicks) {
        Location base = at.clone();
        base.setYaw(0);
        base.setPitch(0);
        BoundingBox box = new BoundingBox(base.getX() - size.getX() / 2, base.getY(), base.getZ() - size.getZ() / 2,
                base.getX() + size.getX() / 2, base.getY() + size.getY(), base.getZ() + size.getZ() / 2);
        int now = plugin.game().tick();
        Gadget g = new Gadget(type, owner.id, owner.team, base, box, hp, lifetimeTicks <= 0 ? Integer.MAX_VALUE : now + lifetimeTicks);
        g.visuals.add(visual(base, type, look, size, owner.team));
        // チーム色の小さな目印
        g.visuals.add(marker(base.clone().add(0, size.getY() + 0.15, 0), owner.team));
        gadgets.add(g);
        return g;
    }

    /** 3Dモデルがある置き物（tools/art/gadget_models.py）。 */
    private static final java.util.Set<String> MODELS = java.util.Set.of("war_banner", "hang_trap", "lantern_trap", "sonar_arrow", "edict_stake");

    private Entity visual(Location at, String type, BlockData look, Vector size, Team team) {
        if (plugin.settings().gadgetModels && MODELS.contains(type)) {
            ItemStack it = new ItemStack(Material.PAPER);
            it.setData(DataComponentTypes.ITEM_MODEL, Key.key(plugin.settings().modelNamespace, "gadget/" + type));
            if (team != null) it.setData(DataComponentTypes.CUSTOM_MODEL_DATA,
                    io.papermc.paper.datacomponent.item.CustomModelData.customModelData().addColor(team.color).build());
            // モデルは実寸で作ってあり、原点（モデルの中心）が地面の高さに来るようにしてある
            return at.getWorld().spawn(at, ItemDisplay.class, d -> {
                d.setItemStack(it);
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                d.setPersistent(false);
                d.setShadowRadius(0.35f);
                d.setShadowStrength(0.6f);
            });
        }
        return at.getWorld().spawn(at, BlockDisplay.class, d -> {
            d.setBlock(look);
            d.setPersistent(false);
            d.setTransformation(new Transformation(
                    new Vector3f((float) -size.getX() / 2, 0, (float) -size.getZ() / 2), new AxisAngle4f(),
                    new Vector3f((float) size.getX(), (float) size.getY(), (float) size.getZ()), new AxisAngle4f()));
        });
    }

    private Entity marker(Location at, Team team) {
        return at.getWorld().spawn(at, BlockDisplay.class, d -> {
            d.setBlock((team == Team.RED ? Material.RED_CONCRETE : Material.BLUE_CONCRETE).createBlockData());
            d.setPersistent(false);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setTransformation(new Transformation(new Vector3f(-0.1f, 0, -0.1f), new AxisAngle4f(),
                    new Vector3f(0.2f, 0.2f, 0.2f), new AxisAngle4f()));
        });
    }

    public void tick() {
        int now = plugin.game().tick();
        for (Gadget g : new ArrayList<>(gadgets)) {
            if (g.dead) continue;
            g.age++;
            if (now >= g.expireAt) { remove(g, false); continue; }
            checkArrows(g);
            if (g.dead) continue;
            if (g.onTick != null) g.onTick.accept(g);
        }
        gadgets.removeIf(g -> g.dead);
    }

    private void checkArrows(Gadget g) {
        BoundingBox hitBox = g.box.clone().expand(0.2);
        for (AbstractArrow a : g.location.getWorld().getNearbyEntitiesByType(AbstractArrow.class, g.location, 6)) {
            if (a.isInBlock() || a.isDead()) continue;
            if (!(a.getShooter() instanceof Player shooter)) continue;
            GamePlayer sp = plugin.game().get(shooter);
            if (sp == null || sp.team == g.team) continue;
            Vector pos = a.getLocation().toVector();
            Vector vel = a.getVelocity();
            boolean hit = hitBox.contains(pos);
            if (!hit && vel.lengthSquared() > 1e-6) {
                RayTraceResult r = hitBox.rayTrace(pos, vel.clone().normalize(), vel.length() + 0.3);
                hit = r != null;
            }
            if (!hit) continue;
            a.remove();
            g.hp--;
            Fx.sound(g.location, Sound.BLOCK_WOOD_HIT, 1, 1.4f);
            Fx.burst(g.location.clone().add(0, 0.5, 0), Particle.CRIT, 8, 0.3, 0.1);
            Fx.sound(shooter, Sound.ENTITY_ARROW_HIT_PLAYER, 0.6f, 1.6f);
            if (g.hp <= 0) {
                if (g.onBroken != null) g.onBroken.run();
                remove(g, true);
                return;
            }
        }
    }

    public void remove(Gadget g, boolean broken) {
        if (g.dead) return;
        g.dead = true;
        for (Entity e : g.visuals) e.remove();
        if (broken) {
            Fx.sound(g.location, Sound.ENTITY_ITEM_BREAK, 1, 0.8f);
            Fx.burst(g.location.clone().add(0, 0.5, 0), Particle.CLOUD, 12, 0.3, 0.05);
        }
        if (g.onRemove != null) g.onRemove.run();
    }

    public List<Gadget> ownedBy(UUID owner, String type) {
        List<Gadget> l = new ArrayList<>();
        for (Gadget g : gadgets) if (!g.dead && g.owner.equals(owner) && (type == null || g.type.equals(type))) l.add(g);
        return l;
    }

    /** 同じ持ち主の同じ種類は max 個まで。古いものから消す。 */
    public void limit(UUID owner, String type, int max) {
        List<Gadget> l = ownedBy(owner, type);
        while (l.size() >= max && !l.isEmpty()) remove(l.removeFirst(), false);
    }

    public void removeOwnedBy(UUID owner) {
        for (Gadget g : ownedBy(owner, null)) remove(g, false);
    }

    public Gadget flagOf(Team team) {
        for (Gadget g : gadgets) if (!g.dead && g.team == team && g.type.equals("forward_flag")) return g;
        return null;
    }

    /** 進軍旗の近くにいるか（占領速度2倍）。 */
    public boolean bannerBoost(GamePlayer gp) {
        Player p = gp.player();
        if (p == null) return false;
        for (Gadget g : gadgets) {
            if (g.dead || g.team != gp.team || !g.type.equals("war_banner")) continue;
            if (g.location.getWorld() == p.getWorld() && g.location.distanceSquared(p.getLocation()) <= 64) return true;
        }
        return false;
    }

    public void clear() {
        for (Gadget g : new ArrayList<>(gadgets)) remove(g, false);
        gadgets.clear();
        for (UUID id : new ArrayList<>(hitHandlers.keySet())) {
            Entity e = org.bukkit.Bukkit.getEntity(id);
            if (e != null) e.remove();
        }
        hitHandlers.clear();
        hitHandlerTeams.clear();
    }
}

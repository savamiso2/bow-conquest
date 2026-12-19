package io.github.savamiso2.bowconquest.gadget;

import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.game.Team;
import io.github.savamiso2.bowconquest.util.Fx;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.LivingEntity;
import org.bukkit.util.BoundingBox;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 一時ブロック（盾壁・氷の壁・足場など）。空気の場所にだけ置き、時間が来たら空気に戻す。
 * マップのブロックは壊さない。
 */
public final class TempBlocks {
    public static final class Group {
        public final List<Block> blocks = new ArrayList<>();
        public final Team team;
        public int expireAt;
        public int hp;              // 0以下なら矢で壊れない
        public boolean dead;
        public Consumer<Group> onTick;

        Group(Team team, int expireAt, int hp) {
            this.team = team;
            this.expireAt = expireAt;
            this.hp = hp;
        }
    }

    private final BowConquestPlugin plugin;
    private final List<Group> groups = new ArrayList<>();
    private final Map<Block, Group> index = new HashMap<>();

    public TempBlocks(BowConquestPlugin plugin) {
        this.plugin = plugin;
    }

    public Group place(List<Block> cells, BlockData data, int lifetime, int hp, Team team) {
        Group g = new Group(team, plugin.game().tick() + lifetime, hp);
        for (Block b : cells) {
            if (index.containsKey(b)) continue;
            if (!b.getType().isAir() && b.getType() != Material.SHORT_GRASS) continue;
            if (!plugin.game().arena().bounds.contains(b.getLocation().toVector())) continue;
            BoundingBox bb = BoundingBox.of(b);
            boolean blocked = false;
            for (LivingEntity e : b.getWorld().getNearbyLivingEntities(b.getLocation().add(0.5, 0.5, 0.5), 1.5)) {
                if (e.getBoundingBox().overlaps(bb)) { blocked = true; break; }
            }
            if (blocked) continue;
            b.setBlockData(data, false);
            g.blocks.add(b);
            index.put(b, g);
        }
        groups.add(g);
        return g;
    }

    public boolean isTemp(Block b) {
        return index.containsKey(b);
    }

    /** 矢が刺さった。壊れる壁なら hp を減らす。 */
    public boolean hit(Block b, Team shooterTeam) {
        Group g = index.get(b);
        if (g == null) return false;
        if (g.hp > 0 && shooterTeam != g.team) {
            g.hp--;
            Fx.sound(b.getLocation(), Sound.BLOCK_STONE_HIT, 1, 1.2f);
            if (g.hp <= 0) {
                Fx.sound(b.getLocation(), Sound.BLOCK_STONE_BREAK, 1, 0.8f);
                remove(g);
            }
        }
        return true;
    }

    public void removeBlock(Block b) {
        Group g = index.remove(b);
        if (g == null) return;
        g.blocks.remove(b);
        b.setType(Material.AIR, false);
        b.getWorld().spawnParticle(Particle.BLOCK, b.getLocation().add(0.5, 0.5, 0.5), 8, 0.3, 0.3, 0.3, 0, b.getBlockData());
    }

    public void remove(Group g) {
        if (g.dead) return;
        g.dead = true;
        for (Block b : g.blocks) {
            index.remove(b);
            b.setType(Material.AIR, false);
        }
        g.blocks.clear();
    }

    public void tick() {
        int now = plugin.game().tick();
        for (Group g : new ArrayList<>(groups)) {
            if (g.dead) continue;
            if (now >= g.expireAt) { remove(g); continue; }
            if (g.onTick != null) g.onTick.accept(g);
        }
        groups.removeIf(g -> g.dead);
    }

    public void restoreAll() {
        for (Group g : new ArrayList<>(groups)) remove(g);
        groups.clear();
        index.clear();
    }
}

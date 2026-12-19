package io.github.savamiso2.bowconquest.skill;

import io.github.savamiso2.bowconquest.BowConquestPlugin;
import io.github.savamiso2.bowconquest.gadget.TempBlocks;
import io.github.savamiso2.bowconquest.game.GamePlayer;
import io.github.savamiso2.bowconquest.util.Fx;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Player;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** 遮蔽・地形。ブロックは置けないルールなので、どれも数秒で消える。 */
final class TerrainSkills {
    private TerrainSkills() {}

    static void register(SkillRegistry r, BowConquestPlugin plugin) {
        r.add(new Skill(plugin, "shield_wall", "盾壁", 14, Skill.Kind.INSTANT, Material.SHIELD, "目の前に横3×縦2の壁を出す。4秒か、矢3本で壊れる") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                List<Block> cells = SkillUtil.wall(p.getLocation(), cardinal(p), 2, 3, 2);
                var g = plugin.tempBlocks().place(cells, plugin.settings().block("temp-wall", Material.POLISHED_TUFF), 80, 3, gp.team);
                if (g.blocks.isEmpty()) return false;
                Fx.cast(p.getLocation(), gp.team.color, Sound.BLOCK_ANVIL_PLACE);
                return true;
            }
        });

        r.add(new Skill(plugin, "ice_wall", "氷の壁", 18, Skill.Kind.INSTANT, Material.PACKED_ICE, "横5の長い壁を出す。少しずつ溶けて6秒で消える") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                List<Block> cells = SkillUtil.wall(p.getLocation(), cardinal(p), 3, 5, 3);
                TempBlocks.Group g = plugin.tempBlocks().place(cells, plugin.settings().block("ice-wall", Material.PACKED_ICE), 120, 0, gp.team);
                if (g.blocks.isEmpty()) return false;
                Fx.cast(p.getLocation(), Color.fromRGB(0xBFEFFF), Sound.BLOCK_GLASS_PLACE);
                Random rnd = new Random();
                int total = g.blocks.size();
                g.onTick = gg -> {
                    int left = gg.expireAt - now();
                    // 後半3秒で少しずつ溶けて穴が開く
                    if (left < 60 && left % 6 == 0 && !gg.blocks.isEmpty() && gg.blocks.size() > total * left / 60.0) {
                        Block b = gg.blocks.get(rnd.nextInt(gg.blocks.size()));
                        plugin.tempBlocks().removeBlock(b);
                        Fx.sound(b.getLocation(), Sound.BLOCK_GLASS_BREAK, 0.6f, 1.5f);
                    }
                };
                return true;
            }
        });

        r.add(new Skill(plugin, "smoke_arrow", "煙矢", 16, Skill.Kind.ARROW, Material.GUNPOWDER, "着弾点に5秒の煙。中にいる人は外から見えにくい") {
            @Override
            public void onImpact(GamePlayer gp, Impact imp) {
                Location c = imp.location().clone();
                Fx.sound(c, Sound.BLOCK_FIRE_EXTINGUISH, 1.5f, 0.7f);
                repeat(3, 100, t -> {
                    for (int i = 0; i < 6; i++) {
                        c.getWorld().spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, c.clone().add(rnd(3.2), 0.3 + Math.random() * 2.8, rnd(3.2)), 1, 0.4, 0.4, 0.4, 0.005, null, true);
                    }
                    c.getWorld().spawnParticle(Particle.LARGE_SMOKE, c.clone().add(0, 1.4, 0), 30, 2, 1.2, 2, 0.01, null, true);
                    for (GamePlayer in : game().aliveNear(c, 3.6, null)) {
                        plugin.postFx().pulse(in.player(), io.github.savamiso2.bowconquest.hud.PostFx.SMOKE, 6);
                    }
                });
            }
        });

        r.add(new Skill(plugin, "scaffold_arrow", "足場矢", 14, Skill.Kind.ARROW, Material.SCAFFOLDING, "刺さった壁に2ブロックの足場を8秒作る。新しい高所になる") {
            @Override
            public void onImpact(GamePlayer gp, Impact imp) {
                if (imp.block() == null || imp.face() == null) return;
                BlockFace f = imp.face();
                List<Block> cells = new ArrayList<>();
                Block first = imp.block().getRelative(f);
                cells.add(first);
                if (f == BlockFace.UP || f == BlockFace.DOWN) {
                    cells.add(first.getRelative(BlockFace.UP));
                } else {
                    // 壁から突き出す2マスの足場
                    cells.add(first.getRelative(f));
                }
                var g = plugin.tempBlocks().place(cells, plugin.settings().block("scaffold", Material.BAMBOO_PLANKS), 160, 0, gp.team);
                if (!g.blocks.isEmpty()) Fx.sound(first.getLocation(), Sound.BLOCK_BAMBOO_WOOD_PLACE, 1.2f, 1f);
            }
        });

        r.add(new Skill(plugin, "vine_curtain", "蔓のカーテン", 16, Skill.Kind.INSTANT, Material.VINE, "通れるが向こうが見えない葉っぱの幕を張る") {
            @Override
            public boolean cast(GamePlayer gp, Player p) {
                BlockFace f = cardinal(p);
                Location base = p.getLocation().getBlock().getRelative(f, 3).getLocation();
                base = dropToGround(base.add(0, 1, 0));
                boolean alongX = f == BlockFace.NORTH || f == BlockFace.SOUTH;
                float sx = alongX ? 5f : 0.15f, sz = alongX ? 0.15f : 5f;
                Location spawnAt = base.clone().add(0.5, 0, 0.5);
                BlockDisplay d = p.getWorld().spawn(spawnAt, BlockDisplay.class, e -> {
                    e.setBlock(Material.AZALEA_LEAVES.createBlockData());
                    e.setPersistent(false);
                    e.setTransformation(new Transformation(new Vector3f(-sx / 2, 0, -sz / 2), new AxisAngle4f(),
                            new Vector3f(sx, 3.2f, sz), new AxisAngle4f()));
                });
                Fx.cast(p.getLocation(), Color.fromRGB(0x4E9A3E), Sound.BLOCK_AZALEA_LEAVES_PLACE);
                repeat(5, 120, t -> Fx.burst(spawnAt.clone().add(0, 1.5, 0), Particle.FALLING_SPORE_BLOSSOM, 4, 1.2, 0), d::remove);
                return true;
            }
        });
    }

    private static double rnd(double r) {
        return (Math.random() * 2 - 1) * r;
    }
}

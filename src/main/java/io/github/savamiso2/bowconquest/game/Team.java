package io.github.savamiso2.bowconquest.game;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Material;

public enum Team {
    RED("赤", NamedTextColor.RED, Color.fromRGB(0xE5484D), BossBar.Color.RED, Material.RED_WOOL),
    BLUE("青", NamedTextColor.BLUE, Color.fromRGB(0x3E8EF7), BossBar.Color.BLUE, Material.BLUE_WOOL);

    public final String label;
    public final NamedTextColor text;
    public final Color color;
    public final BossBar.Color bar;
    public final Material icon;

    Team(String label, NamedTextColor text, Color color, BossBar.Color bar, Material icon) {
        this.label = label;
        this.text = text;
        this.color = color;
        this.bar = bar;
        this.icon = icon;
    }

    public Team other() {
        return this == RED ? BLUE : RED;
    }

    /** 点対称マップでの向き。赤は -X 側、青は +X 側。 */
    public int side() {
        return this == RED ? -1 : 1;
    }
}

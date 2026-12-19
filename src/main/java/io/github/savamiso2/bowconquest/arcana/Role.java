package io.github.savamiso2.bowconquest.arcana;

import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;

/** 役割と役割色（突撃赤 / 狙撃紫 / 偵察黄 / 防衛青 / 支援緑）。 */
public enum Role {
    ASSAULT("突撃", TextColor.color(0xE5484D), Material.RED_STAINED_GLASS_PANE),
    SNIPER("狙撃", TextColor.color(0x9B6BF2), Material.PURPLE_STAINED_GLASS_PANE),
    RECON("偵察", TextColor.color(0xF5C542), Material.YELLOW_STAINED_GLASS_PANE),
    DEFENSE("防衛", TextColor.color(0x3E8EF7), Material.BLUE_STAINED_GLASS_PANE),
    SUPPORT("支援", TextColor.color(0x46C46E), Material.LIME_STAINED_GLASS_PANE);

    public final String label;
    public final TextColor color;
    public final Material pane;

    Role(String label, TextColor color, Material pane) {
        this.label = label;
        this.color = color;
        this.pane = pane;
    }
}

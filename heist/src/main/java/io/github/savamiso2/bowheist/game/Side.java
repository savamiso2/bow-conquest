package io.github.savamiso2.bowheist.game;

import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;

public enum Side {
    RED("赤", TextColor.color(0xE2595E), NamedTextColor.RED),
    BLUE("青", TextColor.color(0x4F9BE8), NamedTextColor.BLUE);

    public final String label;
    public final TextColor color;
    public final NamedTextColor named;

    Side(String label, TextColor color, NamedTextColor named) {
        this.label = label;
        this.color = color;
        this.named = named;
    }

    public Side other() {
        return this == RED ? BLUE : RED;
    }
}

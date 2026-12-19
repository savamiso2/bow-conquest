package io.github.savamiso2.bowconquest.util;

import org.bukkit.NamespacedKey;
import org.bukkit.plugin.Plugin;

/** PDC のキー。矢に「誰が・どの強さで・どのスキルで」撃ったかを持たせる。 */
public final class Keys {
    public static NamespacedKey ARROW_FORCE, ARROW_SKILL, ARROW_ULT, ARROW_FIXED_DAMAGE, ARROW_SNIPER, ARROW_PIERCE, GAME_ITEM,
            ARROW_BONUS, ARROW_CONTRACT, ARROW_BURN, ARROW_THUNDER, ARROW_CARD, ARROW_BOUNCED;

    private Keys() {}

    public static void init(Plugin plugin) {
        ARROW_FORCE = new NamespacedKey(plugin, "arrow_force");
        ARROW_SKILL = new NamespacedKey(plugin, "arrow_skill");
        ARROW_ULT = new NamespacedKey(plugin, "arrow_ult");
        ARROW_FIXED_DAMAGE = new NamespacedKey(plugin, "arrow_fixed_damage");
        ARROW_SNIPER = new NamespacedKey(plugin, "arrow_sniper");
        ARROW_PIERCE = new NamespacedKey(plugin, "arrow_pierce");
        GAME_ITEM = new NamespacedKey(plugin, "game_item");
        ARROW_BONUS = new NamespacedKey(plugin, "arrow_bonus");
        ARROW_CONTRACT = new NamespacedKey(plugin, "arrow_contract");
        ARROW_BURN = new NamespacedKey(plugin, "arrow_burn");
        ARROW_THUNDER = new NamespacedKey(plugin, "arrow_thunder");
        ARROW_CARD = new NamespacedKey(plugin, "arrow_card");
        ARROW_BOUNCED = new NamespacedKey(plugin, "arrow_bounced");
    }
}

package io.github.savamiso2.bowheist.hud;

import io.github.savamiso2.bowheist.loot.BigType;
import org.bukkit.Location;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;

/** リソースパックに入れた録音の効果音（tools/build_sounds.py）。電子音やチャイムは使わない。 */
public final class Sfx {
    private Sfx() {}

    /** その場所で鳴らす（近くの全員に聞こえる）。 */
    public static void at(Location l, String id, double volume, double pitch) {
        l.getWorld().playSound(l, "bowheist:" + id, SoundCategory.PLAYERS, (float) volume, (float) pitch);
    }

    /** その人だけに鳴らす。 */
    public static void to(Player p, String id, double volume, double pitch) {
        p.playSound(p, "bowheist:" + id, SoundCategory.PLAYERS, (float) volume, (float) pitch);
    }

    /** 素材で音が変わる物（hit / bump / slam / break）。 */
    public static void loot(Location l, String what, BigType t, double volume, double pitch) {
        String kind = switch (t) {
            case BARREL, HARP, SHIP, CLOCK, PAINTING, GLOBE, CHEST, THRONE -> "wood";
            case POT, EGG, ORB -> "pot";
            case BUST, COFFIN, DRAGON_SKULL, HEAD -> "stone";
            default -> "metal";
        };
        at(l, what + "_" + kind, volume, pitch);
    }
}

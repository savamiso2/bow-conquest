package io.github.savamiso2.bowheist;

import net.kyori.adventure.key.Key;
import org.bukkit.NamespacedKey;

/** PDC のキーとモデルのキー。 */
public final class K {
    private K() {}
    public static final String NS = "bowheist";
    public static final NamespacedKey TYPE = new NamespacedKey(NS, "type");
    public static final NamespacedKey VALUE = new NamespacedKey(NS, "value");
    public static final NamespacedKey COUNT = new NamespacedKey(NS, "count");
    public static final NamespacedKey LABEL = new NamespacedKey(NS, "label");
    public static final NamespacedKey BAG = new NamespacedKey(NS, "bag");
    public static final NamespacedKey UI = new NamespacedKey(NS, "ui");
    public static final NamespacedKey ARROW = new NamespacedKey(NS, "arrow");
    public static final NamespacedKey FORCE = new NamespacedKey(NS, "force");
    public static final NamespacedKey MOB = new NamespacedKey(NS, "mob");
    public static final NamespacedKey ENTITY = new NamespacedKey(NS, "entity");

    public static Key model(String path) {
        return Key.key(NS, path);
    }
}

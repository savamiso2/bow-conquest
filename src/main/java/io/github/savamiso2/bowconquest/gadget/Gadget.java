package io.github.savamiso2.bowconquest.gadget;

import io.github.savamiso2.bowconquest.game.Team;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.util.BoundingBox;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * 置き物（跳躍パッド、見張り石、補給箱、旗など）。矢を hp 本当てると壊れる。
 * 見た目はディスプレイエンティティ。models.enabled なら gadget/<type> のアイテムモデルを使う。
 */
public final class Gadget {
    public final String type;
    public final UUID owner;
    public final Team team;
    public final Location location;
    public final BoundingBox box;
    public int hp;
    public int expireAt;
    public int age;
    public boolean dead;
    public final List<Entity> visuals = new ArrayList<>();
    /** 毎 tick。 */
    public Consumer<Gadget> onTick;
    /** 矢で壊されたとき。 */
    public Runnable onBroken;
    /** 消えるとき（壊された・時間切れ・試合終了すべて）。 */
    public Runnable onRemove;
    public int lastTrigger = -10000;

    public Gadget(String type, UUID owner, Team team, Location location, BoundingBox box, int hp, int expireAt) {
        this.type = type;
        this.owner = owner;
        this.team = team;
        this.location = location;
        this.box = box;
        this.hp = hp;
        this.expireAt = expireAt;
    }
}

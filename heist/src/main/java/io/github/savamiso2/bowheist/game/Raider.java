package io.github.savamiso2.bowheist.game;

import io.github.savamiso2.bowheist.loot.BigLoot;
import io.github.savamiso2.bowheist.loot.LootType;
import io.github.savamiso2.bowheist.pouch.Pouch;
import io.github.savamiso2.bowheist.pouch.PouchItem;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.UUID;

/** 試合に出ている1人。 */
public final class Raider {
    public enum State { INSIDE, EXTRACTED, DEAD, WAITING }

    public final UUID id;
    public Side side;
    public State state = State.WAITING;
    public final Pouch pouch = new Pouch();
    public LootType arrow = LootType.ARROW;
    public BigLoot carrying;
    public int carryTick;
    public int respawnAt = -1;
    public int extractTicks;
    /** ポーチ画面で選んでいるもの。 */
    public PouchItem selected;
    public boolean pouchExpanded;
    public int banked;       // この試合で持ち帰った合計
    public int kills, deaths;
    public int lastFullMsg;

    public Raider(UUID id, Side side) {
        this.id = id;
        this.side = side;
    }

    public Player player() {
        return Bukkit.getPlayer(id);
    }

    public boolean inside() {
        return state == State.INSIDE;
    }
}

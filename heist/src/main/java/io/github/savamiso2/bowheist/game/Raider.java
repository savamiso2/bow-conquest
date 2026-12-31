package io.github.savamiso2.bowheist.game;

import io.github.savamiso2.bowheist.loot.BigLoot;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 試合に出ている1人。 */
public final class Raider {
    /** ALIVE: 動ける / HEAD: スニークで自分から頭になっている / DOWN: 倒れて頭になっている / WAITING: ラウンドの外。 */
    public enum State { ALIVE, HEAD, DOWN, WAITING }

    /** 普通の矢は無限。MAG 本撃つとリロード。 */
    public static final int MAG = 6, MAX_SHARDS = 8;

    public final UUID id;
    public Side side;
    public State state = State.WAITING;
    public BigLoot carrying;
    public int carryTick;
    /** 最後に右クリックした tick（右クリックで出る腕振りを掴みと取り違えないため）。 */
    public int lastUse = -100;
    /** 投げた tick（直後に弓を引き始めないため）。 */
    public int throwTick = -100;
    /** 切断矢で手が外れた後、この tick まで掴めない。 */
    public int grabLockUntil = -100;

    public int normal = MAG;
    /** リロードが終わる tick（-1 ならリロードしていない）。 */
    public int reloadUntil = -1;
    public final Map<Arrow, Integer> special = new EnumMap<>(Arrow.class);
    /** 装備選択で選んだ特殊矢（2つまで）。 */
    public final List<Arrow> loadout = new ArrayList<>(List.of(Arrow.IMPACT, Arrow.CUT));
    public Arrow arrow = Arrow.NORMAL;
    /** この tick まで、選んだ矢の名前を画面に出す。 */
    int nameUntil = -1;
    /** 最後に体力が減った tick と、直前の体力（自然回復用）。 */
    public int hurtAt;
    public double lastHealth;
    /** 拾った破片の価値（1つずつ）。 */
    public final List<Integer> shards = new ArrayList<>();
    /** 宝の雨で拾った金貨の合計。欠片と違って、いくらでも持てる。 */
    public int coins;
    /** 金貨の音を最後に鳴らした tick（続けて拾っても重ならないように）。 */
    int coinTick = -100;
    /** 頭になっている間（HEAD・DOWN）の頭。 */
    public BigLoot head;
    /** 最後に頭になった・戻った tick と、最後に跳ねた tick。 */
    public int tuckTick = -100, hopTick = -100;
    /** 頭になっている間の、頭の中心から目までの高さ。 */
    double eyeLift;
    /** 頭になった場所と、離しても体に戻れなくなった時刻（戻れるなら -1）。 */
    org.bukkit.Location tuckedAt;
    int stuckSince = -1;
    /** 生きている間に最後に立っていた陸と、倒れた頭が水に浮き始めた時刻（浮いていなければ -1）。 */
    org.bukkit.Location dryAt;
    int floatSince = -1;
    /** 倒れた頭で最後に転がった tick。 */
    int crawlTick = -100;
    /** 最後に走っていた時刻、頭になる前に走っていたか、体に戻ってから走りをつなぐ期限。 */
    int ranTick = -100, runUntil = -1;
    boolean ran;
    /** 本人の画面に自分の頭を出しているか。 */
    boolean seesHead;
    /** 前の tick にスニークしていたかと、その時の場所。 */
    public boolean sneaking;
    public org.bukkit.Location lastAt;
    /** 頭になった直後、この tick までは元の体にも矢が当たる（矢を見てからスニークで避けられないように）。 */
    int bodyUntil = -100;
    /** 前の tick に押していたキーと、つかまれて暴れた量。 */
    int keys;
    double struggle;
    public int downTick;

    public int banked;       // この試合で運び込んだ合計
    public int kills, deaths;
    public int lastFullMsg;

    public Raider(UUID id, Side side) {
        this.id = id;
        this.side = side;
    }

    public Player player() {
        return Bukkit.getPlayer(id);
    }

    public boolean alive() {
        return state == State.ALIVE;
    }

    public int count(Arrow a) {
        return a == Arrow.NORMAL ? normal : special.getOrDefault(a, 0);
    }

    public void take(Arrow a) {
        if (a == Arrow.NORMAL) normal = Math.max(0, normal - 1);
        else special.put(a, Math.max(0, special.getOrDefault(a, 0) - 1));
    }

    /** 欠片と金貨を空にする。 */
    public void emptyBag() {
        shards.clear();
        coins = 0;
    }

    public int shardValue() {
        int v = coins;
        for (int s : shards) v += s;
        return v;
    }

    /** 特殊矢を全部戻す（ラウンド開始時と、敵を倒した時）。 */
    public void refillSpecials() {
        special.clear();
        for (Arrow a : loadout) special.put(a, 2);
    }

    /** ラウンド開始・復活時の持ち物。特殊矢は、復活では戻さない。 */
    public void refill(boolean specials) {
        normal = MAG;
        reloadUntil = -1;
        if (specials) refillSpecials();
        if (count(arrow) == 0) arrow = Arrow.NORMAL;
    }
}

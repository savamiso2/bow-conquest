package io.github.savamiso2.bowconquest.game;

import io.github.savamiso2.bowconquest.arcana.Arcana;
import io.github.savamiso2.bowconquest.skill.Skill;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.UUID;

/** 試合中の1人分の状態。時間はすべて GameManager の tick で持つ。 */
public final class GamePlayer {
    public enum State { PICKING, ALIVE, DEAD }

    public final UUID id;
    public final String name;
    public Team team;
    public Arcana arcana;
    public State state = State.PICKING;

    public double ult;
    public final int[] cooldownUntil = new int[2];
    public final int[] cooldownTotal = new int[2];

    /** 次の矢に乗るスキル（矢系スキル・矢系ウルト）。 */
    public Skill armed;
    public boolean armedIsUlt;
    public int armedSlot = -1;

    public int lockUntil;        // この tick までは弓を引けない
    public int invulnUntil;
    public int respawnAt;
    public String spawnChoice;   // "base" / 拠点名 / "flag"
    public UUID lastAttacker;
    public int lastAttackedTick;
    public int rootedUntil;
    public double damageReduction;
    public int damageReductionUntil;
    public int rallyUntil;
    public int sniperUntil;
    public int lightShots;
    public int lightUntil;
    public UUID trackTarget;
    public int trackUntil;
    public int listenUntil;
    public int refillCounter;
    public double captureCarry;  // ウルトの端数
    /** ホットバーのスキル表示の最後の状態（描き直しの判定用） */
    public final String[] slotState = new String[3];
    public boolean wasInBase;

    public int kills, deaths, captures;
    public double damageDealt;

    public GamePlayer(Player p, Team team) {
        this.id = p.getUniqueId();
        this.name = p.getName();
        this.team = team;
    }

    public Player player() {
        return Bukkit.getPlayer(id);
    }

    public boolean alive() {
        return state == State.ALIVE;
    }

    public void resetLife() {
        armed = null;
        armedIsUlt = false;
        armedSlot = -1;
        lockUntil = 0;
        rootedUntil = 0;
        damageReductionUntil = 0;
        rallyUntil = 0;
        sniperUntil = 0;
        lightShots = 0;
        lightUntil = 0;
        listenUntil = 0;
        trackUntil = 0;
        lastAttacker = null;
        refillCounter = 0;
        java.util.Arrays.fill(slotState, null);
    }
}

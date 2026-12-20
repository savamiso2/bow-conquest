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
    public int sniperUntil;      // スコープ表示（隠者のウルト溜め中）
    public UUID trackTarget;
    public int trackUntil;
    public UUID rootedBy;
    public double hangY = Double.NaN; // 吊り罠で宙に止める高さ

    // ---- スキル v2 ----
    /** 残りチャージ数（-1 は満タン扱い）。 */
    public final int[] charges = {-1, -1};
    public double shield;
    public int shieldUntil;
    public int unstoppableUntil;
    public int ultActiveUntil;   // ウルト効果中（HUDの円を満タン表示）
    public int ultRecastUntil;   // この間はFでウルトの2段目
    public int runTicks;
    public boolean freeFull;     // 戦車: 次の1発をフルチャージ扱い
    public int freeFullUntil;
    public int contractShots;    // 悪魔: 血の契約の残り
    public int crouchTicks;      // 隠者: しゃがみ時間
    public boolean freeArrow;    // 魔術師: 次の1発は矢を使わない
    public org.bukkit.Location recallLoc;
    public int recallUntil;
    public UUID moonMarkBy;
    public int moonMarkUntil;
    public Team starMarkTeam;
    public int starMarkUntil;
    public int antiHealUntil;
    public int foolCard = -1;    // 愚者: 運試しの矢（-1 なし / 0 遅く / 1 光る / 2 吹き飛ぶ）
    public boolean airJump;
    public int doubleJumpUntil;
    public boolean shieldUp;     // 皇帝: 王の盾を構えている
    public int shieldUpUntil;
    public int shieldBlocked;
    public int emperorBonus;
    public int burnUntil;
    public UUID burnBy;
    public UUID tetherWith;
    public int tetherUntil;
    public org.bukkit.Location deathLoc;
    public int deathTick = -100000;
    /** 3秒ぶんの位置と体力（運命の輪の巻き戻し）。5tickごと。 */
    public final java.util.ArrayDeque<Object[]> history = new java.util.ArrayDeque<>();
    public int refillCounter;
    public double captureCarry;  // ウルトの端数
    /** ホットバーのスキル表示の最後の状態（描き直しの判定用） */
    public final String[] slotState = new String[3];
    public boolean wasInBase;

    public int kills, deaths, assists, captures;
    /** 最近このプレイヤーに当てた人と tick（アシスト判定）。 */
    public final java.util.Map<UUID, Integer> hitBy = new java.util.HashMap<>();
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
        sniperUntil = 0;
        trackUntil = 0;
        rootedBy = null;
        hangY = Double.NaN;
        charges[0] = charges[1] = -1;
        shield = 0;
        shieldUntil = unstoppableUntil = ultActiveUntil = ultRecastUntil = 0;
        runTicks = 0;
        freeFull = false;
        contractShots = 0;
        crouchTicks = 0;
        freeArrow = false;
        recallLoc = null;
        moonMarkBy = null;
        starMarkTeam = null;
        antiHealUntil = 0;
        foolCard = -1;
        airJump = false;
        doubleJumpUntil = 0;
        shieldUp = false;
        shieldBlocked = emperorBonus = 0;
        burnUntil = 0;
        tetherWith = null;
        history.clear();
        lastAttacker = null;
        refillCounter = 0;
        java.util.Arrays.fill(slotState, null);
    }
}

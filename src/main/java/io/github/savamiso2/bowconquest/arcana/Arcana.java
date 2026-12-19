package io.github.savamiso2.bowconquest.arcana;

import org.bukkit.Material;

import java.util.Locale;

/**
 * タロット大アルカナのキャラ。スキル1（左クリック）、スキル2（Q）、ウルト（F）の固定セット。
 * スキルIDは skill/SkillRegistry に登録されたもの。
 */
public enum Arcana {
    CHARIOT("VII", "戦車", Role.ASSAULT, "step", "smoke_arrow", "all_out_charge", Material.MINECART,
            "前進と勝利。煙に紛れて拠点へ一番乗りする先陣"),
    DEVIL("XV", "悪魔", Role.ASSAULT, "grapple_arrow", "pull_arrow", "blast_arrow", Material.IRON_CHAIN,
            "束縛。敵を遮蔽から引きずり出す"),
    TOWER("XVI", "塔", Role.ASSAULT, "sprint", "flash_arrow", "thunder_arrow", Material.LIGHTNING_ROD,
            "塔を打つ落雷。閃光で目を潰して走り込む"),
    HERMIT("IX", "隠者", Role.SNIPER, "silent_arrow", "scaffold_arrow", "sniper_stance", Material.LANTERN,
            "孤独と静けさ。音もなく撃つ遠距離の専門家"),
    MAGICIAN("I", "魔術師", Role.SNIPER, "pierce_arrow", "decoy", "triple_light", Material.BLAZE_ROD,
            "技と幻術。囮で気を引き、壁越しに射抜く"),
    STAR("XVII", "星", Role.SNIPER, "glide", "jump_pad", "arrow_rain", Material.NETHER_STAR,
            "降り注ぐ星。空から撃ち下ろす"),
    HIGH_PRIESTESS("II", "女教皇", Role.RECON, "seeker_arrow", "tripwire", "hawk_eye", Material.ENDER_EYE,
            "隠された知識。敵の居場所を味方に伝える"),
    MOON("XVIII", "月", Role.RECON, "track", "vine_curtain", "clairvoyance", Material.SPIDER_EYE,
            "影と不安。一度当てた相手を逃さない"),
    FOOL("0", "愚者", Role.RECON, "listen", "hawk_release", "tailwind", Material.FEATHER,
            "風まかせの旅人。風を読み、味方の矢を運ぶ"),
    EMPEROR("IV", "皇帝", Role.DEFENSE, "shield_wall", "guard_ring", "iron_fortress", Material.SHIELD,
            "安定と支配。拠点に居座る壁役"),
    HANGED_MAN("XII", "吊るされた男", Role.DEFENSE, "snare", "ice_wall", "frost_field", Material.COBWEB,
            "吊るされた男、停止。敵の足を止める"),
    JUSTICE("XI", "正義", Role.DEFENSE, "watchstone", "capture_jammer", "lockdown", Material.LODESTONE,
            "裁きと均衡。拠点を取らせない番人"),
    TEMPERANCE("XIV", "節制", Role.SUPPORT, "first_aid", "supply_box", "full_resupply", Material.HONEY_BOTTLE,
            "癒しと分配。矢と体力で前線を支える"),
    SUN("XIX", "太陽", Role.SUPPORT, "rally", "forward_flag", "war_banner", Material.SUNFLOWER,
            "活力と勝利。味方を鼓舞して拠点を取る"),
    WHEEL_OF_FORTUNE("X", "運命の輪", Role.SUPPORT, "knockback_arrow", "gravity_orb", "maelstrom", Material.CLOCK,
            "回る運命の輪。敵を動かして味方に撃たせる");

    public final String numeral;
    public final String displayName;
    public final Role role;
    public final String skill1, skill2, ult;
    public final Material icon;
    public final String flavor;

    Arcana(String numeral, String displayName, Role role, String skill1, String skill2, String ult, Material icon, String flavor) {
        this.numeral = numeral;
        this.displayName = displayName;
        this.role = role;
        this.skill1 = skill1;
        this.skill2 = skill2;
        this.ult = ult;
        this.icon = icon;
        this.flavor = flavor;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String title() {
        return numeral + " " + displayName;
    }

    public static Arcana byInput(String s) {
        for (Arcana a : values()) {
            if (a.id().equalsIgnoreCase(s) || a.displayName.equals(s) || a.numeral.equalsIgnoreCase(s)) return a;
        }
        return null;
    }
}

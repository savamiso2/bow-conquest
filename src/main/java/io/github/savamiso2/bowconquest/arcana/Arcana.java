package io.github.savamiso2.bowconquest.arcana;

import org.bukkit.Material;

import java.util.Locale;

/**
 * タロット大アルカナのキャラ。スキル1（左クリック）、スキル2（Q）、ウルト（F）の固定セット。
 * スキルIDは skill/SkillRegistry に登録されたもの。
 */
public enum Arcana {
    CHARIOT("VII", "戦車", Role.ASSAULT, "lunge", "iron_hide", "triumph", Material.MINECART,
            "突っ込んで崩す", "轍", "2秒以上走り続けると、次の1発がフルチャージ扱いになる"),
    DEVIL("XV", "悪魔", Role.ASSAULT, "chain_arrow", "blood_pact", "hell_pact", Material.IRON_CHAIN,
            "捕まえて逃がさない", "渇き", "体力が半分以下の敵に当てると1回復"),
    TOWER("XVI", "塔", Role.ASSAULT, "bounce_flash", "collapse", "judgement", Material.LIGHTNING_ROD,
            "崩して落とす", "避雷針", "高いところから撃った矢はダメージ+1"),
    HERMIT("IX", "隠者", Role.SNIPER, "hookshot", "lantern_trap", "lone_shot", Material.LANTERN,
            "見つからずに撃つ", "静寂", "1.5秒しゃがむと、索敵系スキルに映らなくなる"),
    MAGICIAN("I", "魔術師", Role.SNIPER, "phantom", "phase", "kaleidoscope", Material.BLAZE_ROD,
            "だまして射抜く", "手品", "スキルを使った直後の1発は矢を消費しない"),
    STAR("XVII", "星", Role.SNIPER, "star_leap", "star_mark", "meteor_shower", Material.NETHER_STAR,
            "空から降らせる", "星屑", "空中にいる間、矢が少し速く飛ぶ"),
    HIGH_PRIESTESS("II", "女教皇", Role.RECON, "sonar_arrow", "scan_eye", "beast_hunt", Material.ENDER_EYE,
            "見抜いて伝える", "予知", "自分を撃った敵は2秒光る"),
    MOON("XVIII", "月", Role.RECON, "hunter_mark", "shadow_walk", "new_moon", Material.SPIDER_EYE,
            "闇に紛れて狩る", "獲物", "最後に当てた敵の足跡が見え続ける"),
    FOOL("0", "愚者", Role.RECON, "gust", "fortune_arrow", "departure_wind", Material.FEATHER,
            "風まかせでかき回す", "身軽", "空中でもう1回ジャンプできる"),
    EMPEROR("IV", "皇帝", Role.DEFENSE, "royal_shield", "edict_stake", "royal_castle", Material.SHIELD,
            "受け止めて返す", "威光", "拠点の中にいると被ダメージ-1"),
    HANGED_MAN("XII", "吊るされた男", Role.DEFENSE, "hang_trap", "ice_wall", "time_stop", Material.COBWEB,
            "止めて固める", "逆さの視点", "自分が足止めした敵へのダメージ+1"),
    JUSTICE("XI", "正義", Role.DEFENSE, "verdict_arrow", "scales", "sanctuary", Material.LODESTONE,
            "入れ替えて裁く", "均衡", "拠点で人数が負けているとき、被ダメージ-1"),
    TEMPERANCE("XIV", "節制", Role.SUPPORT, "heal_arrow", "tonic", "revive", Material.HONEY_BOTTLE,
            "矢で癒やす", "調合", "味方を回復すると自分も1回復"),
    SUN("XIX", "太陽", Role.SUPPORT, "march_banner", "sunspot", "scorching", Material.SUNFLOWER,
            "当てて味方を照らす", "日輪", "敵に矢を当てると、周りの味方が1回復する"),
    WHEEL_OF_FORTUNE("X", "運命の輪", Role.SUPPORT, "gravity_orb", "rewind", "fate_wheel", Material.CLOCK,
            "巻き戻して動かす", "回転", "ウルトを使うと、スキルのクールダウンがすべて戻る");

    public final String numeral;
    public final String displayName;
    public final Role role;
    public final String skill1, skill2, ult;
    public final Material icon;
    public final String flavor;
    public final String passiveName, passiveText;

    Arcana(String numeral, String displayName, Role role, String skill1, String skill2, String ult, Material icon, String flavor, String passiveName, String passiveText) {
        this.numeral = numeral;
        this.displayName = displayName;
        this.role = role;
        this.skill1 = skill1;
        this.skill2 = skill2;
        this.ult = ult;
        this.icon = icon;
        this.flavor = flavor;
        this.passiveName = passiveName;
        this.passiveText = passiveText;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** タロットの番号（ローマ数字を数に直したもの、愚者は0）。 */
    public int number() {
        if (numeral.equals("0")) return 0;
        int v = 0;
        for (int i = 0; i < numeral.length(); i++) {
            int x = roman(numeral.charAt(i));
            v += i + 1 < numeral.length() && roman(numeral.charAt(i + 1)) > x ? -x : x;
        }
        return v;
    }

    private static int roman(char c) {
        return switch (c) { case 'I' -> 1; case 'V' -> 5; case 'X' -> 10; default -> 0; };
    }

    /** 番号順に並べた全キャラ（キャラ選択の並び）。 */
    public static java.util.List<Arcana> byNumber() {
        java.util.List<Arcana> l = new java.util.ArrayList<>(java.util.List.of(values()));
        l.sort(java.util.Comparator.comparingInt(Arcana::number));
        return l;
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

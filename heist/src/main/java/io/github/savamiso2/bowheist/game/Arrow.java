package io.github.savamiso2.bowheist.game;

/** 矢の種類。NORMAL 以外は装備選択で2種類選ぶ特殊矢。 */
public enum Arrow {
    NORMAL("arrow", "普通の矢", "普通の矢。戦利品に当たると押す"),
    IMPACT("arrow_impact", "衝撃矢", "戦利品を普通の矢の5倍の強さで押し出す。人には半分のダメージ"),
    PULL("arrow_pull", "牽引矢", "戦利品を撃った人の方へ引き寄せる"),
    CUT("arrow_cut", "切断矢", "運んでいる人に当てると手が外れ、1.5秒掴めない"),
    PIN("arrow_pin", "固定矢", "戦利品を4秒その場に止める（その間は搬入も進まない）"),
    SMOKE("arrow_smoke", "煙矢", "当たった所に煙を出す");

    public final String id, name, desc;

    Arrow(String id, String name, String desc) {
        this.id = id;
        this.name = name;
        this.desc = desc;
    }

    public static Arrow byId(String id) {
        for (Arrow a : values()) if (a.id.equals(id)) return a;
        return NORMAL;
    }

    public static final Arrow[] SPECIAL = {IMPACT, PULL, CUT, PIN, SMOKE};
}

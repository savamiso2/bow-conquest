package io.github.savamiso2.bowheist.hud;

/** tools/hud_art.py が書き出す。手で直さない。 */
final class HudGlyphs {
    private HudGlyphs() {}

    static final int BASE = 0xE000;
    /** 文字ごとの送り幅（px）。 */
    static final int[] ADV = {91, 65, 29, 201, 161, 91, 25, 43, 121, 49, 37, 49, 11, 7, 11, 11, 10, 11, 10, 9, 11, 10, 6, 11, 5, 10, 11, 7, 11, 11, 10, 11, 10, 9, 11, 10, 6, 11, 5, 10, 11, 7, 11, 11, 10, 11, 10, 9, 11, 10, 6, 11, 5, 10, 9, 7, 9, 9, 9, 10, 9, 8, 9, 8, 5, 10, 5, 8, 9, 7, 9, 9, 9, 10, 9, 8, 9, 8, 5, 10, 5, 8, 9, 7, 9, 9, 9, 10, 9, 8, 9, 8, 5, 10, 5, 8, 9, 7, 9, 9, 9, 10, 9, 8, 9, 8, 5, 10, 5, 8, 9, 9, 35, 35, 27, 44, 17, 17, 17, 17, 17, 17, 17, 17, 17, 17, 17, 17, 17, 17, 17, 17, 17, 17, 17, 17, 17, 17, 17, 17, 16};

    /** 数字の並び。 */
    static final String ORDER = "0123456789:/,m";
    static final String PLATE = "\uE000";
    static final String CLOCK = "\uE001";
    static final String DIAL = "\uE002";
    static final String STRIP = "\uE003";
    static final String SHADE = "\uE004";
    static final String HP = "\uE005";
    static final String TILE = "\uE006";
    static final String TICKS = "\uE007";
    static final String VALUE = "\uE008";
    static final String CREW = "\uE009";
    static final String FALLEN = "\uE00A";
    static final String SHARDS = "\uE00B";
    static final String NUM_TOP = "\uE00C\uE00D\uE00E\uE00F\uE010\uE011\uE012\uE013\uE014\uE015\uE016\uE017\uE018\uE019";
    static final String NUM_LOW = "\uE01A\uE01B\uE01C\uE01D\uE01E\uE01F\uE020\uE021\uE022\uE023\uE024\uE025\uE026\uE027";
    static final String NUM_VALUE = "\uE028\uE029\uE02A\uE02B\uE02C\uE02D\uE02E\uE02F\uE030\uE031\uE032\uE033\uE034\uE035";
    static final String NUM_DIAL = "\uE036\uE037\uE038\uE039\uE03A\uE03B\uE03C\uE03D\uE03E\uE03F\uE040\uE041\uE042\uE043";
    static final String NUM_TILE = "\uE044\uE045\uE046\uE047\uE048\uE049\uE04A\uE04B\uE04C\uE04D\uE04E\uE04F\uE050\uE051";
    static final String NUM_SHARD = "\uE052\uE053\uE054\uE055\uE056\uE057\uE058\uE059\uE05A\uE05B\uE05C\uE05D\uE05E\uE05F";
    static final String NUM_FOOT = "\uE060\uE061\uE062\uE063\uE064\uE065\uE066\uE067\uE068\uE069\uE06A\uE06B\uE06C\uE06D";
    static final String TEAM = "\uE06E\uE06F";
    static final String WORDS = "\uE070\uE071\uE072\uE073";
    static final String ICON_TILE = "\uE074\uE075\uE076\uE077\uE078\uE079\uE07A\uE07B";
    static final String ICON_FOOT = "\uE07C\uE07D\uE07E\uE07F\uE080\uE081\uE082\uE083";
    static final String ICON_SHARD = "\uE084\uE085\uE086\uE087\uE088\uE089\uE08A\uE08B";
    static final String SKULL = "\uE08C";
}

package io.github.savamiso2.bowheist.hud;

/** tools/hud_art.py が書き出す。手で直さない。 */
final class HudGlyphs {
    private HudGlyphs() {}

    static final int BASE = 0xE000;
    /** 文字ごとの送り幅（px）。 */
    static final int[] ADV = {211, 183, 183, 183, 63, 39, 6, 6, 6, 8, 12, 8, 2, 3, 5, 9, 17, 33, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 5, 8, 8, 8, 8, 8, 8, 8, 8, 8, 8, 5, 8, 8, 8, 8, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 2, 14, 14, 14, 14, 14, 14, 14, 14, 14, 14, 14, 14, 14, 14, 14, 14, 8, 8, 8, 8, 8, 8, 8, 8, 8, 8, 5, 8, 8, 8, 8, 4, 4, 26, 56, 12, 6, 6, 6, 6, 6, 6, 6, 10, 12, 5, 5, 6, 6, 6, 2, 3, 5, 9, 17, 33, 2, 3, 5, 9, 17, 33, 8, 8, 8, 8, 8, 8, 8, 8, 8, 8, 5, 8, 8, 8, 8, 4, 4};

    /** 数字の並び。 */
    static final String ORDER = "0123456789,mx+-:.", CLOCK_ORDER = "0123456789:";
    static final String TOP = "\uE000";
    static final String BAND = "\uE001";
    static final String BAND_CARRY = "\uE002";
    static final String BAND_DOWN = "\uE003";
    static final String TAG = "\uE004\uE005";
    static final String PIPS = "\uE006\uE007\uE008";
    static final String LEAD = "\uE009";
    static final String TOP_COIN = "\uE00A";
    static final String GATE = "\uE00B";
    static final String GATE_FILL = "\uE00C\uE00D\uE00E\uE00F\uE010\uE011";
    static final String NUM_CLOCK = "\uE012\uE013\uE014\uE015\uE016\uE017\uE018\uE019\uE01A\uE01B\uE01C";
    static final String NUM_MONEY = "\uE01D\uE01E\uE01F\uE020\uE021\uE022\uE023\uE024\uE025\uE026\uE027\uE028\uE029\uE02A\uE02B\uE02C\uE02D";
    static final String NUM_GATE = "\uE02E\uE02F\uE030\uE031\uE032\uE033\uE034\uE035\uE036\uE037\uE038";
    static final String COMPASS = "\uE039\uE03A\uE03B\uE03C\uE03D\uE03E\uE03F\uE040\uE041\uE042\uE043\uE044\uE045\uE046\uE047\uE048";
    static final String NUM_TAG = "\uE049\uE04A\uE04B\uE04C\uE04D\uE04E\uE04F\uE050\uE051\uE052\uE053\uE054\uE055\uE056\uE057\uE058\uE059";
    static final String CHOSEN = "\uE05A\uE05B\uE05C";
    static final String ARROWS = "\uE05D\uE05E\uE05F\uE060\uE061\uE062\uE063";
    static final String SKULL = "\uE064";
    static final String LOW_COIN = "\uE065";
    static final String PERSON = "\uE066\uE067";
    static final String LIVES = "\uE068\uE069\uE06A";
    static final String FILL7 = "\uE06B\uE06C\uE06D\uE06E\uE06F\uE070";
    static final String FILL4 = "\uE071\uE072\uE073\uE074\uE075\uE076";
    static final String NUM_LOW = "\uE077\uE078\uE079\uE07A\uE07B\uE07C\uE07D\uE07E\uE07F\uE080\uE081\uE082\uE083\uE084\uE085\uE086\uE087";
}

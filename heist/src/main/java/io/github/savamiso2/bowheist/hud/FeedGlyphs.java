package io.github.savamiso2.bowheist.hud;

/** tools/feed_art.py が書き出す。手で直さない。 */
final class FeedGlyphs {
    private FeedGlyphs() {}

    /** 文字ごとの送り幅（px）。 */
    static final int[] ADV = {5, 5, 2, 3, 5, 9, 17, 33, 65, 5, 5, 2, 3, 5, 9, 17, 33, 65, 12, 10, 10, 12, 8, 11, 7, 5, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 5, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 5, 6, 6, 5, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 4, 4, 7, 7, 3, 8, 9, 8, 9, 8, 8, 8, 7, 9, 8, 9, 9, 8, 9, 9, 9, 9, 9};

    static final String ASCII_ORDER = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz_-.,*? ", JP_ORDER = "いがしたっにまりチムー入口搬移赤開青";
    static final String PLATE = "\uE000\uE001\uE002\uE003\uE004\uE005\uE006\uE007\uE008";
    static final String OWN = "\uE009\uE00A\uE00B\uE00C\uE00D\uE00E\uE00F\uE010\uE011";
    static final String ICON = "\uE012\uE013\uE014\uE015\uE016\uE017";
    static final String ASCII = "\uE018\uE019\uE01A\uE01B\uE01C\uE01D\uE01E\uE01F\uE020\uE021\uE022\uE023\uE024\uE025\uE026\uE027\uE028\uE029\uE02A\uE02B\uE02C\uE02D\uE02E\uE02F\uE030\uE031\uE032\uE033\uE034\uE035\uE036\uE037\uE038\uE039\uE03A\uE03B\uE03C\uE03D\uE03E\uE03F\uE040\uE041\uE042\uE043\uE044\uE045\uE046\uE047\uE048\uE049\uE04A\uE04B\uE04C\uE04D\uE04E\uE04F\uE050\uE051\uE052\uE053\uE054\uE055\uE056\uE057\uE058\uE059\uE05A\uE05B\uE05C";
    static final String JP = "\uE05D\uE05E\uE05F\uE060\uE061\uE062\uE063\uE064\uE065\uE066\uE067\uE068\uE069\uE06A\uE06B\uE06C\uE06D\uE06E";
    static final String OPEN_TEXT = "搬入口が開いた";
    static final String MOVED_TEXT = "搬入口が移った";
    static final String RED_JOIN_TEXT = "赤チームに入りました";
    static final String BLUE_JOIN_TEXT = "青チームに入りました";
}

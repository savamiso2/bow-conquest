package io.github.savamiso2.bowheist.hud;

/** tools/feed_art.py が書き出す。手で直さない。 */
final class FeedGlyphs {
    private FeedGlyphs() {}

    /** 文字ごとの送り幅（px）。 */
    static final int[] ADV = {4, 4, 2, 3, 5, 9, 17, 33, 4, 4, 2, 3, 5, 9, 17, 33, 8, 16, 13, 16, 15, 16, 7, 5, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 5, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 5, 6, 6, 5, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 4, 4, 7, 7, 3, 8, 9, 8, 6, 8, 8, 9, 9, 8, 9, 8, 9, 9, 8, 9, 8, 7, 8, 9, 8, 8, 8, 8, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 8, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 8, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9};

    static final String ASCII_ORDER = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz_-.,*? ", JP_ORDER = "いがきくさしそたっなにのばまみもりるれウドラン了付代倒像儀入冑冠出利卵口古君品地型壊壺子宝帆座庫復戦振搬新時棺模樽欠活片玉王球琴甲画移竜竪箱終絵聖胸船計酒金鈴開頭骨黄";
    static final String PLATE = "\uE000\uE001\uE002\uE003\uE004\uE005\uE006\uE007";
    static final String OWN = "\uE008\uE009\uE00A\uE00B\uE00C\uE00D\uE00E\uE00F";
    static final String EDGE = "\uE010";
    static final String ICON = "\uE011\uE012\uE013\uE014\uE015";
    static final String ASCII = "\uE016\uE017\uE018\uE019\uE01A\uE01B\uE01C\uE01D\uE01E\uE01F\uE020\uE021\uE022\uE023\uE024\uE025\uE026\uE027\uE028\uE029\uE02A\uE02B\uE02C\uE02D\uE02E\uE02F\uE030\uE031\uE032\uE033\uE034\uE035\uE036\uE037\uE038\uE039\uE03A\uE03B\uE03C\uE03D\uE03E\uE03F\uE040\uE041\uE042\uE043\uE044\uE045\uE046\uE047\uE048\uE049\uE04A\uE04B\uE04C\uE04D\uE04E\uE04F\uE050\uE051\uE052\uE053\uE054\uE055\uE056\uE057\uE058\uE059\uE05A";
    static final String JP = "\uE05B\uE05C\uE05D\uE05E\uE05F\uE060\uE061\uE062\uE063\uE064\uE065\uE066\uE067\uE068\uE069\uE06A\uE06B\uE06C\uE06D\uE06E\uE06F\uE070\uE071\uE072\uE073\uE074\uE075\uE076\uE077\uE078\uE079\uE07A\uE07B\uE07C\uE07D\uE07E\uE07F\uE080\uE081\uE082\uE083\uE084\uE085\uE086\uE087\uE088\uE089\uE08A\uE08B\uE08C\uE08D\uE08E\uE08F\uE090\uE091\uE092\uE093\uE094\uE095\uE096\uE097\uE098\uE099\uE09A\uE09B\uE09C\uE09D\uE09E\uE09F\uE0A0\uE0A1\uE0A2\uE0A3\uE0A4\uE0A5\uE0A6\uE0A7\uE0A8\uE0A9\uE0AA\uE0AB\uE0AC\uE0AD";

    // お知らせの文（使える字は tools/feed_art.py の PHRASES と戦利品の名前だけ）
    static final String DOWN_TEXT = "が倒れた";
    static final String REVIVED_TEXT = "が復活";
    static final String BROKEN_TEXT = "の頭が壊された";
    static final String SHARDS_TEXT = "欠片";
    static final String OPEN_TEXT = "搬入口が開いた";
    static final String MOVED_TEXT = "搬入口が移った";
    static final String SOON_TEXT = "まもなく搬入口が移る";
    static final String FRESH_TEXT = "新しい戦利品が出た";
    static final String END_TEXT = "ラウンド終了";
}

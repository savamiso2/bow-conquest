package io.github.savamiso2.bowheist.hud;

/** 見出しの絵（文字、枚数、1枚の幅）。tools/hud_art.py が書き出す。手で直さない。 */
enum TitleGlyph {
    COUNT1('\uE000', 1, 40),
    COUNT2('\uE001', 1, 40),
    COUNT3('\uE002', 1, 40),
    COUNT4('\uE003', 1, 40),
    COUNT5('\uE004', 1, 40),
    LOGO_BLINK('\uE005', 2, 80),
    LOGO_DARK('\uE007', 2, 80),
    LOGO_GONE('\uE009', 2, 80),
    LOGO_GRIN('\uE00B', 2, 80),
    LOGO_LEFT('\uE00D', 2, 80),
    LOGO_MAIN('\uE00F', 2, 80),
    LOGO_PEEK('\uE011', 2, 80),
    LOGO_STEAL1('\uE013', 2, 80),
    LOGO_STEAL2('\uE015', 2, 80),
    LOGO_STEAL3('\uE017', 2, 80),
    LOGO_STEAL4('\uE019', 2, 80),
    ROUND1_BLINK('\uE01B', 2, 80),
    ROUND1_DARK('\uE01D', 2, 80),
    ROUND1_LEFT('\uE01F', 2, 80),
    ROUND1_MAIN('\uE021', 2, 80),
    ROUND2_BLINK('\uE023', 2, 80),
    ROUND2_DARK('\uE025', 2, 80),
    ROUND2_LEFT('\uE027', 2, 80),
    ROUND2_MAIN('\uE029', 2, 80),
    ROUND3_BLINK('\uE02B', 2, 80),
    ROUND3_DARK('\uE02D', 2, 80),
    ROUND3_LEFT('\uE02F', 2, 80),
    ROUND3_MAIN('\uE031', 2, 80);

    final char first;
    final int parts, width;

    TitleGlyph(char first, int parts, int width) {
        this.first = first;
        this.parts = parts;
        this.width = width;
    }
}

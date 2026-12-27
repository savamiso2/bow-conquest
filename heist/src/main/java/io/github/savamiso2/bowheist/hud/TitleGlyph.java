package io.github.savamiso2.bowheist.hud;

/** 見出しの絵（文字、枚数、1枚の幅）。tools/hud_art.py が書き出す。手で直さない。 */
enum TitleGlyph {
    BROKEN('\uE000', 1, 103),
    COUNT1('\uE001', 1, 20),
    COUNT2('\uE002', 1, 40),
    COUNT3('\uE003', 1, 41),
    COUNT4('\uE004', 1, 39),
    COUNT5('\uE005', 1, 42),
    DOWN('\uE006', 1, 98),
    LOGO('\uE007', 2, 85),
    LOGO_ARROW('\uE009', 2, 85),
    ROUND1('\uE00B', 1, 122),
    ROUND2('\uE00C', 2, 65),
    ROUND3('\uE00E', 2, 65);

    final char first;
    final int parts, width;

    TitleGlyph(char first, int parts, int width) {
        this.first = first;
        this.parts = parts;
        this.width = width;
    }
}

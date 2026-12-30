"""右上のお知らせの文字（フォント bowheist:feed）と、煙の目印（bowheist:beam に足す1文字）を作る。hud_art.py から呼ばれる。
重ねる順番が変わらないよう、板・絵・字を全部このフォントに入れ、1枚 256x256 に収める。並びと送り幅は hud/FeedGlyphs.java に書き出す。
日本語は、下の PHRASES と戦利品の名前に出てくる字だけを入れる。文を足したら PHRASES に書いて build_pack.py を実行する。"""
import json, os, re
from PIL import Image, ImageDraw, ImageFont
import result_art
from result_art import FONT, GOLD, INK, NS, UNIFONT, letter5x7, pages, rgb

PHRASES = {
    "DOWN": "が倒れた", "REVIVED": "が復活", "BROKEN": "の頭が壊された", "SHARDS": "欠片",
    "OPEN": "搬入口が開いた", "MOVED": "搬入口が移った", "SOON": "まもなく搬入口が移る", "FRESH": "新しい戦利品が出た", "END": "ラウンド終了",
}
HEIGHT = 13


def strip(own):
    """板。左の端・右の端・幅 1〜64 の間。own は自分が関わったお知らせ。"""
    wood = [rgb(c) for c in (("#6b4617", "#54340f", "#3d250b") if own else ("#3a251a", "#2a1a13", "#1f130e"))]
    trim = (GOLD[4], GOLD[3]) if own else (GOLD[2], GOLD[1])

    def dot(y):
        if y in (0, HEIGHT - 1):
            return INK + (255,)
        if y in (1, HEIGHT - 2):
            return trim[0 if y == 1 else 1] + (254,)
        return wood[0 if y < 4 else 1 if y < 9 else 2] + (255,)

    out = []
    for w in (4, 4, 1, 2, 4, 8, 16, 32, 64):
        im = Image.new("RGBA", (w, HEIGHT))
        for y in range(HEIGHT):
            for x in range(w):
                im.putpixel((x, y), dot(y))
        out.append(im)
    for k, im in enumerate(out[:2]):                    # 角を落とした端
        for y in range(HEIGHT):
            for x in range(4):
                e, v = x if k == 0 else 3 - x, min(y, HEIGHT - 1 - y)
                c = dot(y)
                if e + v < 2:
                    c = (0, 0, 0, 0)
                elif e + v == 2 and e < 2 or e == 0:
                    c = INK + (255,)
                elif e == 1 or e + v == 3:
                    c = trim[0 if y < 6 else 1] + (254,)
                im.putpixel((x, y), c)
    return out


def kanji(c):
    m = Image.new("1", (16, 16))
    d = ImageDraw.Draw(m)
    d.fontmode = "1"
    d.text((0, 0), c, font=ImageFont.truetype(UNIFONT, 16), fill=1)
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            if m.getpixel((x, y)):
                im.putpixel((x, y), (255, 255, 255, 255))
    return im


BOW = ["...........", ".kkk.......", ".kwwkk.....", "..kgkwk....", "...kgkwk.kk", "kkkkkkkwkak", "krrssssssaa", "kkkkkkkwkak", "...kgkwk.kk", "..kgkwk....", ".kwwkk....."]
HEART = [".kk...kk.", "kgGk.kggk", "kGgggggdk", "kggggggdk", ".kggggdk.", "..kggdk..", "...kdk...", "....k....", "........."]


def build(root, pack, skull):
    tex = os.path.join(pack, "assets", NS, "textures", "font", "hud")
    art = lambda n: Image.open(os.path.join(root, "hud", n + ".png")).convert("RGBA")
    src = open(os.path.join(root, "src", "main", "java", "io", "github", "savamiso2", "bowheist", "loot", "BigType.java"), encoding="utf8").read()
    loot = re.findall(r'^    [A-Z_]+\("\w+", "([^"]+)"', src, re.M)
    order = "".join(sorted(set("".join(loot) + "".join(PHRASES.values())) - set(FONT)))
    providers, adv, names, code = [], [], {}, [0xE000]

    def sheet(name, images, ascent, half=False):
        cw, ch = max(c.width for c in images), max(c.height for c in images)
        cols = min(len(images), 256 // cw)
        rows = -(-len(images) // cols)
        im, chars = Image.new("RGBA", (cw * cols, ch * rows)), ""
        for i, c in enumerate(images):
            im.paste(c, (i % cols * cw, i // cols * ch))
            box = c.getbbox()
            adv.append(((box[2] + 1) // 2 if half else box[2]) + 1 if box else 3)
            chars += chr(code[0])
            code[0] += 1
        fname = "f_" + name.lower()
        im.save(os.path.join(tex, fname + ".png"))
        grid = [chars[r * cols:r * cols + cols].ljust(cols, "\0") for r in range(rows)]
        providers.append({"type": "bitmap", "file": f"{NS}:font/hud/{fname}.png", "height": ch // 2 if half else ch, "ascent": ascent, "chars": grid})
        names[name] = chars

    y = lambda v: -12 - v           # 2本目のボスバーの行。板の上端は画面の上から41px、行ごとの上下は text.vsh がずらす
    pads = lambda im, h: im if im.height >= h else (lambda n: (n.paste(im, (0, 0)), n)[1])(Image.new("RGBA", (im.width, h)))
    for own, name in ((False, "PLATE"), (True, "OWN")):
        s = strip(own)
        sheet(name, s, y(0))
    sheet("ICON", [pads(i, 11) for i in (
        result_art.pic(BOW, {"k": INK, "w": rgb("#b9793a"), "g": rgb("#7a4a20"), "s": rgb("#e8e0d0"), "r": rgb("#e0584a"), "a": rgb("#ffffff")}),
        skull, result_art.pic(HEART, {"k": INK, "g": rgb("#5fce6e"), "G": rgb("#d4ffd0"), "d": rgb("#2f8a46")}), art("coin").crop(art("coin").getbbox()), art("gate"))], y(1))
    sheet("ASCII", [letter5x7(c) for c in FONT], y(3))
    sheet("JP", [kanji(c) for c in order], y(2), True)
    n = pages(providers, tex)
    if n > 1:
        raise SystemExit(f"feed の字が多すぎて1枚に収まらない: {n}")
    json.dump({"providers": providers}, open(os.path.join(pack, "assets", NS, "font", "feed.json"), "w"), indent=1)
    esc = lambda s: '"' + "".join("\\u%04X" % ord(c) for c in s) + '"'
    out = ["package io.github.savamiso2.bowheist.hud;", "", "/** tools/feed_art.py が書き出す。手で直さない。 */", "final class FeedGlyphs {", "    private FeedGlyphs() {}", "",
           "    /** 文字ごとの送り幅（px）。 */", "    static final int[] ADV = {" + ", ".join(map(str, adv)) + "};", "",
           f'    static final String ASCII_ORDER = "{"".join(FONT)}", JP_ORDER = "{order}";']
    out += [f"    static final String {k} = {esc(v)};" for k, v in names.items()]
    out += ["", "    // お知らせの文（使える字は tools/feed_art.py の PHRASES と戦利品の名前だけ）"]
    out += [f'    static final String {k}_TEXT = "{v}";' for k, v in PHRASES.items()] + ["}", ""]
    open(os.path.join(root, "src", "main", "java", "io", "github", "savamiso2", "bowheist", "hud", "FeedGlyphs.java"), "w", encoding="utf8").write("\n".join(out))

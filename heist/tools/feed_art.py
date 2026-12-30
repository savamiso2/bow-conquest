"""右上のお知らせの文字（フォント bowheist:feed）と、煙の目印（bowheist:beam に足す1文字）を作る。hud_art.py から呼ばれる。
重ねる順番が変わらないよう、板・絵・字を全部このフォントに入れ、1枚 256x256 に収める。並びと送り幅は hud/FeedGlyphs.java に書き出す。
日本語は、下の PHRASES と戦利品の名前に出てくる字だけを入れる。文を足したら PHRASES に書いて build_pack.py を実行する。"""
import json, os, re
from PIL import Image, ImageDraw, ImageFont
import plate_art
from result_art import FONT, NS, UNIFONT, letter5x7, pages

PHRASES = {
    "DOWN": "が倒れた", "REVIVED": "が復活", "BROKEN": "の頭が壊された", "SHARDS": "欠片",
    "OPEN": "搬入口が開いた", "MOVED": "搬入口が移った", "SOON": "まもなく搬入口が移る", "FRESH": "新しい戦利品が出た", "END": "ラウンド終了",
}
HEIGHT = 16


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
    own = plate_art.strip(HEIGHT, plate_art.BLACK, 32)                 # 自分が関わったお知らせ: 上下に金の線
    for im in own:
        for v in (0, HEIGHT - 1):
            for x in range(im.width):
                if im.getpixel((x, v))[3]:
                    im.putpixel((x, v), (255, 206, 66, 255))
    sheet("PLATE", plate_art.strip(HEIGHT, plate_art.BLACK, 32), y(0))
    sheet("OWN", own, y(0))
    edge = Image.new("RGBA", (4 + plate_art.lean(HEIGHT, 0), HEIGHT))    # チームの色の縁（色は text.vsh の tint）
    for v in range(HEIGHT):
        for x in range(4):
            edge.putpixel((x + plate_art.lean(HEIGHT, v), v), (255, 255, 255, 255))
    sheet("EDGE", [edge], y(0))

    def middle(im):
        out = Image.new("RGBA", (16, 16))
        out.paste(im, ((16 - im.width) // 2, (16 - im.height) // 2))
        return out
    gate = art("gate").crop(art("gate").getbbox())
    sheet("ICON", [Image.open(os.path.join(pack, "assets", NS, "textures", "item", "loot", "arrow.png")).convert("RGBA"), middle(skull), plate_art.revive(), plate_art.gold_bar(),
                   middle(gate.resize((gate.width * 2, gate.height * 2), Image.NEAREST))], y(0))
    sheet("ASCII", [letter5x7(c) for c in FONT], y(5))
    sheet("JP", [kanji(c) for c in order], y(4), True)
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

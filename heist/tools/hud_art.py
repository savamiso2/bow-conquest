"""HUD の文字（フォント）を作る。build_pack.py から呼ばれる。
部品（帯・コンパス・ゲージ）は1色の小さい四角を引き伸ばした文字で、中身は tools/shaders/text.fsh が描く。
高さの決まり: ボスバーの行は画面の上から3px、アクションバーの行は画面の下から72px に文字の上端が来る（26.3）。
置き場所の番号・送り幅は hud/HudGlyphs.java に書き出す。"""
import json, os, shutil
from PIL import Image, ImageDraw, ImageFilter, ImageFont

NS = "bowheist"
UNIFONT = "/usr/share/fonts/opentype/unifont/unifont_jp.otf"   # バニラの日本語と同じ字形（赤・青だけ使う）
DIGITS = {
    "0": [".###.", "#...#", "#...#", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."],
    "1": ["...#.", "..##.", ".#.#.", "...#.", "...#.", "...#.", "...#.", "...#.", "...#."],
    "2": [".###.", "#...#", "....#", "....#", "...#.", "..#..", ".#...", "#....", "#####"],
    "3": ["####.", "....#", "....#", "....#", ".###.", "....#", "....#", "....#", "####."],
    "4": ["#...#", "#...#", "#...#", "#...#", "#####", "....#", "....#", "....#", "....#"],
    "5": ["#####", "#....", "#....", "#....", "####.", "....#", "....#", "....#", "####."],
    "6": [".###.", "#....", "#....", "#....", "####.", "#...#", "#...#", "#...#", ".###."],
    "7": ["#####", "....#", "....#", "...#.", "...#.", "..#..", "..#..", "..#..", "..#.."],
    "8": [".###.", "#...#", "#...#", "#...#", ".###.", "#...#", "#...#", "#...#", ".###."],
    "9": [".###.", "#...#", "#...#", "#...#", ".####", "....#", "....#", "....#", ".###."],
    ":": [".....", ".....", "..#..", "..#..", ".....", ".....", "..#..", "..#..", "....."],
    "/": ["....#", "....#", "...#.", "...#.", "..#..", ".#...", ".#...", "#....", "#...."],
    ",": [".....", ".....", ".....", ".....", ".....", ".....", ".....", "..#..", ".#..."],
    "m": [".....", ".....", ".....", ".....", "####.", "#.#.#", "#.#.#", "#.#.#", "#.#.#"],
}
ORDER = "0123456789:/,m"
HEAD = ["....######....", "..##########..", ".############.", ".############.", "##############", "##############", "##..######..##", "##..######..##", "##############",
        "######..######", ".####....####.", "..##########..", "...#.##.##.#..", "...#.##.##.#.."]


def digit(ch, big):
    rows = DIGITS[ch]
    if big:   # 5x9 → 6x12。まっすぐな所だけ伸ばすので線は細いまま
        rows = [rows[i] for i in (0, 1, 1, 2, 3, 4, 5, 5, 6, 7, 7, 8)]
        rows = [r[:3] + (r[2] if ch not in ":,1" else ".") + r[3:] for r in rows]
    h, w = len(rows), len(rows[0])
    slant = (h - 1) // 4
    im = Image.new("RGBA", (w + slant + 2, h + 2))
    for y, r in enumerate(rows):
        for x, c in enumerate(r):
            if c == "#":
                im.putpixel((x + (h - 1 - y) // 4 + 1, y + 1), (255, 255, 255, 255))
    im = outline(im, 1)
    left = im.getbbox()[0]
    return im.crop((left, 0, im.width, im.height))


def outline(im, n):
    """まわりに暗い縁。n は太さ（ドット）。"""
    a = im.getchannel("A")
    o = Image.new("RGBA", im.size)
    o.paste((6, 20, 24, 205), (0, 0), a.filter(ImageFilter.MaxFilter(2 * n + 1)))
    o.paste(im, (0, 0), a)
    return o


def build(root, pack):
    tex, assets = os.path.join(pack, "assets", NS, "textures"), os.path.join(pack, "assets")
    os.makedirs(os.path.join(tex, "font", "hud"), exist_ok=True)
    providers, adv, names, code = [], [], {}, [0xE000]

    def sheet(name, cells, height, ascent, fname):
        """cells を横に並べた1枚。height は表示の高さ、ascent は置く高さ。"""
        cw, ch = max(c.width for c in cells), max(c.height for c in cells)
        im = Image.new("RGBA", (cw * len(cells), ch))
        chars = ""
        for i, c in enumerate(cells):
            im.paste(c, (i * cw, 0))
            right = c.getbbox()[2]
            adv.append(int(0.5 + right * height / ch) + 1)
            chars += chr(code[0])
            code[0] += 1
        im.save(os.path.join(tex, "font", "hud", fname + ".png"))
        providers.append({"type": "bitmap", "file": f"{NS}:font/hud/{fname}.png", "height": height, "ascent": ascent, "chars": [chars]})
        names[name] = chars

    top = lambda y: 10 - y          # ボスバーの行: 画面の上から y px
    low = lambda y: y - 65          # アクションバーの行: 画面の下から y px

    def block(name, w, h, ascent):  # シェーダーが中身を描く四角
        g = next(g for g in range(h, 0, -1) if w % g == 0 and h % g == 0)
        sheet(name, [Image.new("RGBA", (w // g, h // g), (255, 255, 255, 255))], h, ascent, f"block_{w // g}x{h // g}")

    block("PLATE", 90, 18, top(4))
    block("CLOCK", 64, 32, top(2))
    block("DIAL", 28, 28, top(35))
    block("STRIP", 200, 20, top(39))
    block("SHADE", 160, 40, low(40))
    block("HP", 90, 9, low(18))
    block("TILE", 24, 24, low(34))
    block("TICKS", 42, 7, low(17))
    block("VALUE", 120, 6, low(43))
    block("CREW", 48, 12, low(35))
    block("FALLEN", 36, 36, low(62))
    block("SHARDS", 48, 6, low(48))

    big, small = [digit(c, True) for c in ORDER], [digit(c, False) for c in ORDER]
    sheet("NUM_TOP", big, 14, top(5), "num_big")
    sheet("NUM_LOW", big, 14, low(34), "num_big")
    sheet("NUM_VALUE", big, 14, low(60), "num_big")
    sheet("NUM_DIAL", small, 11, top(44), "num_small")
    sheet("NUM_TILE", small, 11, low(21), "num_small")
    sheet("NUM_SHARD", small, 11, low(61), "num_small")
    sheet("NUM_FOOT", small, 11, low(31), "num_small")

    font = ImageFont.truetype(UNIFONT, 16)
    marks = []
    for c in "赤青":
        im = Image.new("RGBA", (17, 17))
        d = ImageDraw.Draw(im)
        d.fontmode = "1"
        bb = font.getbbox(c)
        d.text((-bb[0], -bb[1]), c, font=font, fill=(255, 255, 255, 255))
        marks.append(im)
    # 16px の字を半分の大きさで出す（バニラの日本語と同じ細かさ）
    pad = [Image.new("RGBA", (18, 18)) for _ in marks]
    for p, im in zip(pad, marks):
        p.paste(im, (0, 0))
    sheet("TEAM", pad, 9, top(8), "team")
    # 搬入口の行の決まった言葉。下敷きに重ねるので、同じフォントに絵として入れる
    words = []
    for t in ("移動まで", "開くまで", "搬入口", "次の搬入口"):
        im = Image.new("RGBA", (len(t) * 17 + 4, 20))
        d = ImageDraw.Draw(im)
        d.fontmode = "1"
        for i, c in enumerate(t):
            d.text((2 + i * 17, 2), c, font=font, fill=(255, 255, 255, 255))
        words.append(outline(im, 1))
    sheet("WORDS", words, 10, top(44), "words")

    icons = os.path.join(root, "icons", "item", "loot")
    ids = ["arrow", "arrow_impact", "arrow_pin", "arrow_pull", "arrow_cut", "arrow_smoke", "bandage", "coin"]
    imgs = [Image.open(os.path.join(icons, i + ".png")).convert("RGBA") for i in ids]
    head = Image.new("RGBA", (16, 16))
    for y, r in enumerate(HEAD):
        for x, c in enumerate(r):
            if c == "#":
                head.putpixel((x + 1, y + 1), (241, 226, 189, 255) if y < 11 and x < 11 else (185, 164, 122, 255))
    sheet("ICON_TILE", imgs, 16, low(31), "icons")
    sheet("ICON_FOOT", imgs, 16, low(35), "icons")
    sheet("ICON_SHARD", imgs, 16, low(63), "icons")
    sheet("SKULL", [head], 16, low(53), "skull")

    json.dump({"providers": providers}, open(os.path.join(assets, NS, "font", "ingame.json"), "w"), indent=1)

    # バニラの体力・満腹度・経験値・白いボスバーは消し、持ち物の枠を描き直す
    gui = os.path.join(assets, "minecraft", "textures", "gui", "sprites")

    def sprite(path, im):
        p = os.path.join(gui, path + ".png")
        os.makedirs(os.path.dirname(p), exist_ok=True)
        im.save(p)

    for n in ("white_background", "white_progress"):
        sprite("boss_bar/" + n, Image.new("RGBA", (182, 5)))
    for kind in ("container", "container_hardcore", "vehicle_container", *(k + p for k in ("", "absorbing_", "frozen_", "poisoned_", "withered_", "hardcore_", "absorbing_hardcore_",
                 "frozen_hardcore_", "poisoned_hardcore_", "withered_hardcore_", "vehicle_") for p in ("full", "half"))):
        sprite("hud/heart/" + kind, Image.new("RGBA", (9, 9)))
        if not kind.startswith("vehicle"):
            sprite("hud/heart/" + kind + "_blinking", Image.new("RGBA", (9, 9)))
    for n in ("empty", "full", "half"):
        for s in ("", "_hunger"):
            sprite(f"hud/food_{n}{s}", Image.new("RGBA", (9, 9)))
    for n in ("background", "progress"):
        sprite("hud/experience_bar_" + n, Image.new("RGBA", (182, 5)))
    INK, LINE, GOLD = (7, 23, 27, 190), (241, 226, 189, 70), (246, 192, 78, 255)

    def slots(w, h, n, x0, y0):
        im = Image.new("RGBA", (w, h))
        d = ImageDraw.Draw(im)
        for i in range(n):
            x = x0 + i * 20
            d.rectangle((x + 1, y0 + 1, x + 18, y0 + 18), fill=INK)
            d.line((x + 2, y0 + 19, x + 17, y0 + 19), fill=LINE)
        return im

    sprite("hud/hotbar", slots(182, 22, 9, 1, 1))
    sprite("hud/hotbar_offhand_left", slots(29, 24, 1, 1, 2))
    sprite("hud/hotbar_offhand_right", slots(29, 24, 1, 8, 2))
    sel = Image.new("RGBA", (24, 23))
    d = ImageDraw.Draw(sel)
    d.rectangle((3, 3, 20, 20), fill=(246, 192, 78, 46))
    for x, dx in ((2, 1), (21, -1)):
        for y, dy in ((2, 1), (21, -1)):
            d.line((x, y, x + dx * 5, y), fill=GOLD)
            d.line((x, y, x, y + dy * 5), fill=GOLD)
    d.rectangle((4, 21, 19, 22), fill=GOLD)
    sprite("hud/hotbar_selection", sel)

    core = os.path.join(assets, "minecraft", "shaders", "core")
    os.makedirs(core, exist_ok=True)
    for f in ("text.vsh", "text.fsh"):
        shutil.copyfile(os.path.join(root, "tools", "shaders", f), os.path.join(core, f))

    esc = lambda s: '"' + "".join("\\u%04X" % ord(c) for c in s) + '"'
    out = ["package io.github.savamiso2.bowheist.hud;", "", "/** tools/hud_art.py が書き出す。手で直さない。 */", "final class HudGlyphs {", "    private HudGlyphs() {}", "",
           "    static final int BASE = 0xE000;", "    /** 文字ごとの送り幅（px）。 */", "    static final int[] ADV = {" + ", ".join(map(str, adv)) + "};", "",
           f'    /** 数字の並び。 */', f'    static final String ORDER = "{ORDER}";']
    out += [f"    static final String {k} = {esc(v)};" for k, v in names.items()] + ["}", ""]
    open(os.path.join(root, "src", "main", "java", "io", "github", "savamiso2", "bowheist", "hud", "HudGlyphs.java"), "w", encoding="utf8").write("\n".join(out))

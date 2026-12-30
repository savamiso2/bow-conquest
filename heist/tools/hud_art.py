"""HUD の文字（フォント）を作る。build_pack.py から呼ばれる。
見た目は 0.11.0 から「バニラの部品 + 傾いた黒い板 + 太い数字」（部品は plate_art.py）。
高さの決まり: ボスバーの行は画面の上から3px、アクションバーの行は画面の下から72px に文字の上端が来る（26.3）。
重なる物は1つのフォント（1枚 256x256）に入れる（重ねる順番がテクスチャの切りかえで変わらないように）。板つきの短い文は別のフォント note。送り幅は hud/HudGlyphs.java に書き出す。
不透明度 254 = 光が走る所。動かすのは tools/shaders/text.fsh。"""
import json, os, re, shutil
import feed_art, plate_art, result_art
from PIL import Image

NS = "bowheist"
rgb = lambda h: tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))
INK = rgb("#17100f")
BEAM_PARTS = 10                                   # text.vsh と loot/GrabBeams.java も同じ数
CORNERS = [(0, 0), (0, 1), (1, 1), (1, 0)]        # 文字の板の頂点の順
SKULL = [".kkkkkkk.", "kwwwwwwhk", "kwwwwwwhk", "kwkkwkkhk", "kwkkwkkhk", "khwwkwwhk", ".khhhhhk.", ".kwkwkhk.", "..kkkkk.."]


def check_fonts(assets):
    """1つでもおかしいとフォント全体が文字化けするので、書き出した物を確かめる。"""
    for name in os.listdir(os.path.join(assets, NS, "font")):
        for p in json.load(open(os.path.join(assets, NS, "font", name)))["providers"]:
            if p["type"] != "bitmap":
                continue
            im, rows = Image.open(os.path.join(assets, NS, "textures", p["file"].split(":")[1])), p["chars"]
            w, h = im.width / len(rows[0]), im.height / len(rows)
            if p["ascent"] > p.get("height", 8) or w % 1 or h % 1 or max(w, h) > 256 or len({len(r) for r in rows}) > 1:
                raise SystemExit(f"フォントの設定がおかしい: {name} {p['file']} ascent {p['ascent']} height {p.get('height', 8)} 1文字 {w}x{h}")


def beam_font(tex, assets):
    """掴む線と、狙いの枠の文字。1文字 = 線の1区切りで、2x2 の点の色が中身（loot/GrabBeams.java と text.vsh が読む）。
    線: R = 251（目印）、G = 区切り * 16 + 力 0〜7、B = 角の番号 + 青 4 + 綱引き 8。
    枠: R = 250（目印）、G = 種類 0〜3、B = 角の番号 + 掴んだ 4。煙（game/Smoke.java）: R = 249、B = 角の番号。"""
    im = Image.new("RGBA", (2 * BEAM_PARTS, 2 * 32))
    for row in range(32):
        for part in range(BEAM_PARTS):
            for c, (x, y) in enumerate(CORNERS):
                im.putpixel((part * 2 + x, row * 2 + y), (251, part * 16 + row % 8, c + row // 8 * 4, 255))
    im.save(os.path.join(tex, "font", "beam.png"))
    chars = ["".join(chr(0xE000 + r * BEAM_PARTS + i) for i in range(BEAM_PARTS)) for r in range(32)]
    mark = Image.new("RGBA", (16, 2))
    for i in range(8):
        for c, (x, y) in enumerate(CORNERS):
            mark.putpixel((i * 2 + x, y), (250, i % 4, c + i // 4 * 4, 255))
    mark.save(os.path.join(tex, "font", "mark.png"))
    puff = Image.new("RGBA", (2, 2))
    for c, at in enumerate(CORNERS):
        puff.putpixel(at, (249, 0, c, 255))
    puff.save(os.path.join(tex, "font", "puff.png"))
    json.dump({"providers": [{"type": "bitmap", "file": f"{NS}:font/puff.png", "height": 2, "ascent": 2, "chars": ["\uE300"]},
                             {"type": "bitmap", "file": f"{NS}:font/beam.png", "height": 2, "ascent": 2, "chars": chars},
                             {"type": "bitmap", "file": f"{NS}:font/mark.png", "height": 2, "ascent": 2, "chars": ["".join(chr(0xE200 + i) for i in range(8))]}]},
              open(os.path.join(assets, NS, "font", "beam.json"), "w"), indent=1)


def title_font(root, tex, assets):
    """画面の真ん中に出す見出し（ロゴ・ラウンド・カウントダウン）。絵は heist/hud/title/（描いたスクリプトは tools/title/）。
    サブタイトルとして出すと2倍になるので、半分の大きさで登録する（絵の1点 = 画面の1px）。
    四隅の点は text.vsh が読む: R = 1枚の幅、G = 絵の高さ、B = マスの高さ（4の倍数）+ 角の番号。"""
    src = os.path.join(root, "hud", "title")
    providers, consts, code = [], [], 0xE000
    os.makedirs(os.path.join(tex, "font", "title"), exist_ok=True)
    for name in sorted(os.listdir(src)):
        im = Image.open(os.path.join(src, name)).convert("RGBA")
        parts = 1 if im.width <= 250 else 2
        w, h = -(-im.width // (2 * parts)) * 2, im.height
        ascent = 32 + h // 4                                        # 絵の真ん中が、画面の真ん中から40px上に来る
        cell = -(-max(h + 2, ascent * 2) // 4) * 4
        for i in range(parts):
            c = Image.new("RGBA", (w, cell))
            c.paste(im.crop((i * w, 0, i * w + w, h)), (0, 0))
            for k, (x, y) in enumerate(CORNERS):
                at = (x * (w - 1), y * (cell - 1))
                if c.getpixel(at)[3]:
                    raise SystemExit(f"見出しの角に絵がかかっている: {name}")
                c.putpixel(at, (w, h, cell + k, 1))
            fname = f"title/{name[:-4]}_{i}"
            c.save(os.path.join(tex, "font", fname + ".png"))
            providers.append({"type": "bitmap", "file": f"{NS}:font/{fname}.png", "height": cell // 2, "ascent": ascent, "chars": [chr(code + i)]})
        consts.append(f"    {name[:-4].upper()}('\\u{code:04X}', {parts}, {w // 2})")
        code += parts
    json.dump({"providers": providers}, open(os.path.join(assets, NS, "font", "title.json"), "w"), indent=1)
    out = ["package io.github.savamiso2.bowheist.hud;", "", "/** 見出しの絵（文字、枚数、1枚の幅）。tools/hud_art.py が書き出す。手で直さない。 */", "enum TitleGlyph {", ",\n".join(consts) + ";", "",
           "    final char first;", "    final int parts, width;", "", "    TitleGlyph(char first, int parts, int width) {", "        this.first = first;", "        this.parts = parts;", "        this.width = width;", "    }", "}", ""]
    open(os.path.join(root, "src", "main", "java", "io", "github", "savamiso2", "bowheist", "hud", "TitleGlyph.java"), "w", encoding="utf8").write("\n".join(out))


def mark_corners(assets):
    """HUD の絵の1文字ごとに、四隅の青の下2桁へ角の番号を入れる（text.vsh が読む。見た目には分からない）。"""
    done = set()
    for name in ("ingame", "note", "result", "result_low", "feed"):
        for p in json.load(open(os.path.join(assets, NS, "font", name + ".json")))["providers"]:
            if p["type"] != "bitmap" or p["file"] in done:
                continue
            done.add(p["file"])
            path = os.path.join(assets, NS, "textures", p["file"].split(":")[1])
            im, rows = Image.open(path).convert("RGBA"), p["chars"]
            w, h = im.width // len(rows[0]), im.height // len(rows)
            for x0 in range(0, im.width, w):
                for y0 in range(0, im.height, h):
                    for c, (x, y) in enumerate(CORNERS):
                        at = (x0 + x * (w - 1), y0 + y * (h - 1))
                        r, g, b, a = im.getpixel(at)
                        im.putpixel(at, (r, g, b & 252 | c, a))
            im.save(path)


SOURCES = "src/main/java/io/github/savamiso2/bowheist/"
ITEMS = [None, (226, 40, 52), (255, 140, 40), (80, 150, 255), (70, 205, 90), (190, 190, 200)]       # 矢: 普通・切断・衝撃・固定・牽引・煙


def note_chars(root):
    """板つきの短い文に出る日本語。文は Java の中にあるので、そこから拾う（拾えない字は「?」になる）。"""
    read = lambda f: open(os.path.join(root, SOURCES, f + ".java"), encoding="utf8").read()
    lines = [l for f in ("game/Match", "game/Lobby", "game/PlayerListener", "loot/LootManager") for l in read(f).splitlines()
             if "otice" in l or "Hud.plain" in l or re.search(r'^ *(case \d|default) -> "', l)]
    lines += [l for l in read("hud/Hud").splitlines() if not l.strip().startswith(("*", "//", "/**"))]
    lines += re.findall(r'^    [A-Z_]+\("\w+", "[^"]+"', read("game/Arrow"), re.M) + ['"赤青"']
    return "".join(sorted({c for l in lines for t in re.findall(r'"([^"]*)"', l) for c in t if ord(c) > 126}))


def note_font(root, tex, assets):
    """傾いた板に乗せた短い文（お知らせ・観戦中の案内など）。高さは色の合図（254）でずらす。"""
    order, ascii_ = note_chars(root), "".join(result_art.FONT)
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
        im.save(os.path.join(tex, "font", "hud", f"n_{name.lower()}.png"))
        providers.append({"type": "bitmap", "file": f"{NS}:font/hud/n_{name.lower()}.png", "height": ch // 2 if half else ch, "ascent": ascent,
                          "chars": [chars[r * cols:r * cols + cols].ljust(cols, "\0") for r in range(rows)]})
        names[name] = chars

    sheet("PLATE", plate_art.strip(13, (255, 255, 255), 16), 0)            # 白く描き、色は text.vsh の tint 9 と 10
    sheet("ASCII", [result_art.letter5x7(c) for c in ascii_], -3)
    sheet("JP", [feed_art.kanji(c).crop((1, 0, 16, 16)) for c in order], -2, True)     # 左の1列はいつも空
    if result_art.pages(providers, os.path.join(tex, "font", "hud")) > 1:
        raise SystemExit("板つきの文の字が多すぎて1枚に収まらない")
    json.dump({"providers": providers}, open(os.path.join(assets, NS, "font", "note.json"), "w"), indent=1)
    java(root, "NoteGlyphs", adv, names, f'    static final String ASCII_ORDER = "{ascii_}", JP_ORDER = "{order}";')


def java(root, cls, adv, names, order):
    esc = lambda s: '"' + "".join("\\u%04X" % ord(c) for c in s) + '"'
    out = ["package io.github.savamiso2.bowheist.hud;", "", "/** tools/hud_art.py が書き出す。手で直さない。 */", f"final class {cls} {{", f"    private {cls}() {{}}", "",
           "    /** 文字ごとの送り幅（px）。 */", "    static final int[] ADV = {" + ", ".join(map(str, adv)) + "};", "", order]
    out += [f"    static final String {k} = {esc(v)};" for k, v in names.items()] + ["}", ""]
    open(os.path.join(root, SOURCES, "hud", cls + ".java"), "w", encoding="utf8").write("\n".join(out))


def items():
    """矢6種と金塊。色つきの矢はバニラの効果つきの矢と同じ重ね方。"""
    out = []
    for color in ITEMS:
        if color is None:
            out.append(plate_art.vanilla("arrow"))
            continue
        im, head = plate_art.vanilla("tipped_arrow_base"), plate_art.vanilla("tipped_arrow_head")
        for y in range(16):
            for x in range(16):
                r, g, b, a = head.getpixel((x, y))
                head.putpixel((x, y), (r * color[0] // 255, g * color[1] // 255, b * color[2] // 255, a))
        im.alpha_composite(head)
        out.append(im)
    return out + [plate_art.gold_bar()]


def build(root, pack):
    tex, assets = os.path.join(pack, "assets", NS, "textures"), os.path.join(pack, "assets")
    shutil.rmtree(os.path.join(tex, "font", "hud"), ignore_errors=True)
    os.makedirs(os.path.join(tex, "font", "hud"))
    providers, adv, names, code = [], [], {}, [0xE000]

    def sheet(name, images, ascent):
        """images を横に並べた1枚。ascent は置く高さ。"""
        cw, ch = max(c.width for c in images), max(ascent, *(c.height for c in images))     # ascent が高さを超えるとフォントごと読まれない
        im = Image.new("RGBA", (cw * len(images), ch))
        chars = ""
        for i, c in enumerate(images):
            im.paste(c, (i * cw, 0))
            adv.append(c.getbbox()[2] + 1)
            chars += chr(code[0])
            code[0] += 1
        im.save(os.path.join(tex, "font", "hud", f"h_{name.lower()}.png"))
        providers.append({"type": "bitmap", "file": f"{NS}:font/hud/h_{name.lower()}.png", "height": ch, "ascent": ascent, "chars": [chars]})
        names[name] = chars

    top = lambda y: 10 - y          # 画面の上からの y
    low = lambda y: y - 65          # 画面の下からの y（絵の上端まで）
    white, box = (255, 255, 255), lambda w, h, c: Image.new("RGBA", (w, h), c)
    skull = Image.new("RGBA", (9, 9))
    for y, r in enumerate(SKULL):
        for x, c in enumerate(r):
            if c != ".":
                skull.putpixel((x, y), {"k": INK, "w": rgb("#fbf3e4"), "h": rgb("#c9b89c")}[c] + (255,))
    hotbar = plate_art.vanilla("hotbar")
    slots = Image.new("RGBA", (62, 22))
    slots.paste(hotbar.crop((0, 0, 61, 22)), (0, 0))
    slots.paste(hotbar.crop((181, 0, 182, 22)), (61, 0))
    unit = Image.new("RGBA", (5, 5))                # 距離の「m」
    for y, r in enumerate(("####.", "#.#.#", "#.#.#", "#.#.#", "#.#.#")):
        for x, c in enumerate(r):
            if c == "#":
                unit.putpixel((x, y), white + (255,))
    line = lambda: plate_art.bits(1, lambda y: white)
    gate = plate_art.plate(92, 18, line=3)

    # 上: 得点の板、時計、得点の押し合い（ボスバー）、ラウンドの印、搬入口への矢印
    sheet("SCORE", [plate_art.plate(68, 19, edge=plate_art.RED), plate_art.plate(68, 19, edge=plate_art.BLUE, side="r")], top(2))
    sheet("CLOCK", [plate_art.plate(56, 23)], top(1))
    sheet("NUM_SCORE", plate_art.digits(16), top(6))
    sheet("NUM_CLOCK", plate_art.digits(22), top(4))
    sheet("PUSH", [plate_art.vanilla("blue_progress")], top(25))
    sheet("PUSH_RED", plate_art.bossbar("red_progress") + [plate_art.vanilla("red_progress").crop(c) for c in ((0, 0, 2, 5), (180, 0, 182, 5))], top(25))
    sheet("ROUND", [box(10, 2, (0, 0, 0, 130)), box(10, 2, (170, 164, 160, 255)), box(10, 2, white + (255,))], top(32))
    sheet("GATE", [gate], top(36))
    sheet("NEEDLE", [plate_art.needle(i / 16) for i in range(16)], top(37))
    sheet("NUM_GATE", plate_art.digits(16), top(40))
    sheet("UNIT", [unit], top(46))
    sheet("GATE_LINE", line(), top(55))

    # 下: 矢の手持ち枠、体力、運んでいる物の値段と傷み、倒れた時の板
    sheet("SLOTS", [slots], low(23))
    sheet("SIDE_SLOT", [plate_art.vanilla("hotbar_offhand_right").crop((7, 0, 29, 24))], low(24))
    sheet("CHOSEN", [plate_art.vanilla("hotbar_selection")], low(24))
    sheet("ITEMS", items(), low(20))
    sheet("RELOAD", [box(16, 16, (0, 0, 0, 0)) if n == 0 else (lambda im: (im.paste((255, 255, 255, 127), (0, 16 - n, 16, 16)), im)[1])(box(16, 16, (0, 0, 0, 0))) for n in range(1, 17)], low(20))
    sheet("COUNT", [plate_art.edged(result_art.mask5x7(c), lambda y: white) for c in "0123456789"], low(12))     # 絵の上でも読めるよう、まわり全部に縁
    hearts = [plate_art.vanilla(n) for n in ("container", "full", "half")]
    sheet("HEARTS", hearts, low(35))
    sheet("HEARTS_CARRY", hearts, low(25))
    sheet("PRICE", plate_art.gold(22), low(54))
    sheet("NUGGET", [plate_art.gold_bar()], low(53))
    well = box(90, 5, (20, 14, 18, 255))
    well.paste((70, 56, 60, 255), (1, 1, 89, 4))
    sheet("WEAR", [well], low(34))
    sheet("WEAR_FILL", plate_art.bits(3, lambda y: white if y < 2 else (184, 184, 184)), low(33))
    sheet("PERSON", [(lambda im: (im.crop((0, 0, 4, 8)), im.crop((4, 0, 8, 8))))(Image.open(os.path.join(root, "hud", "person.png")).convert("RGBA"))[i] for i in (0, 1)], low(49))
    sheet("DOWN", [gate], low(36))
    sheet("SKULL", [skull], low(32))
    sheet("HEAD", [skull.resize((18, 18), Image.NEAREST)], low(54))
    sheet("LIVES", [box(6, 6, white + (255,)), box(6, 6, (70, 56, 60, 255))], low(30))
    sheet("NUM_DOWN", plate_art.digits(16), low(32))
    sheet("DOWN_LINE", line(), low(17))
    if result_art.pages(providers, os.path.join(tex, "font", "hud")) > 1:
        raise SystemExit("HUD の絵が多すぎて1枚に収まらない")
    json.dump({"providers": providers}, open(os.path.join(assets, NS, "font", "ingame.json"), "w"), indent=1)
    java(root, "HudGlyphs", adv, names, f'    /** 数字の並び。 */\n    static final String ORDER = "{plate_art.ORDER}";')

    note_font(root, tex, assets)
    result_art.build(root, pack, skull)
    feed_art.build(root, pack, skull)
    beam_font(tex, assets)
    title_font(root, tex, assets)
    mark_corners(assets)
    check_fonts(assets)

    # 白いボスバー・経験値の棒・手持ち枠・ハート・肉は消す（ボスバーは名前だけを使い、枠とハートは自前で真ん中に描く）
    gui = os.path.join(assets, "minecraft", "textures", "gui", "sprites")
    blank = {"boss_bar/white_background": (182, 5), "boss_bar/white_progress": (182, 5), "hud/experience_bar_background": (182, 5),
             "hud/experience_bar_progress": (182, 5), "hud/hotbar": (182, 22), "hud/hotbar_selection": (24, 23)}
    for kind in ("container", "full", "half", "poisoned_full", "poisoned_half", "withered_full", "withered_half", "absorbing_full", "absorbing_half", "frozen_full", "frozen_half"):
        blank["hud/heart/" + kind] = blank["hud/heart/" + kind + "_blinking"] = (9, 9)
    for kind in ("empty", "full", "half"):
        blank["hud/food_" + kind] = blank["hud/food_" + kind + "_hunger"] = (9, 9)
    for n, size in blank.items():
        p = os.path.join(gui, n + ".png")
        os.makedirs(os.path.dirname(p), exist_ok=True)
        Image.new("RGBA", size).save(p)

    core = os.path.join(assets, "minecraft", "shaders", "core")
    os.makedirs(core, exist_ok=True)
    for f in ("text.vsh", "text.fsh"):
        shutil.copyfile(os.path.join(root, "tools", "shaders", f), os.path.join(core, f))

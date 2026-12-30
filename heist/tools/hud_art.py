"""HUD の文字（フォント）を作る。build_pack.py から呼ばれる。
絵の元は heist/hud/（ご主人が選んだ飾り枠のHUD）。下の帯と、上の枠の下に下げる小さな札は、同じ描き方でここで描く。
高さの決まり: ボスバーの行は画面の上から3px、アクションバーの行は画面の下から72px に文字の上端が来る（26.3）。
全部を1つのフォントに入れる（重ねる順番がテクスチャの切りかえで変わらないように）。送り幅は hud/HudGlyphs.java に書き出す。
不透明度 254 = 光が走る所、252 = ゲージの縞が流れる所。動かすのは tools/shaders/text.fsh。"""
import json, os, shutil
import feed_art, result_art
from PIL import Image

NS = "bowheist"
rgb = lambda h: tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))
INK = rgb("#17100f")
GOLD = [rgb(c) for c in ("#5a3413", "#9a5f1c", "#d99a2b", "#ffd75e", "#fff3b0")]
LEATHER = [rgb(c) for c in ("#2a1912", "#3f271a", "#5b3a24", "#7d5433")]
WELL = rgb("#1b110d")
BEAM_PARTS = 10                                   # text.vsh と loot/GrabBeams.java も同じ数
CORNERS = [(0, 0), (0, 1), (1, 1), (1, 0)]        # 文字の板の頂点の順
SKULL = [".kkkkkkk.", "kwwwwwwhk", "kwwwwwwhk", "kwkkwkkhk", "kwkkwkkhk", "khwwkwwhk", ".khhhhhk.", ".kwkwkhk.", "..kkkkk.."]


def panel(w, h, sections):
    """金の縁と革の帯。sections は (左, 右) のくぼみ。"""
    ext = [(max(0, 3 - min(y, h - 1 - y)), w - 1 - max(0, 3 - min(y, h - 1 - y))) for y in range(h)]
    inside = lambda x, y: 0 <= y < h and ext[y][0] <= x <= ext[y][1]

    def depth(x, y):
        for d in range(1, 4):
            for j in range(-d, d + 1):
                for i in range(-d, d + 1):
                    if abs(i) + abs(j) <= d and not inside(x + i, y + j):
                        return d - 1
        return 3

    im = Image.new("RGBA", (w, h))
    for y in range(h):
        for x in range(w):
            if not inside(x, y):
                continue
            d = depth(x, y)
            if d == 0:
                c = INK + (255,)
            elif d == 1:
                c = GOLD[2 if y < 8 else 1] + (254,)
            elif d == 2:
                c = GOLD[0] + (255,)
            else:
                c = LEATHER[2 if y < 5 else 1 if y < 12 else 0]
                if (x * 7 + y * 11) % 23 == 0:
                    c = LEATHER[3 if y < 5 else 2]
                c += (255,)
            im.putpixel((x, y), c)
    for a, b in sections:
        for y in range(3, h - 3):
            for x in range(a, b + 1):
                im.putpixel((x, y), (INK if y == 3 or x == a else LEATHER[3] if y == h - 4 or x == b else WELL) + (255,))
    for x in (3, w - 4):
        for y, c in ((7, 4), (8, 3), (9, 1)):
            im.putpixel((x, y), GOLD[c] + (254,))
    return im


def chosen(w, h):
    """選んでいる矢の下敷き。"""
    im = Image.new("RGBA", (w, h), rgb("#4a3010") + (255,))
    for x in range(w):
        im.putpixel((x, 0), GOLD[1] + (255,))
        im.putpixel((x, h - 1), GOLD[3] + (255,))
    return im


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
    for name in ("ingame", "result", "result_low", "feed"):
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


def build(root, pack):
    art = os.path.join(root, "hud")
    tex, assets = os.path.join(pack, "assets", NS, "textures"), os.path.join(pack, "assets")
    os.makedirs(os.path.join(tex, "font", "hud"), exist_ok=True)
    providers, adv, names, code = [], [], {}, [0xE000]

    def cells(name, n=1):
        im = Image.open(os.path.join(art, name + ".png")).convert("RGBA")
        w = im.width // n
        return [im.crop((i * w, 0, i * w + w, im.height)) for i in range(n)]

    def sheet(name, images, ascent, fname):
        """images を横に並べた1枚。ascent は置く高さ。"""
        cw, ch = max(c.width for c in images), max(ascent, *(c.height for c in images))     # ascent が高さを超えるとフォントごと読まれない
        im = Image.new("RGBA", (cw * len(images), ch))
        chars = ""
        for i, c in enumerate(images):
            im.paste(c, (i * cw, 0))
            adv.append(c.getbbox()[2] + 1)
            chars += chr(code[0])
            code[0] += 1
        im.save(os.path.join(tex, "font", "hud", fname + ".png"))
        providers.append({"type": "bitmap", "file": f"{NS}:font/hud/{fname}.png", "height": ch, "ascent": ascent, "chars": [chars]})
        names[name] = chars

    top = lambda y: 8 - y           # 上の枠の中の y。枠は画面の上から2px
    low = lambda y: -45 - y         # 下の帯の中の y。帯は手持ち枠のあった所（画面の下から20px）
    tag = lambda y: top(37 + y)     # 上の枠の下に下げる札（搬入口の向き）

    mid = cells("mid", 15)
    colon = Image.new("RGBA", (7, 9))
    for y in (1, 2, 3, 4, 5, 6, 7):
        for x in range(3):
            colon.putpixel((x, y), (255, 255, 255, 255) if x == 1 and y in (2, 3, 5, 6) else (20, 14, 14, 255))
    mid.append(colon)
    dot = Image.new("RGBA", (7, 9))
    for y in (6, 7, 8):
        for x in range(3):
            dot.putpixel((x, y), (255, 255, 255, 255) if (x, y) == (1, 7) else (20, 14, 14, 255))
    mid.append(dot)
    skull = Image.new("RGBA", (9, 9))
    for y, r in enumerate(SKULL):
        for x, c in enumerate(r):
            if c != ".":
                skull.putpixel((x, y), {"k": INK, "w": rgb("#fbf3e4"), "h": rgb("#c9b89c")}[c] + (255,))

    sheet("TOP", cells("top"), top(0), "top")
    sheet("BAND", [panel(182, 17, [(5, 61), (66, 122), (127, 176)])], low(0), "band")
    sheet("BAND_CARRY", [panel(182, 17, [(5, 61), (66, 176)])], low(0), "band_carry")
    sheet("BAND_DOWN", [panel(182, 17, [(5, 45), (50, 135), (140, 176)])], low(0), "band_down")
    sheet("TAG", [panel(62, 17, [(5, 56)]), panel(38, 17, [(5, 32)])], tag(0), "tag")

    sheet("PIPS", cells("pips", 3), top(3), "pips")
    sheet("LEAD", cells("lead"), top(2), "lead")
    sheet("TOP_COIN", cells("coin"), top(9), "coin")
    sheet("GATE", cells("gate"), top(24), "gate")
    sheet("GATE_FILL", cells("fill4", 6), top(25), "fill4")
    sheet("NUM_CLOCK", cells("big", 11), top(9), "big")
    sheet("NUM_MONEY", mid, top(10), "mid")
    sheet("NUM_GATE", cells("small", 11), top(24), "small")
    sheet("COMPASS", cells("compass", 16), tag(2), "compass")
    sheet("NUM_TAG", mid, tag(4), "mid")

    sheet("CHOSEN", [chosen(25, 9), chosen(55, 9), chosen(11, 9)], low(4), "chosen")
    sheet("ARROWS", cells("arrows", 7), low(3), "arrows")
    sheet("SKULL", [skull], low(4), "skull")
    sheet("LOW_COIN", cells("coin"), low(3), "coin")
    sheet("PERSON", cells("person", 2), low(4), "person")
    sheet("LIVES", cells("pips", 3), low(6), "pips")
    sheet("FILL7", cells("fill7", 6), low(5), "fill7")
    sheet("FILL4", cells("fill4", 6), low(6), "fill4")
    sheet("NUM_LOW", mid, low(4), "mid")

    json.dump({"providers": providers}, open(os.path.join(assets, NS, "font", "ingame.json"), "w"), indent=1)

    result_art.build(root, pack, panel, skull)
    feed_art.build(root, pack, skull)
    beam_font(tex, assets)
    title_font(root, tex, assets)
    mark_corners(assets)
    check_fonts(assets)

    # 白いボスバー・経験値の棒・手持ち枠は消す（ボスバーは名前だけを使う）
    gui = os.path.join(assets, "minecraft", "textures", "gui", "sprites")
    for n, h in (("boss_bar/white_background", 5), ("boss_bar/white_progress", 5), ("hud/experience_bar_background", 5), ("hud/experience_bar_progress", 5),
                 ("hud/hotbar", 22), ("hud/hotbar_selection", 23)):
        p = os.path.join(gui, n + ".png")
        os.makedirs(os.path.dirname(p), exist_ok=True)
        Image.new("RGBA", (24 if n.endswith("selection") else 182, h)).save(p)

    core = os.path.join(assets, "minecraft", "shaders", "core")
    os.makedirs(core, exist_ok=True)
    for f in ("text.vsh", "text.fsh"):
        shutil.copyfile(os.path.join(root, "tools", "shaders", f), os.path.join(core, f))

    esc = lambda s: '"' + "".join("\\u%04X" % ord(c) for c in s) + '"'
    out = ["package io.github.savamiso2.bowheist.hud;", "", "/** tools/hud_art.py が書き出す。手で直さない。 */", "final class HudGlyphs {", "    private HudGlyphs() {}", "",
           "    static final int BASE = 0xE000;", "    /** 文字ごとの送り幅（px）。 */", "    static final int[] ADV = {" + ", ".join(map(str, adv)) + "};", "",
           '    /** 数字の並び。 */', '    static final String ORDER = "0123456789,mx+-:.", CLOCK_ORDER = "0123456789:";']
    out += [f"    static final String {k} = {esc(v)};" for k, v in names.items()] + ["}", ""]
    open(os.path.join(root, "src", "main", "java", "io", "github", "savamiso2", "bowheist", "hud", "HudGlyphs.java"), "w", encoding="utf8").write("\n".join(out))

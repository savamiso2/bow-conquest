"""結果画面の文字（フォント bowheist:result）を作る。hud_art.py から呼ばれる。
重ねる順番が変わらないよう、重なる物は同じフォントに入れ、1枚 256x256 に収める。上の画面が result、下の帯と山の金額が result_low。
送り幅と並びは hud/ResultGlyphs.java に書き出す。"""
import json, os
import plate_art
from PIL import Image, ImageDraw, ImageFont

NS = "bowheist"
rgb = lambda h: tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))
INK = rgb("#17100f")
GOLD = [rgb(c) for c in ("#5a3413", "#9a5f1c", "#d99a2b", "#ffd75e", "#fff3b0")]
IRON = [rgb(c) for c in ("#1c1a22", "#2a2832", "#3d3a48", "#5d5a6b", "#8d8a9c")]
RED = [rgb(c) for c in ("#43101a", "#7d1c28", "#b63238", "#e0584a", "#ff9a78")]
BLUE = [rgb(c) for c in ("#121f47", "#1d3f85", "#3270c4", "#5fa6ee", "#a9dcff")]
GOTHIC = "/usr/share/fonts/truetype/fonts-japanese-gothic.ttf"        # IPAゴシック（見出し）
UNIFONT = "/usr/share/fonts/opentype/unifont/unifont_jp.otf"       # バニラの日本語と同じ字形（小さい見出し）

# 5x7 の英数字（縦の列ごと、下位ビットが上）。プレイヤー名と板の数字に使う
FONT = {
    "0": "3E5149453E", "1": "00427F4000", "2": "4261514946", "3": "2141454B31", "4": "1814127F10", "5": "2745454539", "6": "3C4A494930",
    "7": "0171090503", "8": "3649494936", "9": "064949291E",
    "A": "7E1111117E", "B": "7F49494936", "C": "3E41414122", "D": "7F4141221C", "E": "7F49494941", "F": "7F09090901", "G": "3E4149497A",
    "H": "7F0808087F", "I": "00417F4100", "J": "2040413F01", "K": "7F08142241", "L": "7F40404040", "M": "7F020C027F", "N": "7F0408107F",
    "O": "3E4141413E", "P": "7F09090906", "Q": "3E4151215E", "R": "7F09192946", "S": "4649494931", "T": "01017F0101", "U": "3F4040403F",
    "V": "1F2040201F", "W": "3F4038403F", "X": "6314081463", "Y": "0708700807", "Z": "6151494543",
    "a": "2054545478", "b": "7F48444438", "c": "3844444420", "d": "384444487F", "e": "3854545418", "f": "087E090102", "g": "0C5252523E",
    "h": "7F08040478", "i": "00447D4000", "j": "2040443D00", "k": "7F10284400", "l": "00417F4000", "m": "7C04180478", "n": "7C08040478",
    "o": "3844444438", "p": "7C14141408", "q": "081414187C", "r": "7C08040408", "s": "4854545420", "t": "043F444020", "u": "3C4040207C",
    "v": "1C2040201C", "w": "3C4030403C", "x": "4428102844", "y": "0C5050503C", "z": "4464544C44",
    "_": "4040404040", "-": "0808080808", ".": "0060600000", ",": "0050300000", "*": "14083E0814", "?": "0201510906", " ": "0000000000",
}


def ribbon(color, mid):
    """勝った側の色の傾いた板。横に伸ばせる。左の端・まん中・右の端。"""
    h, tail = 27, 26
    w = tail * 2 + mid
    im, slope = Image.new("RGBA", (w, h)), lambda y: (h - 1 - y) // 2
    for y in range(h):
        for x in range(slope(y), w - 13 + slope(y)):
            rim = y < 2 or y > h - 3 or x < slope(y) + 3 or x >= w - 16 + slope(y)
            c = plate_art.BLACK if rim else color if y < h * .6 else tuple(int(v * .82) for v in color)
            im.putpixel((x, y), c + ((255,) if rim else (254,)))
    return [im.crop((0, 0, tail, h)), im.crop((tail, 0, tail + mid, h)), im.crop((tail + mid, 0, w, h))]


def outline(mask, paint, corners=True):
    """字に1pxの縁を付ける。paint(x, y) が中の色。"""
    w, h = mask.size
    im = Image.new("RGBA", (w + 2, h + 2))
    for y in range(h):
        for x in range(w):
            if mask.getpixel((x, y)):
                for j in (-1, 0, 1):
                    for i in (-1, 0, 1):
                        if corners or not i or not j:
                            im.putpixel((x + 1 + i, y + 1 + j), INK + (255,))
    for y in range(h):
        for x in range(w):
            if mask.getpixel((x, y)):
                im.putpixel((x + 1, y + 1), paint(x, y) + (255,))
    return im


def letters(chars, size):
    """見出しの字。金の段つき。"""
    font = ImageFont.truetype(GOTHIC, size)
    out = []
    for c in chars:
        m = Image.new("1", (size + 1, size))
        d = ImageDraw.Draw(m)
        d.fontmode = "1"
        d.text((0, 0), c, font=font, fill=1)
        d.text((1, 0), c, font=font, fill=1)
        paint = lambda x, y: GOLD[4] if y < size * 0.36 else GOLD[3] if y < size * 0.68 else GOLD[2]
        out.append(outline(m, paint))
    return out


def word(text):
    """小さい見出し（2倍の細かさで描き、半分の大きさで出す）。"""
    font = ImageFont.truetype(UNIFONT, 16)
    m = Image.new("1", (16 * len(text), 16))
    d = ImageDraw.Draw(m)
    d.fontmode = "1"
    d.text((0, 0), text, font=font, fill=1)
    return outline(m, lambda x, y: (255, 255, 255), False)


def letter5x7(c):
    cols = bytes.fromhex(FONT[c])
    im = Image.new("RGBA", (6, 8))
    dots = [(x, y) for x in range(5) for y in range(7) if cols[x] >> y & 1]
    left = min((x for x, _ in dots), default=0)
    for x, y in dots:
        im.putpixel((x - left + 1, y + 1), INK + (255,))
    for x, y in dots:
        im.putpixel((x - left, y), (255, 255, 255, 255))
    return im


def mask5x7(c):
    cols = bytes.fromhex(FONT[c])
    dots = [(x, y) for x in range(5) for y in range(7) if cols[x] >> y & 1]
    left = min(x for x, _ in dots)
    m = Image.new("L", (max(x for x, _ in dots) - left + 1, 7))
    for x, y in dots:
        m.putpixel((x - left, y), 255)
    return m


def pic(rows, key):
    im = Image.new("RGBA", (len(rows[0]), len(rows)))
    for y, r in enumerate(rows):
        for x, c in enumerate(r):
            if c != ".":
                im.putpixel((x, y), key[c] + (255,))
    return im


def medal(ramp):
    return pic([".kkkkk.", "kdcccbk", "kcddcak", "kcdcbak", "kccbbak", "kbaaaak", ".kkkkk."], {"k": INK, "a": ramp[0], "b": ramp[1], "c": ramp[2], "d": ramp[3]})


def gem(ramp):
    return pic(["...k...", "..kdk..", ".kddck.", "kddccbk", ".kccbk.", "..kbk..", "...k..."], {"k": INK, "b": ramp[1], "c": ramp[3], "d": ramp[4]})


def pages(providers, tex):
    """ゲームと同じ詰め方で並べた時に何枚になるか。"""
    def put(node, w, h):
        if "kids" in node:
            return put(node["kids"][0], w, h) or put(node["kids"][1], w, h)
        if "used" in node or w > node["w"] or h > node["h"]:
            return False
        if (w, h) == (node["w"], node["h"]):
            node["used"] = True
            return True
        a, b = node["w"] - w, node["h"] - h
        node["kids"] = [{"w": w, "h": node["h"]}, {"w": a - 1, "h": node["h"]}] if a > b else [{"w": node["w"], "h": h}, {"w": node["w"], "h": b - 1}]
        return put(node["kids"][0], w, h)

    out = []
    for p in providers:
        im = Image.open(os.path.join(tex, os.path.basename(p["file"])))
        w, h = im.width // len(p["chars"][0]), im.height // len(p["chars"])
        for _ in range(sum(c != "\0" for r in p["chars"] for c in r)):
            if not any(put(g, w, h) for g in out):
                out.append({"w": 256, "h": 256})
                put(out[-1], w, h)
    return len(out)


CROWN = ["k...k...k", "kk.kdk.kk", "kdkkdkkck", "kddcdccbk", "kdccccbbk", "kbbaaabbk", "kkkkkkkkk"]


def build(root, pack, skull):
    tex = os.path.join(pack, "assets", NS, "textures", "font", "hud")
    fonts, adv, names, code = {"result": [], "result_low": []}, [], {}, [0xE000]
    providers = fonts["result"]

    def sheet(name, images, ascent, fname, half=False):
        cw, ch = max(c.width for c in images), max(ascent * (2 if half else 1), *(c.height for c in images))
        im, chars = Image.new("RGBA", (cw * len(images), ch)), ""
        for i, c in enumerate(images):
            im.paste(c, (i * cw, 0))
            box = c.getbbox()
            adv.append((((box[2] + 1) // 2 if half else box[2]) if box else 2) + 1)
            chars += chr(code[0])
            code[0] += 1
        im.save(os.path.join(tex, fname + ".png"))
        providers.append({"type": "bitmap", "file": f"{NS}:font/hud/{fname}.png", "height": ch // 2 if half else ch, "ascent": ascent, "chars": [chars]})
        names[name] = chars

    y = lambda v: 10 - v            # ボスバーの行: 画面の上からのpx
    low = lambda v: -45 - v         # アクションバーの行: 下の帯の中のpx
    nugget = plate_art.gold_bar()
    nugget = nugget.crop(nugget.getbbox())

    # 勝った側の布と見出し
    cloth = [p for c in (plate_art.ALARM, (38, 92, 190), (74, 68, 80)) for p in ribbon(c, 32)]
    sheet("RIBBON", cloth, y(9), "r_ribbon")
    sheet("CROWN", [pic(CROWN, {"k": INK, "a": GOLD[0], "b": GOLD[1], "c": GOLD[3], "d": GOLD[4]})], y(3), "r_crown")
    sheet("TITLE", letters("赤青チームの勝ち引き分け", 17), y(13), "r_title")

    # 合計の板: 左が赤、右が青、下に取り分の棒
    score = Image.new("RGBA", (214, 27))
    score.paste(plate_art.plate(98, 19, edge=plate_art.RED), (0, 0))
    right = plate_art.plate(98, 19, edge=plate_art.BLUE, side="r")
    score.paste(right, (214 - right.width, 0))
    score.paste(plate_art.BLACK + (255,), (6, 20, 208, 27))
    score.paste(plate_art.BLACK + (255,), (95, 0, 119, 21))          # まん中: ラウンドの印の下地
    sheet("SCORE", [score], y(38), "r_score")
    sheet("COIN", [nugget], y(43), "r_coin")
    sheet("GEM", [Image.new("RGBA", (4, 11), c + (255,)) for c in (plate_art.RED, plate_art.BLUE, (90, 82, 92))], y(42), "r_gem")
    sheet("SHARE", [i for n in ("red_progress", "blue_progress") for i in plate_art.bossbar(n)[:6]], y(59), "r_share")
    mid = plate_art.digits(16)
    sheet("NUM", mid, y(42), "r_mid")

    # 順位の板
    board = Image.new("RGBA", (230, 74), plate_art.BLACK + (255,))
    for v in range(16, 71):
        if (v - 16) // 11 % 2 == 0:
            for u in range(5, 225):
                board.putpixel((u, v), (34, 27, 36, 255))
    sheet("BOARD", [board.crop((0, 0, 19, 74)), board.crop((19, 0, 51, 74)), board.crop((211, 0, 230, 74))], y(68), "r_board")
    own = Image.new("RGBA", (32, 11), rgb("#5a3f12") + (255,))
    for u in range(32):
        own.putpixel((u, 10), (255, 206, 66, 255))
    rows = y(84 + 22)               # 3行目。前後の行は色の合図で上下にずらす
    sheet("OWN", [own, own.crop((0, 0, 27, 11))], rows, "r_own")
    silver = [rgb(c) for c in ("#4d5463", "#8791a3", "#c9ced8", "#ffffff")]
    bronze = [rgb(c) for c in ("#4f2413", "#8c4a24", "#c9743a", "#ffb27a")]
    sheet("MEDAL", [medal(GOLD[1:]), medal(silver), medal(bronze)], rows - 2, "r_medal")
    order = "".join(FONT)
    sheet("ASCII", [letter5x7(c) for c in order], rows - 2, "r_ascii")
    sheet("HEAD", [word(t) for t in ("運び込み", "倒した", "倒れた")], y(73), "r_head", True)

    providers = fonts["result_low"]
    # 下の帯: 自分の順位・運び込み・倒した / 倒れた
    sheet("BAND", [plate_art.plate(182, 17)], low(0), "r_band")
    sheet("LOW_COIN", [nugget], low(4), "r_coin")
    sheet("LOW_NUM", mid, low(3), "r_mid")
    sheet("ARROW", [Image.open(os.path.join(root, "hud", "arrows.png")).convert("RGBA").crop((0, 0, 5, 11))], low(3), "r_arrow")
    sheet("SKULL", [skull], low(4), "skull")
    sheet("PLACE", [word("位")], low(4), "r_place", True)

    # 山の上に浮かべる金額（ディスプレイの字）
    sheet("PILE_COIN", [nugget], 9, "r_coin")
    sheet("PILE_NUM", plate_art.gold(16), 10, "r_pile")

    for n, p in fonts.items():
        if pages(p, tex) > 1:
            raise SystemExit(f"{n} の字が多すぎて1枚に収まらない")
        json.dump({"providers": p}, open(os.path.join(pack, "assets", NS, "font", n + ".json"), "w"), indent=1)
    esc = lambda s: '"' + "".join("\\u%04X" % ord(c) for c in s) + '"'
    out = ["package io.github.savamiso2.bowheist.hud;", "", "/** tools/result_art.py が書き出す。手で直さない。 */", "final class ResultGlyphs {", "    private ResultGlyphs() {}", "",
           "    /** 文字ごとの送り幅（px）。 */", "    static final int[] ADV = {" + ", ".join(map(str, adv)) + "};", "",
           f'    static final String ASCII_ORDER = "{order}", TITLE_ORDER = {esc("赤青チームの勝ち引き分け")};']
    out += [f"    static final String {k} = {esc(v)};" for k, v in names.items()] + ["}", ""]
    open(os.path.join(root, "src", "main", "java", "io", "github", "savamiso2", "bowheist", "hud", "ResultGlyphs.java"), "w", encoding="utf8").write("\n".join(out))

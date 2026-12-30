"""画面の表示の部品（0.11.0〜の見た目）: 傾いた黒い板、太い数字、金塊やハートの絵。hud_art / feed_art / result_art が使う。
絵はすべて描き起こし（バニラの画像は使わない）。"""
import math, os
from PIL import Image, ImageDraw

BLACK = (18, 13, 18)
RED, BLUE, ALARM = (232, 62, 58), (66, 132, 240), (188, 34, 44)
AMBER, AMBER_LOW = (255, 214, 72), (240, 160, 36)


def lean(h, y):
    """板の傾き。下から4行ごとに1px右へ。"""
    return (h - 1 - y) // 4


# 金塊（お金）と復活の絵
GOLD_BAR = [
    "......kkkkkk....",
    ".....kdwwcckk...",
    "....kdwcccckbk..",
    "...kdccccckbbk..",
    "..kdccccckbbak..",
    ".kkkkkkkkbbak...",
    ".kccccccbbak....",
    ".kcbbbbbbak.....",
    ".kbbbbaaak......",
    ".kkkkkkkk.......",
]
REVIVE = [
    "..kkkk...kkkk..",
    ".kwwggk.kgggdk.",
    "kwwgggGkGggggdk",
    "kwggggGpGggggdk",
    "kgggggGpGggggdk",
    "kggGGGGpGGGGgdk",
    "kggGpppppppGgdk",
    ".kgGGGGpGGGGdk.",
    "..kgggGpGggdk..",
    "...kggGpGgdk...",
    "....kgGGGdk....",
    ".....kggdk.....",
    "......kdk......",
    ".......k.......",
]


def own(rows, key):
    """ドット絵を 16x16 の真ん中に。"""
    im = Image.new("RGBA", (16, 16))
    for y, r in enumerate(rows):
        for x, c in enumerate(r):
            if c != ".":
                im.putpixel((x, y + (16 - len(rows)) // 2), key[c] + (255,))
    return im


gold_bar = lambda: own(GOLD_BAR, {"k": (52, 26, 12), "a": (176, 96, 24), "b": (226, 146, 36), "c": (255, 206, 66), "d": (255, 232, 130), "w": (255, 250, 214)})
revive = lambda: own(REVIVE, {"k": (12, 40, 24), "d": (38, 140, 78), "g": (82, 214, 120), "G": (28, 110, 62), "p": (255, 255, 255), "w": (208, 255, 208)})


def plate(w, h, color=BLACK, edge=None, side="l", line=None):
    """傾いた板。w は1行の幅。edge はチームの色の縁、line は下に足す線の溝の高さ。"""
    im = Image.new("RGBA", (w + lean(h, 0), h + (line or 0)))
    for y in range(h):
        for x in range(w):
            on = edge and (x < 4 if side == "l" else x >= w - 4)
            im.putpixel((x + lean(h, y), y), (edge if on else color) + (255,))
    for y in range(h, im.height):
        for x in range(w):
            im.putpixel((x, y), color + (255,))
    return im


def strip(h, color, most=64):
    """幅を変えられる板。左の端・右の端・幅 1〜most の間。端の幅は傾きの分だけ。"""
    n = lean(h, 0)
    left, right = Image.new("RGBA", (n, h)), Image.new("RGBA", (n, h))
    for y in range(h):
        for x in range(n):
            (left if x >= lean(h, y) else right).putpixel((x, y), color + (255,))
    out, w = [left, right], 1
    while w <= most:
        out.append(Image.new("RGBA", (w, h), color + (255,)))
        w *= 2
    return out


def bits(h, paint, most=64):
    """ゲージ。幅 1・2・4…most。paint(y) が色。"""
    out, w = [], 1
    while w <= most:
        im = Image.new("RGBA", (w, h))
        for y in range(h):
            for x in range(w):
                im.putpixel((x, y), paint(y) + (255,))
        out.append(im)
        w *= 2
    return out


SHARE = {"red": ((255, 116, 100), RED, RED, (158, 34, 40), BLACK), "blue": ((124, 180, 255), BLUE, BLUE, (36, 78, 166), BLACK)}


def share(team):
    """得点の取り分の棒（高さ5。上に光、下に影と黒い縁）。"""
    return bits(5, lambda y: SHARE[team][y])


def bar_back(w):
    """得点の取り分の棒の、青いほうで埋めた全体。"""
    im = Image.new("RGBA", (w, 5))
    for y in range(5):
        im.paste(SHARE["blue"][y] + (255,), (0, y, w, y + 1))
    return im


HEART = [
    ".kkk.kkk.",
    "kwggkgggk",
    "kwggggggk",
    "kggggggdk",
    "kggggggdk",
    ".kgggddk.",
    "..kgddk..",
    "...kdk...",
    "....k....",
]


def hearts():
    """空・いっぱい・左半分。黒い板に乗せるので、縁は板と同じ黒。"""
    full, void = {"w": (255, 176, 160), "g": RED, "d": (164, 32, 44)}, {"w": (74, 60, 70), "g": (58, 46, 55), "d": (48, 38, 46)}
    out = []
    for key, cut in ((void, 9), (full, 9), (full, 4)):
        im = Image.new("RGBA", (9, 9))
        for y, r in enumerate(HEART):
            for x, c in enumerate(r):
                if c in key and x <= cut:
                    im.putpixel((x, y), key[c] + (255,))
        out.append(im)
    return out


def needle(turn, r=7):
    """向きの矢印（0 が正面、時計回り）。1px の縁つき。"""
    q, n, a = 16, 2 * r + 1, turn * 2 * math.pi
    m = Image.new("L", (n * q, n * q))
    c = n * q / 2
    at = lambda x, y: (c + (x * math.cos(a) - y * math.sin(a)) * q, c + (x * math.sin(a) + y * math.cos(a)) * q)
    ImageDraw.Draw(m).polygon([at(0, -r - .4), at(r * .82, r * .86), at(0, r * .36), at(-r * .82, r * .86)], fill=255)
    return edged(m.resize((n, n), Image.BOX).point(lambda v: 255 if v >= 128 else 0), lambda y: (255, 255, 255))


def edged(mask, paint):
    """字や形に1pxの黒い縁。paint(y) が中の色。"""
    im = Image.new("RGBA", (mask.width + 2, mask.height + 2))
    dots = [(x, y) for y in range(mask.height) for x in range(mask.width) if mask.getpixel((x, y))]
    for x, y in dots:
        for j in (0, 1, 2):
            for i in (0, 1, 2):
                im.putpixel((x + i, y + j), BLACK + (255,))
    for x, y in dots:
        im.putpixel((x + 1, y + 1), paint(y) + (255,))
    return im


# ------------------------------------------------------------ 太い数字

SEG = {"0": "abcdef", "2": "abged", "3": "abgcd", "4": "fgbc", "5": "afgcd", "6": "afgedc", "8": "abcdefg", "9": "abcdfg"}
SIZES = {16: (6, 11, 2, 2), 22: (9, 16, 3, 3)}
ORDER = "0123456789,:"


def digit(c, size):
    w, h, tx, ty = SIZES[size]
    mid, k = (h - ty) // 2, 2 if size == 22 else 1
    if c == "1":
        w = tx + 2
    elif c in ",:":
        w = tx
    m = Image.new("L", (w, h + 2 if c == "," else h))
    dot = lambda x, y, v=255: m.putpixel((x, y), v)

    def box(x, y, a, b):
        for j in range(max(0, y), min(m.height, y + b)):
            for i in range(max(0, x), min(w, x + a)):
                dot(i, j)

    def cut(x, y, dx, dy):
        for a in range(k):
            for b in range(k - a):
                dot(x + dx * a, y + dy * b, 0)

    if c in SEG:
        where = {"a": (0, 0, w, ty), "g": (0, mid, w, ty), "d": (0, h - ty, w, ty), "f": (0, 0, tx, mid + ty),
                 "b": (w - tx, 0, tx, mid + ty), "e": (0, mid, tx, h - mid), "c": (w - tx, mid, tx, h - mid)}
        for s in SEG[c]:
            box(*where[s])
        if c not in "45":
            cut(0, 0, 1, 1)
            cut(w - 1, 0, -1, 1)
        if c not in "24":
            cut(0, h - 1, 1, -1)
            cut(w - 1, h - 1, -1, -1)
        if c in "38":
            for y in range(mid, mid + ty - 1):
                dot(w - 1, y, 0)
                if c == "8":
                    dot(0, y, 0)
        if c == "3":
            for y in range(mid, mid + ty):
                dot(0, y, 0)
        if c == "5":
            cut(w - 1, mid, -1, 1)
        if c == "2":
            cut(0, mid, 1, 1)
    elif c == "1":
        box(w - tx, 0, tx, h)
        box(0, 1 if size < 22 else 2, w - tx, ty)
    elif c == "7":
        box(0, 0, w, ty)
        for y in range(ty, h):
            box(w - tx - round((y - ty) * (w - tx - 1) / (h - ty) * .75), y, tx, 1)
    elif c == ":":
        box(0, h // 4, tx, tx)
        box(0, h - h // 4 - tx, tx, tx)
    else:
        for y in range(h - tx, h + 2):
            box(0, y, tx if y < h else tx - (y - h + 1), 1)
    return m


def digits(size, edge=None):
    """ORDER の順の数字。edge を渡すと黒い縁つきで、edge(y) が中の色。縁つきは隣と1px重ねる。"""
    out = []
    for c in ORDER:
        m = digit(c, size)
        if edge:
            out.append(edged(m, edge))
        else:
            im = Image.new("RGBA", m.size)
            im.paste((255, 255, 255, 255), (0, 0), m)
            out.append(im)
    return out


gold = lambda size: digits(size, lambda y: AMBER if y < SIZES[size][1] * .6 else AMBER_LOW)

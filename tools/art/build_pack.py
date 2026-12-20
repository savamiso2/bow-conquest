"""Builds resourcepack/ and the generated Glyphs.java. Run from tools/art: python3 build_pack.py"""
import json, os, shutil, math
import numpy as np
from PIL import Image
from glyphs import G
from badge import badge, fill_level, VOID, INK, PAPER, MUTED, ROLE, N
from cards import card, E
from catalog import ARCANA, skills
from raster import raster, dilate, erode, hexrgb
import pixfont
from parts import arrow, U, ring, disc, box

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
PACK = os.path.join(ROOT, "resourcepack")
NS = "bowconquest"
A = os.path.join(PACK, "assets", NS)
JAVA = os.path.join(ROOT, "src/main/java/io/github/savamiso2/bowconquest/hud/Glyphs.java")
VAN = "/tmp/van"

TEAM = {"red": ("#e2595e", "#5a1f2c"), "blue": ("#4f9be8", "#1a2f4a")}
YELLOW = "#ffd84a"
NEUTRAL = ("#d8c6b0", INK)

if os.path.exists(PACK):
    shutil.rmtree(PACK)


def w(path, data):
    p = os.path.join(PACK, path)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    if isinstance(data, Image.Image):
        data.save(p)
    elif isinstance(data, (dict, list)):
        with open(p, "w") as f:
            json.dump(data, f, indent=1, ensure_ascii=False)
    else:
        with open(p, "w") as f:
            f.write(data)


# ---------------------------------------------------------------- fonts

def pad_cells(img, n_rows, n_cols, height, ascent):
    """Minecraft rejects bitmap fonts with ascent > height. Add empty rows under each cell instead."""
    ch_h, ch_w = img.height // n_rows, img.width // n_cols
    if ascent <= height:
        return img, height
    scale = height / ch_h
    p = 1
    while not (abs(p * scale - round(p * scale)) < 1e-9 and height + round(p * scale) >= ascent):
        p += 1
    out = Image.new("RGBA", (img.width, (ch_h + p) * n_rows), (0, 0, 0, 0))
    for r in range(n_rows):
        out.paste(img.crop((0, r * ch_h, img.width, (r + 1) * ch_h)), (0, r * (ch_h + p)))
    return out, height + round(p * scale)


class Fonts:
    def __init__(self):
        self.cp = 0xE000
        self.adv = {}
        self.fonts = {}

    def sheet(self, font, name, cells, height, ascent):
        """cells: list of rows of PIL images (same size). returns rows of chars"""
        ch_h = cells[0][0].height
        ch_w = cells[0][0].width
        rows = []
        img = Image.new("RGBA", (ch_w * len(cells[0]), ch_h * len(cells)), (0, 0, 0, 0))
        scale = height / ch_h
        for r, row in enumerate(cells):
            s = ""
            for c, cell in enumerate(row):
                img.paste(cell, (c * ch_w, r * ch_h))
                a = np.array(cell)[:, :, 3]
                cols = np.where(a.max(axis=0) > 0)[0]
                wid = int(cols.max()) + 1 if len(cols) else 0
                ch = chr(self.cp)
                self.adv[self.cp] = int(0.5 + wid * scale) + 1
                self.cp += 1
                s += ch
            rows.append(s)
        w(f"assets/{NS}/textures/font/{name}.png", img)
        fname, fh = name, height
        if ascent > height:
            pimg, fh = pad_cells(img, len(cells), len(cells[0]), height, ascent)
            fname = f"{name}_a{ascent}"
            w(f"assets/{NS}/textures/font/{fname}.png", pimg)
        self.fonts.setdefault(font, []).append({"type": "bitmap", "file": f"{NS}:font/{fname}.png", "height": fh, "ascent": ascent, "chars": rows})
        return rows

    def alias(self, font, name, rows_like, height, ascent):
        """same png again with new chars (other height/ascent)"""
        img = Image.open(os.path.join(A, "textures/font", name + ".png"))
        n_r, n_c = len(rows_like), len(rows_like[0])
        ch_h, ch_w = img.height // n_r, img.width // n_c
        scale = height / ch_h
        arr = np.array(img)
        rows = []
        for r in range(n_r):
            s = ""
            for c in range(n_c):
                a = arr[r * ch_h:(r + 1) * ch_h, c * ch_w:(c + 1) * ch_w, 3]
                cols = np.where(a.max(axis=0) > 0)[0]
                wid = int(cols.max()) + 1 if len(cols) else 0
                self.adv[self.cp] = int(0.5 + wid * scale) + 1
                s += chr(self.cp)
                self.cp += 1
            rows.append(s)
        fname, fh = name, height
        if ascent > height:
            pimg, fh = pad_cells(img, n_r, n_c, height, ascent)
            fname = f"{name}_a{ascent}"
            w(f"assets/{NS}/textures/font/{fname}.png", pimg)
        self.fonts.setdefault(font, []).append({"type": "bitmap", "file": f"{NS}:font/{fname}.png", "height": fh, "ascent": ascent, "chars": rows})
        return rows

    def write(self):
        for font, provs in self.fonts.items():
            w(f"assets/{NS}/font/{font}.json", {"providers": provs})


F = Fonts()


import pixfont2


TRACK = (18, 10, 23, 150)


def styled(mask, col, shadow=(18, 10, 23, 150)):
    h, wd = mask.shape
    img = np.zeros((h + 1, wd + 1, 4), np.uint8)
    sh = np.zeros((h + 1, wd + 1), bool)
    sh[1:, 1:] = mask
    img[sh] = shadow
    m = np.zeros((h + 1, wd + 1), bool)
    m[:h, :wd] = mask
    img[m] = hexrgb(col)
    return Image.fromarray(img, "RGBA")


def outlined(mask, col, pad=1, outline=VOID):
    h, wd = mask.shape
    m = np.zeros((h + 2 * pad, wd + 2 * pad), bool)
    m[pad:pad + h, pad:pad + wd] = mask
    img = np.zeros(m.shape + (4,), np.uint8)
    img[dilate(m, 1)] = hexrgb(outline)
    img[m] = hexrgb(col)
    return Image.fromarray(img, "RGBA")


# --- skill & ult badges
skill_rows = [r for r in skills() if r[3] != "ult"]
ult_rows = [r for r in skills() if r[3] == "ult"]
badges = {}
for sid, shape, role, slot, a in skill_rows + ult_rows:
    geom = G[sid]()
    badges[sid] = {st: badge(geom, shape, role, st) for st in ("ready", "active", "cooldown")}

sk_cells = [[badges[r[0]]["ready"], badges[r[0]]["active"], badges[r[0]]["cooldown"]] for r in skill_rows]
ult_cells = []
for r in ult_rows:
    b = badges[r[0]]
    ult_cells.append([b["ready"], b["active"]] + [fill_level(b["ready"], b["cooldown"], k, 8) for k in range(8)])
# --- OW風の下段レイアウト。top = 画面下端から何pxの所にグリフの上端を置くか。
# アクションバーの文字の上端が画面下から72pxにある前提で ascent = top - 65。
# 実機でずれていたら BOTTOM_FIX を足し引きすれば下段全体が上下する。
BOTTOM_FIX = 0


def asc(top):
    return top - 65 + BOTTOM_FIX


SK = F.sheet("hud", "skills", sk_cells, 20, asc(23))
UL = F.sheet("hud", "ults", ult_cells, 40, asc(66))
SK_IN = F.alias("ui", "skills", SK, 9, 8)
UL_IN = F.alias("ui", "ults", UL, 9, 8)

# --- digits (outlined) for overlays and counters
dig_cells = [[styled(pixfont2.mask(c), PAPER) for c in "0123456789./x:"]]
NUM_HUD = F.sheet("hud", "digits", dig_cells, 10, asc(18))       # centred on a skill badge / ammo
NUM_TOP = F.alias("top", "digits", NUM_HUD, 10, 9)          # on the score line
NUM_UI = F.alias("ui", "digits", NUM_HUD, 10, 8)
dig_y = [[styled(pixfont2.mask(c), YELLOW) for c in "0123456789./x:"]]
NUM_HUD_Y = F.sheet("hud", "digits_y", dig_y, 10, asc(51))         # on the ult (light shots left)
dig_r = [[styled(pixfont2.mask(c), "#e2595e") for c in "0123456789./x:"]]
NUM_HUD_R = F.sheet("hud", "digits_r", dig_r, 10, asc(18))       # ammo = 0
NUM_ULT = F.alias("hud", "digits", NUM_HUD, 10, asc(78))          # ult % above the diamond
NUM_HP = F.alias("hud", "digits", NUM_HUD, 10, asc(30))           # health number
NUM_HP_R = F.alias("hud", "digits_r", NUM_HUD_R, 10, asc(30))

# --- arrow count icon (12x12) and bow lock mark
am = raster(arrow((22, 2), -45, 28, head=9, shaft=2.4), 9)
ARROW_ICON = F.sheet("hud", "arrow_icon", [[styled(am, PAPER)]], 10, asc(18))
lock = raster(U(arrow((21.5, 2.5), -45, 26, head=8, shaft=3.4)), 10)
xm = np.zeros((10, 10), bool)
for i in range(10):
    xm[i, i] = xm[i, 9 - i] = True
    if i < 9:
        xm[i, i + 1] = xm[i, 8 - i] = True
LOCK = F.sheet("hud", "lock", [[styled(xm, "#e2595e")]], 11, asc(18))

# key tags (slanted, dark body, paper letter)
def key_tag(ch):
    m = pixfont2.mini(ch)
    img = np.zeros((7, 11, 4), np.uint8)
    for r in range(7):
        off = (6 - r) // 3
        for x in range(off, off + 9):
            img[r, x] = (18, 10, 23, 200)
    ys, xs = np.where(m)
    for y, x in zip(ys, xs):
        img[y + 1, x + 3] = hexrgb(PAPER)
    return Image.fromarray(img, "RGBA")


KEY = F.sheet("hud", "keys", [[key_tag(c) for c in "LQF"]], 7, asc(32))
KEY_ULT = F.alias("hud", "keys", KEY, 7, asc(49))
PCT = F.sheet("hud", "pct", [[styled(pixfont2.mini("%"), PAPER)]], 6, asc(76))

# health: 10 slanted segments, each = 2 HP (half filled for odd values)
def hp_bar(v, low):
    col = hexrgb("#e2595e") if low else hexrgb(PAPER)
    img = np.zeros((6, 10 * 9 + 3, 4), np.uint8)
    for seg in range(10):
        fill = max(0, min(2, v - seg * 2))
        for r in range(5):
            off = seg * 9 + (4 - r) // 2
            for x in range(7):
                on = fill == 2 or (fill == 1 and x < 3)
                img[r, off + x] = col if on else TRACK
        # soft shadow under the segment
        for x in range(7):
            if img[5, seg * 9 + x, 3] == 0:
                img[5, seg * 9 + x] = (18, 10, 23, 110)
    return Image.fromarray(img, "RGBA")


# ult ring: nearly transparent square; the core text shader draws the ring on it.
# (Without the shader its alpha is under the 0.1 cut-off, so it simply disappears.)
RING = F.sheet("hud", "ult_ring", [[Image.new("RGBA", (48, 48), (255, 255, 255, 20))]], 48, asc(70))
HP = F.sheet("hud", "hp", [[hp_bar(v, False)] for v in range(21)], 6, asc(14))
HP_LOW = F.sheet("hud", "hp_low", [[hp_bar(v, True)] for v in range(21)], 6, asc(14))

# --- cards
card_imgs = {a[0]: card(a[0], a[1], a[3]) for a in ARCANA}
CARD_UI = F.sheet("ui", "cards", [[card_imgs[a[0]] for a in ARCANA]], 16, 12)
CARD_HUD = F.alias("hud", "cards", CARD_UI, 20, asc(26))
CARD_BIG = F.alias("ui", "cards", CARD_UI, 40, 32)

# --- top HUD: panel, score bars, point badges, capture bars
panel = Image.new("RGBA", (232, 13), hexrgb(VOID, 170))
PANEL = F.sheet("top", "panel", [[panel]], 13, 9)

BW, BH = 84, 5



def score_bar(team, lvl, levels=40):
    """3-dot tall parallelogram, ends cut at 45 degrees, thin dark track, no outline"""
    col = hexrgb(TEAM[team][0])
    img = np.zeros((BH, BW, 4), np.uint8)
    L = BW - 4          # usable length along the bar
    n = round(L * lvl / levels)
    for r in range(3):
        off = 2 - r if team == "red" else r      # red leans "/", blue mirrors "\"
        for i in range(L):
            x = off + i
            filled = (i < n) if team == "red" else (i >= L - n)
            img[r, x] = col if filled else TRACK
    # thin underline accent in team colour, full length (identifies the side)
    for i in range(L):
        x = i + (0 if team == "red" else 2)
        img[4, x] = (*col[:3], 110)
    return Image.fromarray(img, "RGBA")


BAR_R = F.sheet("top", "bar_red", [[score_bar("red", l)] for l in range(41)], 5, 6)
BAR_B = F.sheet("top", "bar_blue", [[score_bar("blue", l)] for l in range(41)], 5, 6)

PB, PH = 17, 11


def point_badge(letter, rim, fill):
    """slanted tag. rim = accent (owner or yellow when contested), fill = body"""
    img = np.zeros((PH, PB, 4), np.uint8)
    for r in range(PH):
        off = (PH - 1 - r) // 3
        for x in range(off, off + 14):
            img[r, x] = hexrgb(fill, 225)
    # accent bar along the bottom
    for x in range(0, 14):
        img[PH - 1, x] = hexrgb(rim)
        img[PH - 2, x] = hexrgb(rim)
    lm = pixfont2.mask(letter)          # 9 x 7
    ys, xs = np.where(lm)
    for y, x in zip(ys, xs):
        if y < PH - 2:
            img[y, x + 5] = hexrgb(PAPER)
    return Image.fromarray(img, "RGBA")


STATES = [("neutral", "#8a7a86", "#3a2e40"), ("red", "#ff8a8e", TEAM["red"][0]), ("blue", "#8cc2ff", TEAM["blue"][0]),
          ("neutral_c", YELLOW, "#3a2e40"), ("red_c", YELLOW, TEAM["red"][0]), ("blue_c", YELLOW, TEAM["blue"][0])]
pt_cells = [[point_badge(L, rim, fill) for (_, rim, fill) in STATES] for L in "ABCDE"]
POINT = F.sheet("top", "points", pt_cells, 11, -5)
POINT_WORLD = F.alias("world", "points", POINT, 11, 8)


def cap_bar(team, lvl):
    img = np.zeros((2, PB, 4), np.uint8)
    L = 14
    n = round(L * lvl / 8)
    for r in range(2):
        off = 1 - r
        for i in range(L):
            img[r, off + i] = hexrgb(TEAM[team][0]) if i < n else TRACK
    return Image.fromarray(img, "RGBA")


CAP = {t: F.sheet("top", "cap_" + t, [[cap_bar(t, l) for l in range(9)]], 2, -18)[0] for t in ("red", "blue")}

# --- hit markers (subtitle, drawn 2x)
def marker(kind):
    m = np.zeros((16, 16), bool)
    L = 4 if kind == "hit" else 5
    for i in range(L):
        for (x, y) in ((1 + i, 1 + i), (14 - i, 1 + i), (1 + i, 14 - i), (14 - i, 14 - i)):
            m[y, x] = True
    col = {"hit": PAPER, "head": YELLOW, "kill": "#e2595e"}[kind]
    img = np.zeros((16, 16, 4), np.uint8)
    img[dilate(m, 1)] = hexrgb(VOID)
    img[m] = hexrgb(col)
    if kind == "kill":
        for (x, y) in ((7, 6), (8, 6), (6, 7), (9, 7), (6, 8), (9, 8), (7, 9), (8, 9)):
            img[y, x] = hexrgb(col)
    return Image.fromarray(img, "RGBA")


HIT = F.sheet("center", "markers", [[marker("hit"), marker("head"), marker("kill")]], 8, 16)

# --- kill / ult feed (top right, slid by the text shader). Backdrop pieces 1..256 px wide.
FEED_MARK = F.alias("ui", "markers", HIT, 9, 8)
FEED_BOW = F.alias("ui", "arrow_icon", ARROW_ICON, 9, 8)
FEED_PANEL = []
for k in range(9):
    pw = 1 << k
    FEED_PANEL.append(F.sheet("ui", f"feed_panel_{pw}", [[Image.new("RGBA", (pw, 12), (18, 10, 23, 175))]], 12, 10)[0])

# --- Tab list rows: tiny card (row height) and a team stripe tinted by text colour
TAB_CARD = F.alias("ui", "cards", CARD_UI, 8, 7)
TAB_STRIPE = F.sheet("ui", "tab_stripe", [[Image.new("RGBA", (2, 8), (255, 255, 255, 255))]], 8, 7)

# --- character pick screen (chest GUI). Cards sorted by tarot number, 5 per row in rows 1-3, cols 2-6.
ROMAN = {"I": 1, "V": 5, "X": 10}
def roman(n):
    if n == "0":
        return 0
    v = 0
    for i, ch in enumerate(n):
        x = ROMAN[ch]
        v += -x if i + 1 < len(n) and ROMAN[n[i + 1]] > x else x
    return v
PICK_ORDER = sorted(ARCANA, key=lambda a: roman(a[1]))
def pick_bg():
    W, H = 176, 222
    img = np.zeros((H, W, 4), np.uint8)
    img[:, :] = hexrgb(VOID) + (255,) if len(hexrgb(VOID)) == 3 else hexrgb(VOID)
    edge = hexrgb("#3a2a44")
    edge = edge if len(edge) == 4 else edge + (255,)
    img[0, :] = edge; img[-1, :] = edge; img[:, 0] = edge; img[:, -1] = edge
    # header band
    band = hexrgb(INK); band = band if len(band) == 4 else band + (255,)
    img[1:17, 1:-1] = band
    acc = hexrgb(PAPER); acc = acc if len(acc) == 4 else acc + (255,)
    img[17, 1:-1] = edge

    def slot(x, y, under=None):
        dark = (10, 5, 16, 255)
        img[y - 1:y + 17, x - 1:x + 17] = dark
        img[y:y + 16, x:x + 16] = band
        if under is not None:
            c = hexrgb(under); c = c if len(c) == 4 else c + (255,)
            img[y + 15:y + 17, x:x + 16] = c
    for i, a in enumerate(PICK_ORDER):
        r, c = 1 + i // 5, 2 + i % 5
        slot(8 + 18 * c, 18 + 18 * r, ROLE[a[3]][0])
    slot(8 + 18 * 4, 18 + 18 * 5, PAPER)          # current pick
    img[125, 7:-7] = edge                        # divider above the player inventory
    for r in range(3):
        for c in range(9):
            slot(8 + 18 * c, 140 + 18 * r)
    for c in range(9):
        slot(8 + 18 * c, 198)
    return Image.fromarray(img, "RGBA")
PICK_BG = F.sheet("ui", "pick_bg", [[pick_bg()]], 222, 13)

# --- negative / positive space
adv = {}
for i in range(9):
    adv[chr(0xF801 + i)] = -(1 << i)
    adv[chr(0xF821 + i)] = 1 << i
F.fonts["space"] = [{"type": "space", "advances": adv}]
F.write()

# ---------------------------------------------------------------- item textures & models
def hide_in_gui(model):
    """ホットバーを消すので、GUI（スロット）ではアイテムを描かない。手に持った時などはそのまま。"""
    return {"type": "minecraft:select", "property": "minecraft:display_context",
            "cases": [{"when": ["gui", "fixed"], "model": {"type": "minecraft:empty"}}], "fallback": model}


def item_model(path, tex):
    w(f"assets/{NS}/models/item/{path}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/{tex}"}})
    return {"type": "minecraft:model", "model": f"{NS}:item/{path}"}


for sid, shape, role, slot, a in skill_rows:
    for st, suf in (("ready", ""), ("active", "_on"), ("cooldown", "_cd")):
        w(f"assets/{NS}/textures/item/skill/{sid}{suf}.png", badges[sid][st])
    ready = item_model(f"skill/{sid}", f"skill/{sid}")
    on = item_model(f"skill/{sid}_on", f"skill/{sid}_on")
    cd = item_model(f"skill/{sid}_cd", f"skill/{sid}_cd")
    w(f"assets/{NS}/items/skill/{sid}.json", {
        "hand_animation_on_swap": False,
        "model": hide_in_gui({"type": "minecraft:condition", "property": "minecraft:custom_model_data", "index": 0,
                  "on_true": on,
                  "on_false": {"type": "minecraft:range_dispatch", "property": "minecraft:cooldown",
                               "entries": [{"threshold": 0.0001, "model": cd}], "fallback": ready}})})

for sid, shape, role, slot, a in ult_rows:
    b = badges[sid]
    w(f"assets/{NS}/textures/item/skill/{sid}.png", b["ready"])
    w(f"assets/{NS}/textures/item/skill/{sid}_on.png", b["active"])
    ready = item_model(f"skill/{sid}", f"skill/{sid}")
    on = item_model(f"skill/{sid}_on", f"skill/{sid}_on")
    entries = []
    for k in range(8):
        w(f"assets/{NS}/textures/item/skill/{sid}_f{k}.png", fill_level(b["ready"], b["cooldown"], k, 8))
        entries.append({"threshold": k / 8, "model": item_model(f"skill/{sid}_f{k}", f"skill/{sid}_f{k}")})
    entries.append({"threshold": 1.0, "model": ready})
    w(f"assets/{NS}/items/skill/{sid}.json", {
        "hand_animation_on_swap": False,
        "model": hide_in_gui({"type": "minecraft:condition", "property": "minecraft:custom_model_data", "index": 0,
                  "on_true": on,
                  "on_false": {"type": "minecraft:range_dispatch", "property": "minecraft:custom_model_data", "index": 0,
                               "entries": entries, "fallback": ready}})})

for a in ARCANA:
    w(f"assets/{NS}/textures/item/card/{a[0]}.png", card_imgs[a[0]])
    w(f"assets/{NS}/items/card/{a[0]}.json", {"hand_animation_on_swap": False, "model": hide_in_gui(item_model(f"card/{a[0]}", f"card/{a[0]}"))})

for a in ARCANA:
    w(f"assets/{NS}/items/card_icon/{a[0]}.json", {"model": item_model(f"card_icon/{a[0]}", f"card/{a[0]}")})
    im = np.array(card_imgs[a[0]]).astype(float)
    g = im[:, :, :3].mean(axis=2, keepdims=True)
    im[:, :, :3] = (im[:, :, :3] * 0.3 + g * 0.7) * 0.35
    w(f"assets/{NS}/textures/item/card_dim/{a[0]}.png", Image.fromarray(im.astype(np.uint8), "RGBA"))
    w(f"assets/{NS}/items/card_dim/{a[0]}.json", {"model": item_model(f"card_dim/{a[0]}", f"card_dim/{a[0]}")})

import gadget_models
gadget_models.write_all(A, NS)
w(f"assets/{NS}/items/ui/empty.json", {"model": {"type": "minecraft:empty"}})

# bow: vanilla shapes recoloured into the project palette
RAMP = [hexrgb(VOID), hexrgb("#4a2c48"), hexrgb("#8a5a72"), hexrgb("#c99aa6"), hexrgb(PAPER)]
for name in ("bow", "bow_pulling_0", "bow_pulling_1", "bow_pulling_2"):
    src = np.array(Image.open(f"{VAN}/textures/item/{name}.png").convert("RGBA"))
    out = np.zeros_like(src)
    lum = src[:, :, :3].astype(float) @ [0.3, 0.59, 0.11]
    sat = src[:, :, :3].max(axis=2).astype(int) - src[:, :, :3].min(axis=2)
    for y in range(src.shape[0]):
        for x in range(src.shape[1]):
            if src[y, x, 3] < 10:
                continue
            l = lum[y, x]
            if sat[y, x] < 25 and l > 120:
                out[y, x] = RAMP[4]          # string / arrow head
            else:
                out[y, x] = RAMP[min(3, int(l / 255 * 4.6))]
    w(f"assets/{NS}/textures/item/{name}.png", Image.fromarray(out, "RGBA"))
vb = json.load(open(f"{VAN}/models/item/bow.json"))
vb["parent"] = "minecraft:item/generated"
vb["textures"] = {"layer0": f"{NS}:item/bow"}
w(f"assets/{NS}/models/item/bow.json", vb)
for k in range(3):
    w(f"assets/{NS}/models/item/bow_pulling_{k}.json", {"parent": f"{NS}:item/bow", "textures": {"layer0": f"{NS}:item/bow_pulling_{k}"}})
bowdef = json.load(open(f"{VAN}/items/bow.json"))
s = json.dumps(bowdef).replace("minecraft:item/bow", f"{NS}:item/bow")
bowj = json.loads(s)
bowj["model"] = hide_in_gui(bowj["model"])
w(f"assets/{NS}/items/bow.json", bowj)

# ---------------------------------------------------------------- vanilla HUD tweaks
clear = Image.new("RGBA", (182, 5), (0, 0, 0, 0))
w("assets/minecraft/textures/gui/sprites/boss_bar/white_background.png", clear)
w("assets/minecraft/textures/gui/sprites/boss_bar/white_progress.png", clear)
# Tab list: hide the ping bars (the scoreboard rows carry their own stats)
for pn in ("ping_1", "ping_2", "ping_3", "ping_4", "ping_5", "ping_unknown"):
    w(f"assets/minecraft/textures/gui/sprites/icon/{pn}.png", Image.new("RGBA", (10, 8), (0, 0, 0, 0)))
HEARTS = ["container", "container_blinking", "container_hardcore", "container_hardcore_blinking"]
for kind in ("", "absorbing_", "frozen_", "poisoned_", "withered_", "hardcore_", "absorbing_hardcore_", "frozen_hardcore_", "poisoned_hardcore_", "withered_hardcore_", "vehicle_"):
    for part in ("full", "half"):
        HEARTS += [kind + part, kind + part + "_blinking"]
HEARTS += ["vehicle_container"]
for hname in HEARTS:
    w(f"assets/minecraft/textures/gui/sprites/hud/heart/{hname}.png", Image.new("RGBA", (9, 9), (0, 0, 0, 0)))
for f, size in (("hotbar", (182, 22)), ("hotbar_selection", (24, 23)), ("hotbar_offhand_left", (29, 24)), ("hotbar_offhand_right", (29, 24))):
    w(f"assets/minecraft/textures/gui/sprites/hud/{f}.png", Image.new("RGBA", size, (0, 0, 0, 0)))
for f in ("experience_bar_background", "experience_bar_progress"):
    w(f"assets/minecraft/textures/gui/sprites/hud/{f}.png", Image.new("RGBA", (182, 5), (0, 0, 0, 0)))
for f in ("food_empty", "food_full", "food_half", "food_empty_hunger", "food_full_hunger", "food_half_hunger"):
    w(f"assets/minecraft/textures/gui/sprites/hud/{f}.png", Image.new("RGBA", (9, 9), (0, 0, 0, 0)))

# ---------------------------------------------------------------- post effects
VSH = """#version 330
#extension GL_ARB_separate_shader_objects : require

// Own fullscreen vertex shader: works for the 4-vertex quad (26.3) and the 3-vertex triangle (26.4).
layout(location = 0) out vec2 texCoord;

void main() {
    vec2 uv = vec2((gl_VertexIndex << 1) & 2, gl_VertexIndex & 2);
    gl_Position = vec4(uv * 2.0 - 1.0, 0.0, 1.0);
    texCoord = uv;
}
"""
w(f"assets/{NS}/shaders/core/fullscreen.vsh", VSH)

HEAD = """#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform %s {
%s
};

layout(location = 0) out vec4 fragColor;

float vignette(vec2 uv, float inner, float outer) {
    vec2 d = (uv - 0.5) * vec2(OutSize.x / OutSize.y, 1.0);
    return smoothstep(inner, outer, length(d));
}

"""
SHADERS = {
    "downed": ("DownedConfig", [("Desaturate", "float", 0.9), ("Darken", "float", 0.35), ("Tint", "vec3", [0.42, 0.30, 0.48])], """
void main() {
    vec3 c = texture(InSampler, texCoord).rgb;
    float g = dot(c, vec3(0.299, 0.587, 0.114));
    c = mix(c, vec3(g) * Tint * 1.8, Desaturate);
    c *= 1.0 - Darken * vignette(texCoord, 0.25, 0.85);
    fragColor = vec4(c, 1.0);
}
"""),
    "low_health": ("LowHealthConfig", [("Strength", "float", 0.55), ("Edge", "vec3", [0.89, 0.35, 0.37])], """
void main() {
    vec3 c = texture(InSampler, texCoord).rgb;
    float v = vignette(texCoord, 0.35, 0.95);
    c = mix(c, Edge, v * Strength);
    fragColor = vec4(c, 1.0);
}
"""),
    "flashed": ("FlashConfig", [("Amount", "float", 0.85), ("Color", "vec3", [1.0, 0.95, 0.86])], """
void main() {
    vec3 c = texture(InSampler, texCoord).rgb;
    float g = dot(c, vec3(0.299, 0.587, 0.114));
    c = mix(c, Color, Amount * (0.75 + 0.25 * g));
    fragColor = vec4(c, 1.0);
}
"""),
    "scope": ("ScopeConfig", [("Radius", "float", 0.40), ("Soft", "float", 0.02), ("Ring", "vec3", [0.07, 0.04, 0.09])], """
void main() {
    vec3 c = texture(InSampler, texCoord).rgb;
    vec2 d = (texCoord - 0.5) * vec2(OutSize.x / OutSize.y, 1.0);
    float r = length(d);
    float outside = smoothstep(Radius, Radius + Soft, r);
    float edge = 1.0 - smoothstep(0.0, 0.006, abs(r - Radius + 0.004));
    float hair = (abs(d.x) < 0.0012 || abs(d.y) < 0.0012) && r > 0.03 && r < Radius ? 0.5 : 0.0;
    c = mix(c, Ring, max(outside, hair));
    c = mix(c, vec3(1.0, 0.85, 0.29), edge * 0.6 * (1.0 - outside));
    fragColor = vec4(c, 1.0);
}
"""),
    "frost": ("FrostConfig", [("Strength", "float", 0.6), ("Tint", "vec3", [0.56, 0.80, 0.92])], """
void main() {
    vec3 c = texture(InSampler, texCoord).rgb;
    float g = dot(c, vec3(0.299, 0.587, 0.114));
    vec3 cold = mix(c, vec3(g) * Tint * 1.3, 0.45);
    float v = vignette(texCoord, 0.30, 0.80);
    c = mix(cold, vec3(0.93, 0.97, 1.0), v * Strength);
    fragColor = vec4(c, 1.0);
}
"""),
    "smoke": ("SmokeConfig", [("Amount", "float", 0.55), ("Color", "vec3", [0.62, 0.58, 0.64])], """
void main() {
    vec3 c = texture(InSampler, texCoord).rgb;
    float v = 0.6 + 0.4 * vignette(texCoord, 0.0, 0.7);
    c = mix(c, Color, Amount * v);
    fragColor = vec4(c, 1.0);
}
"""),
}
GLSL = {"float": "float", "vec3": "vec3"}
for name, (block, uniforms, body) in SHADERS.items():
    decl = "\n".join(f"    {GLSL[t]} {n};" for n, t, v in uniforms)
    w(f"assets/{NS}/shaders/post/{name}.fsh", HEAD % (block, decl) + body)
    w(f"assets/{NS}/post_effect/{name}.json", {
        "targets": {"swap": {}},
        "passes": [
            {"vertex_shader": f"{NS}:core/fullscreen", "fragment_shader": f"{NS}:post/{name}",
             "inputs": [{"sampler_name": "In", "target": "minecraft:main"}], "output": "swap",
             "uniforms": {block: [{"name": n, "type": t, "value": v} for n, t, v in uniforms]}},
            {"vertex_shader": f"{NS}:core/fullscreen", "fragment_shader": "minecraft:post/blit",
             "inputs": [{"sampler_name": "In", "target": "swap"}], "output": "minecraft:main",
             "uniforms": {"BlitConfig": [{"name": "ColorModulate", "type": "vec4", "value": [1.0, 1.0, 1.0, 1.0]}]}},
        ]})

# ---------------------------------------------------------------- core text shader (26.3 only)
HERE = os.path.dirname(os.path.abspath(__file__))
for f in ("text.vsh", "text.fsh"):
    w(f"assets/minecraft/shaders/core/{f}", open(os.path.join(HERE, "shaders", f)).read())

# ---------------------------------------------------------------- pack.mcmeta
w("pack.mcmeta", {"pack": {"description": "BowConquest", "min_format": 97, "max_format": 97}})
icon = badges["chain_arrow"]["ready"].resize((128, 128), Image.NEAREST)
w("pack.png", icon)

# ---------------------------------------------------------------- Java constants
def jstr(s):
    return '"' + "".join("\\u%04X" % ord(c) for c in s) + '"'


def jmap(name, pairs):
    body = ",\n            ".join(f'Map.entry("{k}", {v})' for k, v in pairs)
    return f"    public static final Map<String, String> {name} = Map.ofEntries(\n            {body});\n"


L = []
L.append("package io.github.savamiso2.bowconquest.hud;\n\nimport java.util.Map;\n\n")
L.append("/** GENERATED by tools/art/build_pack.py. Do not edit by hand. */\n")
L.append("public final class Glyphs {\n    private Glyphs() {}\n\n")
L.append("    public static final int BASE = 0xE000;\n")
advs = [F.adv[c] for c in range(0xE000, F.cp)]
L.append("    /** advance (px) of each generated glyph, index = codepoint - BASE */\n")
L.append("    public static final int[] ADV = {" + ",".join(map(str, advs)) + "};\n\n")
L.append("    /** skill id -> [ready, active, cooldown] (actionbar size) */\n")
L.append(jmap("SKILL", [(r[0], jstr(SK[i])) for i, r in enumerate(skill_rows)]))
L.append("    /** ult id -> [ready, active, fill0..fill7] */\n")
L.append(jmap("ULT", [(r[0], jstr(UL[i])) for i, r in enumerate(ult_rows)]))
L.append("    /** inline (text height) ready icon for skills and ults */\n")
L.append(jmap("INLINE", [(r[0], jstr(SK_IN[i][0])) for i, r in enumerate(skill_rows)] + [(r[0], jstr(UL_IN[i][0])) for i, r in enumerate(ult_rows)]))
L.append(jmap("CARD", [(a[0], jstr(CARD_UI[0][i])) for i, a in enumerate(ARCANA)]))
L.append(jmap("CARD_BIG", [(a[0], jstr(CARD_BIG[0][i])) for i, a in enumerate(ARCANA)]))
L.append("    /** digits 0-9 then . / x */\n")
for n, v in (("NUM_HUD", NUM_HUD[0]), ("NUM_HUD_Y", NUM_HUD_Y[0]), ("NUM_HUD_R", NUM_HUD_R[0]), ("NUM_TOP", NUM_TOP[0]), ("NUM_UI", NUM_UI[0])):
    L.append(f"    public static final String {n} = {jstr(v)};\n")
L.append(f"    public static final String ARROW = {jstr(ARROW_ICON[0])};\n")
for n, v in (("NUM_ULT", NUM_ULT[0]), ("NUM_HP", NUM_HP[0]), ("NUM_HP_R", NUM_HP_R[0])):
    L.append(f"    public static final String {n} = {jstr(v)};\n")
L.append(f"    /** L, Q, F */\n    public static final String KEY = {jstr(KEY[0])};\n")
L.append(f"    public static final String KEY_ULT = {jstr(KEY_ULT[0])};\n")
L.append(f"    public static final String PCT = {jstr(PCT[0])};\n")
L.append(f"    public static final String ULT_RING = {jstr(RING[0])};\n")
L.append(f"    public static final String HP = {jstr(''.join(HP))};\n")
L.append(f"    public static final String HP_LOW = {jstr(''.join(HP_LOW))};\n")
L.append(jmap("CARD_HUD", [(a[0], jstr(CARD_HUD[0][i])) for i, a in enumerate(ARCANA)]))
L.append(f"    public static final String LOCK = {jstr(LOCK[0])};\n")
L.append(f"    public static final String PANEL = {jstr(PANEL[0])};\n")
L.append(f"    public static final String BAR_RED = {jstr(''.join(r for r in BAR_R))};\n")
L.append(f"    public static final String BAR_BLUE = {jstr(''.join(r for r in BAR_B))};\n")
L.append("    /** [letter A-E] -> states: neutral, red, blue, neutral_contested, red_contested, blue_contested */\n")
L.append("    public static final String[] POINT = {" + ", ".join(jstr(r) for r in POINT) + "};\n")
L.append("    public static final String[] POINT_WORLD = {" + ", ".join(jstr(r) for r in POINT_WORLD) + "};\n")
L.append(f"    public static final String CAP_RED = {jstr(CAP['red'])};\n")
L.append(f"    public static final String CAP_BLUE = {jstr(CAP['blue'])};\n")
L.append(f"    /** feed: hit, headshot, kill markers at text size */\n    public static final String FEED_MARK = {jstr(FEED_MARK[0])};\n")
L.append(f"    public static final String FEED_BOW = {jstr(FEED_BOW[0])};\n")
L.append(f"    /** feed backdrop pieces, widths 1,2,4..256 */\n    public static final String FEED_PANEL = {jstr(''.join(FEED_PANEL))};\n")
L.append(jmap("TAB_CARD", [(a[0], jstr(TAB_CARD[0][i])) for i, a in enumerate(ARCANA)]))
L.append(f"    public static final String TAB_STRIPE = {jstr(TAB_STRIPE[0])};\n")
L.append(f"    /** chest GUI background of the character pick screen (176x222, top-left at the title origin - 8px) */\n    public static final String PICK_BG = {jstr(PICK_BG[0])};\n")
L.append(f"    /** hit, headshot, kill */\n    public static final String MARKER = {jstr(HIT[0])};\n")
L.append("}\n")
os.makedirs(os.path.dirname(JAVA), exist_ok=True)
open(JAVA, "w").write("".join(L))
print("glyphs", F.cp - 0xE000, "files", sum(len(f) for _, _, f in os.walk(PACK)))

"""Screen mock that renders glyphs exactly from the generated font JSONs (positions mirror GlyphHud)."""
import json, os, numpy as np
from PIL import Image, ImageDraw
from catalog import ARCANA
ROOT = os.path.join(os.path.dirname(__file__), "../../resourcepack/assets/bowconquest")
OUT = "/mnt/project-files/bow-conquest/art"
GL = {}
for fn in os.listdir(f"{ROOT}/font"):
    for pv in json.load(open(f"{ROOT}/font/{fn}"))["providers"]:
        if pv["type"] != "bitmap":
            continue
        im = Image.open(f"{ROOT}/textures/font/" + pv["file"].split(":font/")[1]).convert("RGBA")
        rows = pv["chars"]; ch_h = im.height // len(rows); ch_w = im.width // len(rows[0])
        for r, row in enumerate(rows):
            for c, ch in enumerate(row):
                cell = im.crop((c * ch_w, r * ch_h, (c + 1) * ch_w, (r + 1) * ch_h))
                a = np.array(cell)[:, :, 3]; cols = np.where(a.max(0) > 0)[0]
                wid = int(cols.max()) + 1 if len(cols) else 0
                sc = pv["height"] / ch_h
                GL[ch] = (cell, sc, pv["ascent"], int(0.5 + wid * sc) + 1)
# Glyphs.java constants
import re
J = open(os.path.join(os.path.dirname(__file__), "../../src/main/java/io/github/savamiso2/bowconquest/hud/Glyphs.java")).read()
def dec(s): return re.sub(r"\\u([0-9A-F]{4})", lambda m: chr(int(m.group(1), 16)), s)
def const(n): return dec(re.search(r"String %s = \"([^\"]*)\"" % n, J).group(1))
def mp(n):
    body = re.search(r"Map<String, String> %s = Map.ofEntries\((.*?)\);" % n, J, re.S).group(1)
    return {k: dec(v) for k, v in re.findall(r'Map.entry\("([^"]+)", "([^"]*)"\)', body)}
W, H = 640, 360
img = Image.new("RGBA", (W, H))
bg = np.zeros((H, W, 3))
for y in range(H):
    t = y / H
    bg[y] = (np.array([120, 170, 215]) * (1 - t) + np.array([200, 215, 225]) * t) if y < 180 else np.array([92, 120, 70]) * (1.1 - (y - 180) / 400)
bg[140:200, 60:200] = [130, 128, 135]; bg[120:200, 420:560] = [140, 135, 130]; bg[180:260, 270:370] = [110, 105, 100]
img = Image.fromarray(bg.astype(np.uint8)).convert("RGBA")
def draw(text, x, texttop):
    for ch in text:
        if ch not in GL:
            continue
        cell, sc, asc, adv = GL[ch]
        g = cell.resize((round(cell.width * sc), round(cell.height * sc)), Image.NEAREST)
        img.alpha_composite(g, (int(x), int(texttop + 7 - asc)))
        x += adv
    return x
def width(t): return sum(GL[c][3] for c in t if c in GL)
def digits(t, d): return "".join(d["0123456789./x:".index(c)] for c in t)
cx = W // 2
d = ImageDraw.Draw(img)
hx = cx - 91
d.rectangle((hx, H - 22, hx + 182, H - 1), fill=(40, 40, 40, 200), outline=(20, 20, 20, 255))
for i in range(10):
    d.line((hx + 1 + i * 20, H - 22, hx + 1 + i * 20, H - 1), fill=(90, 90, 90, 255))
# ---- bottom actionbar (mirrors GlyphHud.actionbar)
a = ARCANA[3]  # hermit
top = H - 72
SK, UL = mp("SKILL"), mp("ULT")
L = min(0, 222 - cx); R = max(0, cx - 214)
draw(mp("CARD_HUD")[a[0]], cx - 208 + L, top)
hp = 14
draw(digits(str(hp), const("NUM_HP")), cx - 188 + L, top)
draw(const("HP")[hp], cx - 188 + L, top)
ug = UL[a[6]][2 + 5]
uw = width(ug); ux = -uw // 2
# ring (what text.fsh draws)
import math
fill = 0.65; rc = (169, 122, 224)
ring = Image.new("RGBA", (48, 48))
for yy in range(48):
    for xx in range(48):
        px, py = (xx + .5) / 48 - .5, (yy + .5) / 48 - .5
        r = math.hypot(px, py) * 48
        if r > 23.6 or r < 18.4: continue
        t = (math.atan2(px, -py) % (2 * math.pi)) / (2 * math.pi)
        if r > 22.6 or r < 19.4: ring.putpixel((xx, yy), (18, 10, 23, 216))
        elif t <= fill: ring.putpixel((xx, yy), rc + (255,))
        else: ring.putpixel((xx, yy), (18, 10, 23, 140))
img.alpha_composite(ring, (cx + ux + (uw - 49) // 2, top + 7 - (70 - 65)))
draw(const("KEY_ULT")[2], cx + ux - 19, top)
draw(ug, cx + ux, top)
t = digits("65", const("NUM_ULT")) + const("PCT")
draw(t, cx + ux + (uw - width(t)) // 2, top)
for i, (sid, st, x, key) in enumerate(((a[4], 1, 98, 0), (a[5], 2, 123, 1))):
    g = SK[sid][st]; w = width(g)
    draw(const("KEY")[key], cx + R + x + (w - width(const("KEY")[key])) // 2, top)
    draw(g, cx + R + x, top)
    if st == 2:
        n = digits("9", const("NUM_HUD")); draw(n, cx + R + x + (w - width(n)) // 2, top)
draw(const("ARROW"), cx + R + 150, top)
draw(digits("14", const("NUM_HUD")), cx + R + 162, top)
# ---- top bossbar (approx: title text top at y=3)
tt = 3
x = cx - 132
TOPN = const("NUM_TOP")
s = digits("312", TOPN); x0 = x + 28 - width(s); draw(s, x0, tt); x += 28 + 4
x = draw(const("BAR_RED")[25], x, tt) + 4
s = digits("07:41", TOPN); draw(s, x + (44 - width(s)) // 2, tt); x += 44 + 4
x = draw(const("BAR_BLUE")[19], x, tt) + 4
draw(digits("245", TOPN), x, tt)
P = re.search(r"String\[\] POINT = \{(.*?)\};", J).group(1)
P = [dec(v) for v in re.findall(r'"([^"]*)"', P)]
CAP = const("CAP_RED")
pw = sum(width(P[i][0]) for i in range(3)) + 12
x = cx - pw // 2
for i, st in enumerate((1, 3, 2)):
    g = P[i][st]
    draw(g, x, tt)
    if i == 1:
        draw(CAP[5], x + (width(g) - width(CAP[5])) // 2, tt)
    x += width(g) + 6
d.line((cx - 4, H // 2, cx + 4, H // 2), fill=(255, 255, 255, 255)); d.line((cx, H // 2 - 4, cx, H // 2 + 4), fill=(255, 255, 255, 255))
img.resize((W * 3, H * 3), Image.NEAREST).save(f"{OUT}/hud_mock.png")
print("ok")

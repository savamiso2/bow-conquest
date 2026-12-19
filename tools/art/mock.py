"""Rough screen mock (GUI scale 3, 1280x720) using the real glyph images."""
import os, numpy as np
from PIL import Image, ImageDraw
from glyphs import G
from badge import badge, fill_level
from cards import card
from catalog import ARCANA, skills
import pixfont
OUT = "/mnt/project-files/bow-conquest/art"
os.makedirs(OUT, exist_ok=True)
T = os.path.join(os.path.dirname(__file__), "../../resourcepack/assets/bowconquest/textures/font")
W, H = 427, 240
# fake world: sky, distant terrain
bg = np.zeros((H, W, 3), float)
for y in range(H):
    t = y / H
    bg[y] = (np.array([120, 170, 215]) * (1 - t) + np.array([200, 215, 225]) * t) if y < 120 else np.array([92, 120, 70]) * (1.1 - (y - 120) / 300)
bg[100:140, 60:140] = [130, 128, 135]; bg[90:140, 300:380] = [140, 135, 130]; bg[120:180, 180:250] = [110, 105, 100]
img = Image.fromarray(bg.clip(0, 255).astype(np.uint8)).convert("RGBA")

def sheet(name):
    return Image.open(os.path.join(T, name + ".png")).convert("RGBA")

def cell(sh, r, c, cw, ch):
    return sh.crop((c * cw, r * ch, (c + 1) * cw, (r + 1) * ch))

def paste(im, x, y, scale=1.0):
    if scale != 1.0:
        im = im.resize((max(1, round(im.width * scale)), max(1, round(im.height * scale))), Image.NEAREST)
    img.alpha_composite(im, (int(x), int(y)))
    return im.width

# hotbar placeholder
d = ImageDraw.Draw(img)
hx = (W - 182) // 2
d.rectangle((hx, H - 22, hx + 182, H - 1), fill=(40, 40, 40, 200), outline=(20, 20, 20, 255))
for i in range(10):
    d.line((hx + 1 + i * 20, H - 22, hx + 1 + i * 20, H - 1), fill=(90, 90, 90, 255))
# hearts row placeholder
for i in range(10):
    d.rectangle((hx + i * 8, H - 39, hx + i * 8 + 6, H - 33), fill=(220, 60, 60, 255))
# hotbar items: bow + 3 skill items + card
rows = list(skills()); a = ARCANA[3]  # hermit
s1, s2, u = a[4], a[5], a[6]
shape = {r[0]: r[1] for r in rows}
role = a[3]
bowi = Image.open(os.path.join(T, "../item/bow.png")).convert("RGBA")
paste(bowi, hx + 3, H - 19)
for k, (sid, st) in enumerate(((s1, "ready"), (s2, "cooldown"), (u, None))):
    if st:
        b = badge(G[sid](), shape[sid], role, st)
    else:
        b = fill_level(badge(G[sid](), "diamond", role), badge(G[sid](), "diamond", role, "cooldown"), 5, 8)
    paste(b, hx + 3 + (k + 1) * 20, H - 19, 16 / 40)
paste(card(a[0], a[1], role), hx + 3 + 8 * 20, H - 19, 16 / 40)

# actionbar row (badges height 20, digits height 9)
dig = sheet("digits")
def digit_img(ch, sh=dig):
    i = "0123456789./x:".index(ch)
    return cell(sh, 0, i, sh.width // 14, sh.height)
y0 = H - 59 - 10
ab = []
arrow_i = sheet("arrow_icon")
b1 = badge(G[s1](), shape[s1], role, "active")
b2 = badge(G[s2](), shape[s2], role, "cooldown")
bu = fill_level(badge(G[u](), "diamond", role), badge(G[u](), "diamond", role, "cooldown"), 5, 8)
total = 12 + 1 + 16 + 2 + 21 + 3 + 21 + 5 + 21
x = (W - total) // 2
paste(arrow_i, x, y0 + 5); x += 12
for ch in "14":
    paste(digit_img(ch), x, y0 + 5); x += 9
x += 2
for b, num in ((b1, None), (b2, "9"), (bu, None)):
    w = paste(b, x, y0, 0.5)
    if num:
        nw = len(num) * 9
        xx = x + (w - nw) // 2 + 1
        for ch in num:
            paste(digit_img(ch), xx, y0 + 5); xx += 9
    x += w + 4

# top bar
bars_r, bars_b = sheet("bar_red"), sheet("bar_blue")
pts = sheet("points"); capr = sheet("cap_red")
ty = 4
row = []
x = (W - 262) // 2
for ch in "312":
    pass
def num(s, x, y):
    for ch in s:
        paste(digit_img(ch), x, y); x += 9
    return x
num("312", x + 28 - 27, ty)
x += 28 + 4
paste(cell(bars_r, 25, 0, bars_r.width, 5), x, ty + 3); x += bars_r.width + 1 + 4
num("07:41", x + 1, ty); x += 44 + 4
paste(cell(bars_b, 19, 0, bars_b.width, 5), x, ty + 3); x += bars_b.width + 1 + 4
num("245", x, ty)
px = (W - (3 * 18 + 2 * 6)) // 2
for i, st in enumerate((1, 3, 2)):
    paste(cell(pts, i, st, 17, 11), px, ty + 14)
    if i == 1:
        paste(cell(capr, 0, 5, 17, 2), px, ty + 27)
    px += 18 + 6
# point label in world
paste(cell(pts, 1, 3, 17, 11), 200, 100, 2)
# crosshair + hit marker
d.line((W // 2 - 4, H // 2, W // 2 + 4, H // 2), fill=(255, 255, 255, 255))
d.line((W // 2, H // 2 - 4, W // 2, H // 2 + 4), fill=(255, 255, 255, 255))
mk = sheet("markers")
paste(cell(mk, 0, 1, 16, 16), W // 2 - 8, H // 2 - 8)
big = img.resize((W * 3, H * 3), Image.NEAREST)
big.save(os.path.join(OUT, "hud_mock.png"))

# post-effect previews on the mock (numpy approximations of the shaders)
base = np.array(big.convert("RGB")).astype(float) / 255
hh, ww = base.shape[:2]
yy, xx = np.mgrid[0:hh, 0:ww]
dd = np.sqrt(((xx / ww - 0.5) * ww / hh) ** 2 + (yy / hh - 0.5) ** 2)
def ss(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t)
g = (base @ [0.299, 0.587, 0.114])[..., None]
fx = {}
c = base * 0.1 + g * np.array([0.42, 0.30, 0.48]) * 1.8 * 0.9; c *= (1 - 0.35 * ss(0.25, 0.85, dd))[..., None]; fx["downed"] = c
v = ss(0.35, 0.95, dd)[..., None]; fx["low_health"] = base * (1 - v * .55) + np.array([0.89, 0.35, 0.37]) * v * .55
o = ss(0.40, 0.42, dd)[..., None]; fx["scope"] = base * (1 - o) + np.array([0.07, 0.04, 0.09]) * o
cold = base * 0.55 + g * np.array([0.56, 0.80, 0.92]) * 1.3 * 0.45; v = ss(0.3, 0.8, dd)[..., None]; fx["frost"] = cold * (1 - v * .6) + np.array([0.93, 0.97, 1.0]) * v * .6
fx["flashed"] = base * (1 - 0.85 * (0.75 + 0.25 * g)) + np.array([1, .95, .86]) * 0.85 * (0.75 + 0.25 * g)
tiles = [Image.fromarray((np.clip(fx[k], 0, 1) * 255).astype(np.uint8)).resize((ww // 3, hh // 3), Image.BILINEAR) for k in fx]
grid = Image.new("RGB", (ww // 3 * 3 + 8, (hh // 3) * 2 + 4), (20, 10, 23))
for i, t in enumerate(tiles):
    grid.paste(t, ((i % 3) * (ww // 3 + 4), (i // 3) * (hh // 3 + 4)))
grid.save(os.path.join(OUT, "post_effects_preview.png"))
print("ok")

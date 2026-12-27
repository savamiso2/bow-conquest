"""企画ロゴ「ヨコドリ」。字は既製のフォントを使わず、一画ずつ多角形で形を決め、面取りした金の延べ棒のように塗る。"""
import math
import numpy as np
from scipy import ndimage as nd
from PIL import Image, ImageDraw

rgb = lambda h: tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))
INK = rgb("#120a0c")
GOLD = [rgb(c) for c in ("#54290c", "#8f4d13", "#c9801f", "#f0ae30", "#ffd955", "#fff3b4")]
WINE = [rgb(c) for c in ("#2c0710", "#5c0f1c", "#9c1f26", "#d8402f", "#ff7a4a", "#ffd9b0")]
SKY = [rgb(c) for c in ("#0b1740", "#17357e", "#2560c0", "#4b98f0", "#9fd8ff", "#f0fbff")]
STEEL = [rgb(c) for c in ("#2a2733", "#4d4a5c", "#7d7a90", "#b0aec2", "#dddcea", "#ffffff")]
S = 6                                              # 何倍の細かさで形を決めるか


def curve(p0, p1, p2, n=14):
    return [((1 - t) ** 2 * p0[0] + 2 * t * (1 - t) * p1[0] + t * t * p2[0], (1 - t) ** 2 * p0[1] + 2 * t * (1 - t) * p1[1] + t * t * p2[1]) for t in (i / n for i in range(n + 1))]


# 左の端はどれも刃のように尖らせ、右へ走る勢いをつける。コの下の棒はヨの足元をくぐり、リの右の払いは弓の形
YO = [[(-9, 9), (47, 0), (60, 4), (58, 17), (40, 17), (3, 22)],
      [(44, 6), (60, 4), (57, 82), (43, 76)],
      [(3, 36), (45, 33), (45, 47), (9, 48)],
      [(-15, 63), (45, 60), (57, 66), (57, 82), (40, 77), (-3, 79)]]
KO = [[(65, 24), (114, 14), (127, 18), (125, 31), (108, 31), (72, 36)],
      [(111, 20), (127, 18), (123, 86), (110, 79)],
      [(62, 68), (111, 65), (123, 71), (123, 86), (106, 80), (70, 83)]]
DO = [[(137, 2), (154, -5), (152, 70), (143, 93), (136, 66)],
      [(152, 24), (182, 46), (175, 60), (152, 45)]]
RI = [[(191, 15), (206, 9), (204, 46), (196, 58), (189, 46)],
      [(217, 4), (228, -10), (238, -13), (234, 2)] + curve((236, 4), (243, 62), (192, 104))[1:] + curve((192, 104), (222, 62), (219, 6))[1:]]
GEMS = [([(161, 9), (168, -1), (176, 6), (169, 18)], WINE), ([(176, 1), (184, -10), (193, -2), (185, 10)], SKY)]


def place(pts, ox, oy):
    """少し前のめりに傾け、右へ行くほど大きくする。"""
    out = []
    for x, y in pts:
        k = 0.93 + 0.10 * (x + 15) / 255
        yy = 42 + (y - 42) * k
        out.append((x - (yy - 42) * 0.16 + ox, yy - x * 0.035 + oy))
    return out


def fill(size, polys):
    im = Image.new("L", (size[0] * S, size[1] * S))
    d = ImageDraw.Draw(im)
    for p in polys:
        d.polygon([(x * S, y * S) for x, y in p], fill=255)
    return np.asarray(im.resize(size, Image.BOX)) > 120


def chisel(rgba, mask, ramp, wide=9):
    """縁から稜線へ上がる面を、左上からの光で段に分ける。"""
    d = nd.distance_transform_edt(np.pad(mask, 1))[1:-1, 1:-1]
    s = nd.gaussian_filter(np.minimum(d, wide), 1.5)
    gy, gx = np.gradient(s)
    n = np.hypot(gx, gy) + 1e-6
    light = np.where(n > 0.3, -(gx * 0.55 + gy * 0.84) / n * -1, 0)      # 上と左を向いた面が明るい
    y, x = np.mgrid[:mask.shape[0], :mask.shape[1]]
    idx = np.select([light > 0.75, light > 0.3, light > -0.2, light > -0.75], [4, 4, 3, 2], 1)
    idx = np.where((n <= 0.3) & mask, 5, idx)                             # 稜線
    streak = ((x + y * 0.6) % 58 > 47) & (idx < 5)                          # 斜めに走る映りこみ
    idx = np.where(streak, idx + 1, idx)
    rim = mask & (d < 1.5)
    up = mask & ~np.roll(mask, 1, 0)
    idx = np.where(rim, np.where(light > 0.2, 5, 0), idx)
    idx = np.where(up, 5, idx)
    pal = np.array(ramp, np.uint8)
    rgba[mask, :3] = pal[np.clip(idx, 0, 5)][mask]
    rgba[mask, 3] = 255


def flat(rgba, mask, c):
    rgba[mask, :3] = c
    rgba[mask, 3] = 255


def grow(m, r):
    k = np.hypot(*np.mgrid[-r:r + 1, -r:r + 1]) <= r + 0.4
    return nd.binary_dilation(m, k)


def down(m, n):
    out = np.zeros_like(m)
    out[n:] = m[:-n] if n else m
    return out


def strokes(rgba, polys, size, ramp, depth=5):
    """一画ずつ塗り、画の重なりに影を入れる。"""
    whole = fill(size, polys)
    back = grow(whole, 2)
    ext = back.copy()
    for i in range(1, depth + 1):
        ext |= down(back, i)
    flat(rgba, grow(ext, 1), INK)
    flat(rgba, ext, WINE[1])
    flat(rgba, down(back, 1) | down(back, 2), WINE[2])
    flat(rgba, back, INK)
    chisel(rgba, whole, ramp)


def spark(rgba, x, y, r):
    for k in range(-r, r + 1):
        for a, b in ((x + k, y), (x, y + k)):
            if 0 <= b < rgba.shape[0] and 0 <= a < rgba.shape[1]:
                rgba[b, a] = (255, 255, 255, 255) if abs(k) < r * 0.7 else GOLD[5] + (255,)
    if r > 3:
        for a in (-1, 1):
            for b in (-1, 1):
                rgba[y + b, x + a] = GOLD[5] + (255,)


def arrow(size, ox, oy):
    """ヨの真ん中の棒から入り、4文字を射抜いて右へ抜ける矢。"""
    a = lambda pts: place(pts, ox, oy)
    y = 41
    shaft = fill(size, [a([(-22, y - 1.6), (262, y - 1.6), (262, y + 1.6), (-22, y + 1.6)])])
    head = fill(size, [a([(284, y), (254, y - 11), (261, y), (254, y + 11)])])
    fl = []
    for k in range(3):
        x = -36 + k * 9
        fl += [a([(x, y - 11), (x + 7, y - 11), (x + 17, y - 1), (x + 10, y - 1)]), a([(x, y + 11), (x + 7, y + 11), (x + 17, y + 1), (x + 10, y + 1)])]
    return shaft, head, fill(size, fl)


W, H, OX, OY = 340, 136, 46, 24


def logo():
    size = (W, H)
    p = lambda polys: [place(q, OX, OY) for q in polys]
    letters = np.zeros((H, W, 4), np.uint8)
    strokes(letters, p(YO + KO + DO + RI), size, GOLD)
    for pts, ramp in GEMS:
        m = fill(size, [place(pts, OX, OY)])
        flat(letters, grow(m, 2) | down(grow(m, 2), 3), INK)
        chisel(letters, m, ramp, 5)
    shot = np.zeros((H, W, 4), np.uint8)
    shaft, head, fl = arrow(size, OX, OY)
    flat(shot, grow(shaft | head | fl, 2), INK)
    flat(shot, shaft, WINE[4]); flat(shot, shaft & down(shaft, 2), WINE[2])
    chisel(shot, head, STEEL, 6)
    chisel(shot, fl, WINE, 4)
    for x, y, r in ((292, 14, 7), (105, 30, 4), (52, 104, 5), (212, 98, 4)):
        spark(letters, x, y, r)
    return Image.fromarray(letters), Image.fromarray(shot)


# ---------------------------------------------------------------- ほかの見出し（ラウンド1〜3・ダウン・コナゴナ・数字）。同じ手描きの画で組む
def sweep(a, b, c, d, e, f):
    """右上から左下へ払う画。a→b→c が外側、d→e→f が戻る内側。"""
    return curve(a, b, c) + curve(d, e, f)


def moved(polys, dx):
    return [[(x + dx, y) for x, y in p] for p in polys]


SHAPES = {
    "ラ": [[(8, 2), (50, -3), (58, 3), (54, 14), (11, 17)], [(-3, 29), (48, 23), (63, 30), (58, 43), (4, 46)], sweep((63, 30), (58, 72), (10, 94), (10, 94), (40, 68), (45, 32))],
    "ウ": [[(24, -9), (39, -14), (37, 14), (25, 14)], [(-3, 15), (50, 9), (65, 16), (60, 29), (2, 32)], [(-3, 15), (13, 14), (12, 42), (2, 50), (-3, 40)], sweep((65, 16), (62, 68), (14, 94), (14, 94), (44, 66), (47, 18))],
    "ン": [[(0, 14), (10, 1), (34, 20), (25, 35)], curve((70, 0), (66, 74), (6, 92)) + [(-3, 78)] + curve((8, 74), (46, 62), (57, 10))],
    "ド": moved(DO, -132) , "コ": moved(KO, -64), "ゴ": moved(KO, -64),
    "ダ": [[(16, -8), (32, -12), (27, 14), (2, 52), (-6, 40)], [(22, 6), (52, 2), (67, 10), (62, 22), (18, 22)], sweep((67, 10), (62, 66), (8, 94), (8, 94), (44, 66), (49, 12)), [(18, 38), (28, 28), (52, 48), (44, 60)]],
    "ナ": [[(-5, 29), (54, 22), (68, 28), (63, 41), (2, 45)], [(27, -10), (44, -16), (43, 28)] + curve((43, 28), (42, 72), (8, 95)) + curve((8, 95), (27, 66), (27, 28))],
    "1": [[(6, 14), (27, -6), (37, -7), (35, 84), (26, 94), (18, 84), (20, 18), (9, 27)]],
    "2": [[(-2, 24), (6, 3), (27, -7), (51, -1), (60, 16), (52, 38), (26, 65), (54, 62), (64, 68), (58, 82), (-6, 88), (-2, 68), (34, 35), (43, 20), (35, 9), (22, 10), (14, 28)]],
    "3": [[(0, 5), (50, -6), (60, -1), (58, 11), (38, 30), (56, 42), (55, 70), (30, 90), (-8, 84), (4, 68), (26, 72), (39, 61), (37, 50), (14, 47), (12, 36), (34, 13), (5, 20)]],
    "4": [[(32, -6), (47, -10), (17, 45), (33, 44), (35, 25), (51, 20), (49, 43), (65, 41), (60, 56), (48, 58), (46, 86), (39, 95), (32, 86), (33, 60), (-6, 64), (-4, 48)]],
    "5": [[(8, 0), (52, -7), (62, -2), (57, 9), (23, 14), (21, 30), (42, 27), (59, 43), (53, 72), (28, 90), (-8, 84), (4, 68), (24, 72), (38, 62), (41, 51), (33, 42), (5, 49)]],
}
WIDE = {"1": 46, " ": 14, "ド": 60, "コ": 66, "ゴ": 66}


def word(text, ramp, scale, crack=False):
    x, polys, gems, tops = 0, [], [], []
    for c in text:
        if c != " ":
            polys += moved(SHAPES[c], x)
            if c in "ドダゴ":
                at = x + {"ド": 0, "ダ": 14, "ゴ": 10}[c]
                gems += [([(px - 130 + at, py - (4 if c == "ド" else 14)) for px, py in g], r) for g, r in GEMS]
        x += WIDE.get(c, 70)
    tilt = lambda q: [((px - (py - 42) * 0.16) * scale + 24, (py - px * 0.035) * scale + 14 + x * 0.035 * scale + 14) for px, py in q]
    size = (int(x * scale) + 60, int(110 * scale + x * 0.035 * scale) + 40)
    art = np.zeros((size[1], size[0], 4), np.uint8)
    strokes(art, [tilt(q) for q in polys], size, ramp, 4)
    for g, r in gems:
        m = fill(size, [tilt(g)])
        flat(art, grow(m, 2), INK)
        chisel(art, m, r if ramp is GOLD else STEEL if ramp is WINE else WINE, 4)
    if crack:
        d = Image.new("L", size)
        q = ImageDraw.Draw(d)
        import random
        rnd = random.Random(5)
        for i in range(9):
            px, py = (i + 0.6) * size[0] / 9, 12
            while py < size[1] - 10:
                nx, ny = px + rnd.randint(-9, 9), py + rnd.randint(5, 11)
                q.line((px, py, nx, ny), fill=255, width=2 if rnd.random() < 0.5 else 1)
                px, py = nx, ny
        flat(art, (np.asarray(d) > 0) & (art[..., 3] > 0), INK)
    im = Image.fromarray(art)
    return im.crop(im.getbbox())


def all_art():
    letters, shot = logo()
    out = {"logo": letters, "logo_arrow": shot}
    for n in "123":
        out["round" + n] = word("ラウンド " + n, GOLD, 0.72)
    out["down"] = word("ダウン", WINE, 0.85)
    out["broken"] = word("コナゴナ", STEEL, 0.72, True)
    for n in "12345":
        out["count" + n] = word(n, GOLD, 0.95)
    return out


if __name__ == "__main__":
    import os
    here = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "hud", "title")
    os.makedirs(here, exist_ok=True)
    for name, im in all_art().items():
        im.save(os.path.join(here, name + ".png"))

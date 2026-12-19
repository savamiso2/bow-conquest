"""Tarot character cards: vertical frame in role colour, single white emblem, roman numeral."""
import math
import numpy as np
from PIL import Image
from shapely.geometry import Polygon, box, LineString
from shapely import affinity
from parts import *
from raster import raster, dilate, erode, hexrgb
from badge import VOID, INK, PAPER, MUTED, ROLE

E = {}


def reg(n):
    def d(f):
        E[n] = f
        return f
    return d


@reg("chariot")
def _():
    return U(chevron((10, 12), 8, 0, 3.6), chevron((18.5, 12), 8, 0, 3.6))


@reg("devil")
def _():
    horn = Polygon([(2.0, 0.5), (9.0, 11.0), (5.4, 13.6)])
    return U(mirror_x(horn), disc((12, 17.0), 5.2))



@reg("tower")
def _():
    body = box(6.0, 7.5, 18.0, 23)
    for x in (6.0, 10.6, 15.2):
        body = U(body, box(x, 2.5, x + 2.8, 7.5))
    crack = LineString([(15.0, 9.5), (10.0, 15.0), (14.0, 15.0), (9.0, 21.5)]).buffer(0.95, join_style=2)
    return body.difference(crack)



@reg("hermit")
def _():
    lamp = Polygon([(12 + 7.4 * math.cos(math.radians(a)), 15 + 7.4 * math.sin(math.radians(a))) for a in range(-90, 270, 60)])
    hole = Polygon([(12, 11.2), (14.6, 15), (12, 18.8), (9.4, 15)])
    return U(lamp.difference(hole), ring((12, 4.2), 3.4, 2.2))



@reg("magician")
def _():
    return U(ring((7.2, 12), 5.6, 2.6), ring((16.8, 12), 5.6, 2.6))


@reg("star")
def _():
    return U(star(C, 11.5, 3.6, 4), star(C, 8.0, 3.2, 4, deg=-45))


@reg("high_priestess")
def _():
    return U(box(3.5, 3, 7.5, 21), box(16.5, 3, 20.5, 21), ko(disc((12, 11), 3.6), disc((13.6, 9.6), 2.6), gap=0.01))


@reg("moon")
def _():
    return disc(C, 10).difference(disc((16.5, 8.5), 8.0))


@reg("fool")
def _():
    return U(ring((12, 14), 8.2, 3.0), disc((12, 2.8), 2.2))


@reg("emperor")
def _():
    crown = Polygon([(2.5, 19), (2.5, 6), (7.25, 12), (12, 4), (16.75, 12), (21.5, 6), (21.5, 19)])
    return U(crown, box(2.5, 20.8, 21.5, 23.2))


@reg("hanged_man")
def _():
    m = affinity.rotate(me((12, 13.5), 15), 180, origin=(12, 13.5))
    return U(box(2, 1.5, 22, 4.0), box(11, 4.0, 13, 6.5), m)


@reg("justice")
def _():
    beam = box(2, 5.6, 22, 7.8)
    pole = box(10.8, 3.0, 13.2, 21.5)
    base = box(6.5, 20.5, 17.5, 23)
    pans = U(arc((5.0, 12.5), 4.2, 0, 180, 4.2), arc((19.0, 12.5), 4.2, 0, 180, 4.2))
    return U(beam, pole, base, pans)


@reg("temperance")
def _():
    return U(Polygon([(4, 2.5), (20, 2.5), (12, 11.2)]), Polygon([(4, 21.5), (20, 21.5), (12, 12.8)]))


@reg("sun")
def _():
    g = disc(C, 5.6)
    for k in range(8):
        g = U(g, rot(Polygon([(10.6, 4.2), (13.4, 4.2), (12, 0.6)]).buffer(0), k * 45))
        g = U(g, rot(box(11.0, 2.2, 13.0, 4.6), k * 45))
    return g


@reg("wheel_of_fortune")
def _():
    g = U(ring(C, 11, 2.6), disc(C, 2.6))
    spokes = None
    for k in range(4):
        s = rot(box(11.0, 1.0, 13.0, 23.0), k * 45)
        spokes = s if spokes is None else U(spokes, s)
    return U(g, spokes.difference(disc(C, 4.6)).intersection(disc(C, 9)))


# 3x5 pixel roman numerals
ROMAN = {
    "I": ["#", "#", "#", "#", "#"],
    "V": ["#.#", "#.#", "#.#", "#.#", ".#."],
    "X": ["#.#", "#.#", ".#.", "#.#", "#.#"],
    "0": ["###", "#.#", "#.#", "#.#", "###"],
}

W, H = 40, 40
CW, CH = 28, 38


def numeral_mask(text):
    cols = []
    for i, ch in enumerate(text):
        g = ROMAN[ch]
        if i:
            cols.append([False] * 5)
        for x in range(len(g[0])):
            cols.append([g[y][x] == "#" for y in range(5)])
    return np.array(cols, bool).T  # 5 x w


def card(aid, numeral, role, state="ready"):
    rim, dark, _ = ROLE[role]
    if state == "locked":
        rim, dark = MUTED, "#3a2236"
    x0 = (W - CW) // 2
    frame = np.zeros((H, W), bool)
    frame[1:CH + 1, x0:x0 + CW] = True
    # chamfer corners by 2 dots
    for dy in range(2):
        for dx in range(2 - dy):
            for (yy, xx) in ((1 + dy, x0 + dx), (1 + dy, x0 + CW - 1 - dx), (CH - dy, x0 + dx), (CH - dy, x0 + CW - 1 - dx)):
                frame[yy, xx] = False
    rim_m = erode(frame, 1)
    ink_m = erode(rim_m, 2)
    inner = ink_m & ~erode(ink_m, 1)
    # emblem 20px in the middle-lower part
    em = raster(E[aid](), 20)
    gm = np.zeros((H, W), bool)
    gm[12:32, 10:30] = em
    num = numeral_mask(numeral)
    nm = np.zeros((H, W), bool)
    nx = (W - num.shape[1]) // 2
    nm[6:11, nx:nx + num.shape[1]] = num
    bar = np.zeros((H, W), bool)
    bar[33, 15:25] = True
    glyph = (gm | nm) & erode(ink_m, 1)
    img = np.zeros((H, W, 4), np.uint8)
    img[frame] = hexrgb(VOID)
    img[rim_m] = hexrgb(rim)
    img[ink_m] = hexrgb(INK)
    img[inner] = hexrgb(dark)
    img[dilate(glyph, 1) & ink_m] = hexrgb(VOID)
    img[glyph] = hexrgb(PAPER if state != "locked" else MUTED)
    img[bar & ink_m] = hexrgb(rim)
    return Image.fromarray(img, "RGBA")


if __name__ == "__main__":
    import sys
    from catalog import ARCANA
    Z = 4
    sheet = Image.new("RGBA", (8 + 15 * (W * Z // 1 - 40 + 8) + 40, 8 + H * Z * 2 + 16), (60, 44, 64, 255))
    step = (CW + 4) * Z
    sheet = Image.new("RGBA", (8 + 8 * step, 8 + 2 * (H * Z + 8)), (60, 44, 64, 255))
    for i, a in enumerate(ARCANA):
        im = card(a[0], a[1], a[3]).resize((W * Z, H * Z), Image.NEAREST)
        sheet.alpha_composite(im, (8 + (i % 8) * step - (W - CW) // 2 * Z, 8 + (i // 8) * (H * Z + 8)))
    sheet.save(sys.argv[1])

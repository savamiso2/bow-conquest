"""40x40 flat badges. Layers: void outline, rim, ink, 1-dot inner line, glyph with void outline."""
import numpy as np
from PIL import Image
from shapely.geometry import Polygon, Point, box
from raster import raster, dilate, erode, hexrgb
from parts import disc
import math

VOID = "#120a17"
INK = "#22152a"
PAPER = "#ffe8c8"
MUTED = "#553049"

# role colours (rim, darker tone, active fill)
ROLE = {
    "ASSAULT": ("#e2595e", "#8c2f3d", "#3a1a26"),
    "SNIPER": ("#a97ae0", "#5e3d8c", "#2e1a3e"),
    "RECON": ("#ffd84a", "#9a7424", "#3a2a1e"),
    "DEFENSE": ("#6fb3c8", "#356a86", "#1a2636"),
    "SUPPORT": ("#7fd48a", "#3d7a4e", "#1c2e26"),
    "NEUTRAL": ("#d8c6b0", "#6e5a5e", "#2e2230"),
}

N = 40


def container(shape):
    c = (20, 20)
    if shape == "circle":
        g = disc(c, 19.3)
    elif shape == "diamond":
        g = Polygon([(20, 0.2), (39.8, 20), (20, 39.8), (0.2, 20)])
    elif shape == "hexagon":
        g = Polygon([(20 + 19.8 * math.cos(math.radians(a)), 20 + 19.8 * math.sin(math.radians(a))) for a in range(-90, 270, 60)])
    elif shape == "square":
        g = box(1.2, 1.2, 38.8, 38.8).buffer(-5).buffer(5, resolution=32)
    else:
        raise ValueError(shape)
    m = raster(g, N, units=40)
    return m | m[:, ::-1]


def glyph_mask(geom, shape):
    size = 27 if shape == "diamond" else (28 if shape == "hexagon" else 30)
    m = raster(geom, size)
    out = np.zeros((N, N), bool)
    o = (N - size) // 2
    out[o:o + size, o:o + size] = m
    return out


def badge(geom, shape, role, state="ready"):
    rim, dark, active_fill = ROLE[role]
    cm = container(shape)
    dg = shape != "diamond"
    rim_m = erode(cm, 1, diag=dg)
    ink_m = erode(rim_m, 2 if dg else 3, diag=dg)
    inner_line = ink_m & ~erode(ink_m, 1, diag=dg)
    g = glyph_mask(geom, shape) & erode(ink_m, 1, diag=dg)
    g_out = dilate(g, 1) & ink_m
    img = np.zeros((N, N, 4), np.uint8)

    def put(mask, col):
        img[mask] = hexrgb(col)

    if state == "cooldown":
        rim, dark, fill, glyph = MUTED, "#3a2236", INK, MUTED
    elif state == "active":
        fill, glyph = active_fill, rim
    else:
        fill, glyph = INK, PAPER
    put(cm, VOID)
    put(rim_m, rim)
    put(ink_m, fill)
    put(inner_line, dark)
    put(g_out, VOID)
    put(g, glyph)
    return Image.fromarray(img, "RGBA")


def fill_level(img_ready, img_cd, level, levels):
    """ult charge: bottom part ready colours, top part cooldown colours"""
    a = np.array(img_cd).copy()
    b = np.array(img_ready)
    rows = int(round(N * level / levels))
    if rows > 0:
        a[N - rows:, :] = b[N - rows:, :]
    return Image.fromarray(a, "RGBA")

"""shapely -> dots. 8x supersample, BOX downsample, threshold ~120. No antialiasing."""
import numpy as np
from PIL import Image, ImageDraw
from shapely.geometry import Polygon, MultiPolygon, GeometryCollection

SS = 8


def _polys(g):
    if g.is_empty:
        return []
    if isinstance(g, Polygon):
        return [g]
    if isinstance(g, (MultiPolygon, GeometryCollection)):
        out = []
        for x in g.geoms:
            out += _polys(x)
        return out
    return []


def raster(g, px, units=24.0, thr=120, ox=0.0, oy=0.0):
    """rasterize geometry in grid units to a px*px boolean mask"""
    big = px * SS
    s = big / units
    im = Image.new("L", (big, big), 0)
    dr = ImageDraw.Draw(im)
    for p in _polys(g):
        dr.polygon([((x + ox) * s, (y + oy) * s) for x, y in p.exterior.coords], fill=255)
        for h in p.interiors:
            dr.polygon([((x + ox) * s, (y + oy) * s) for x, y in h.coords], fill=0)
    small = im.resize((px, px), Image.BOX)
    return np.array(small) >= thr


def dilate(m, n=1, diag=True):
    for _ in range(n):
        o = m.copy()
        o[1:, :] |= m[:-1, :]
        o[:-1, :] |= m[1:, :]
        o[:, 1:] |= m[:, :-1]
        o[:, :-1] |= m[:, 1:]
        if diag:
            o[1:, 1:] |= m[:-1, :-1]
            o[:-1, :-1] |= m[1:, 1:]
            o[1:, :-1] |= m[:-1, 1:]
            o[:-1, 1:] |= m[1:, :-1]
        m = o
    return m


def erode(m, n=1, diag=False):
    return ~dilate(~m, n, diag)


def hexrgb(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)

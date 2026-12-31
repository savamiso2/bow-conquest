"""ロゴ用の道具。座標は原寸のドット。8倍で塗って半分以上かかったドットだけ残す。"""
import math
import numpy as np
from PIL import Image, ImageDraw
SS = 8

def rgb(h): return tuple(int(h[i:i+2], 16) for i in (1, 3, 5))

class Logo:
    def __init__(s, w, h):
        s.w, s.h = w, h
        s.px = np.zeros((h, w, 4), np.uint8)
    def mask(s, polys, tf=None):
        im = Image.new("L", (s.w*SS, s.h*SS)); d = ImageDraw.Draw(im)
        for p in polys:
            if tf: p = [tf(x, y) for x, y in p]
            d.polygon([(x*SS, y*SS) for x, y in p], fill=255)
        a = np.asarray(im.resize((s.w, s.h), Image.BOX))
        return a >= 128
    def put(s, m, c): s.px[m] = (*rgb(c), 255)
    def image(s): return Image.fromarray(s.px, "RGBA")

def sh(m, dx, dy):
    o = np.zeros_like(m); h, w = m.shape
    o[max(dy,0):h+min(dy,0), max(dx,0):w+min(dx,0)] = m[max(-dy,0):h+min(-dy,0), max(-dx,0):w+min(-dx,0)]
    return o
def grow(m, r):
    o = m.copy()
    for dy in range(-r, r+1):
        for dx in range(-r, r+1):
            if dx*dx+dy*dy <= r*r+r*.6: o |= sh(m, dx, dy)
    return o
def shrink(m, r): return ~grow(~m, r)
def extrude(m, dx, dy):
    o = m.copy(); n = max(abs(dx), abs(dy))
    for i in range(1, n+1): o |= sh(m, round(dx*i/n), round(dy*i/n))
    return o
def box(x0, y0, x1, y1): return [(x0,y0),(x1,y0),(x1,y1),(x0,y1)]
def rot(cx, cy, deg, k=1, dx=0, dy=0):
    a = math.radians(deg); c, n = math.cos(a)*k, math.sin(a)*k
    return lambda x, y: (cx+dx+(x-cx)*c-(y-cy)*n, cy+dy+(x-cx)*n+(y-cy)*c)
def skew(yc, k): return lambda x, y: (x+(yc-y)*k, y)
def chain(*f):
    def g(x, y):
        for q in f: x, y = q(x, y)
        return x, y
    return g
def bands(w, h, spec, k=1.0):
    """斜めの照り。spec=[(位置,幅)]"""
    yy, xx = np.mgrid[:h, :w]; t = xx+yy*k; o = np.zeros((h, w), bool)
    for p, q in spec: o |= (t >= p) & (t < p+q)
    return o
def spark(L, x, y, r, c="#fffbe0"):
    for i in range(-r, r+1):
        for X, Y in ((x+i, y), (x, y+i)):
            if 0<=X<L.w and 0<=Y<L.h: L.px[Y, X] = (*rgb(c), 255)
    for a in (-1, 1):
        for b in (-1, 1): L.px[y+b, x+a] = (*rgb(c), 255)

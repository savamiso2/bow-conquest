"""Glyph parts on a 24-unit grid (y down, center 12,12). Solid masses, true arcs, 15-degree angles."""
import math
from shapely.geometry import Polygon, Point, LineString, box, MultiPolygon
from shapely.ops import unary_union
from shapely import affinity

C = (12.0, 12.0)
GAP = 1.8  # >= 2 dots at 30px


def U(*gs):
    return unary_union([g for g in gs if g is not None and not g.is_empty])


def ko(base, *cutters, gap=GAP):
    """knock-out: separate parts with a gap instead of an outline"""
    for c in cutters:
        base = base.difference(c.buffer(gap, join_style=2, mitre_limit=3))
    return base


def layer(*parts, gap=GAP):
    """later parts sit on top of earlier parts, earlier ones get knocked out"""
    out = None
    for p in parts:
        out = p if out is None else U(ko(out, p, gap=gap), p)
    return out


def rot(g, deg, origin=C):
    return affinity.rotate(g, deg, origin=origin)


def mv(g, dx, dy):
    return affinity.translate(g, dx, dy)


def mirror_x(g, cx=12.0):
    """exact left-right symmetry: keep the left half and mirror it"""
    left = g.intersection(box(-50, -50, cx, 50))
    return U(left, affinity.scale(left, -1, 1, origin=(cx, 0)))


def dirv(deg):
    a = math.radians(deg)
    return math.cos(a), math.sin(a)


def arrow(tip, deg, length, head=6.5, shaft=2.6, barbed=True):
    """deg: direction the arrow flies (0 = right, 90 = down)."""
    dx, dy = dirv(deg)
    nx, ny = -dy, dx
    tx, ty = tip
    hw = head * math.tan(math.radians(30)) * 1.15
    back = head * (0.72 if barbed else 1.0)
    pts = [(tx, ty),
           (tx - dx * head + nx * hw, ty - dy * head + ny * hw),
           (tx - dx * back, ty - dy * back),
           (tx - dx * head - nx * hw, ty - dy * head - ny * hw)]
    hd = Polygon(pts)
    sx, sy = tx - dx * (back - 0.3), ty - dy * (back - 0.3)
    ex, ey = tx - dx * length, ty - dy * length
    sh = LineString([(sx, sy), (ex, ey)]).buffer(shaft / 2, cap_style=2)
    return U(hd, sh)


def arrow_head(tip, deg, head=6.5):
    dx, dy = dirv(deg)
    nx, ny = -dy, dx
    tx, ty = tip
    hw = head * math.tan(math.radians(30)) * 1.15
    return Polygon([(tx, ty), (tx - dx * head + nx * hw, ty - dy * head + ny * hw),
                    (tx - dx * head * 0.72, ty - dy * head * 0.72),
                    (tx - dx * head - nx * hw, ty - dy * head - ny * hw)])


def disc(c, r):
    return Point(c).buffer(r, resolution=64)


def ring(c, R, w=2.6):
    return disc(c, R).difference(disc(c, R - w))


def target(c, R, w=2.6, dot=None):
    if dot is None:
        dot = max(1.6, R - w - 2.0)
    return U(ring(c, R, w), disc(c, dot))


def arc(c, r_out, a0, a1, w=2.6):
    """ring sector between angles a0..a1 (degrees, 0 = right, 90 = down), radial cuts"""
    cx, cy = c
    big = r_out * 3
    pts = [(cx, cy)]
    steps = max(2, int(abs(a1 - a0) / 5) + 1)
    for i in range(steps + 1):
        a = math.radians(a0 + (a1 - a0) * i / steps)
        pts.append((cx + math.cos(a) * big, cy + math.sin(a) * big))
    wedge = Polygon(pts)
    return ring(c, r_out, w).intersection(wedge)


def me(c, s=10.0):
    cx, cy = c
    head = disc((cx, cy - 0.30 * s), 0.21 * s)
    top, bot = cy + 0.10 * s, cy + 0.52 * s
    body = Polygon([(cx - 0.26 * s, top), (cx + 0.26 * s, top), (cx + 0.42 * s, bot), (cx - 0.42 * s, bot)])
    return U(head, body)


def wall(c, w, h, ch=1.4):
    cx, cy = c
    x0, x1, y0, y1 = cx - w / 2, cx + w / 2, cy - h / 2, cy + h / 2
    return Polygon([(x0 + ch, y0), (x1 - ch, y0), (x1, y0 + ch), (x1, y1 - ch), (x1 - ch, y1),
                    (x0 + ch, y1), (x0, y1 - ch), (x0, y0 + ch)])


def chevron(c, s, deg=0, t=2.8):
    """fat chevron pointing toward deg. apex at c. ends cut parallel."""
    cx, cy = c
    v = LineString([(cx - s, cy - s), (cx, cy), (cx - s, cy + s)]).buffer(t / 2, cap_style=3, join_style=2, mitre_limit=5)
    v = v.intersection(box(cx - s, -100, 100, 100))
    return rot(v, deg, origin=(cx, cy))


def plus(c, s, t=3.4):
    cx, cy = c
    return U(box(cx - s, cy - t / 2, cx + s, cy + t / 2), box(cx - t / 2, cy - s, cx + t / 2, cy + s))


def star(c, R, r, n=4, deg=-90):
    cx, cy = c
    pts = []
    for i in range(n * 2):
        a = math.radians(deg + 180 / n * i)
        rr = R if i % 2 == 0 else r
        pts.append((cx + math.cos(a) * rr, cy + math.sin(a) * rr))
    return Polygon(pts)


def drop(c, r, up=True):
    """circle with a 60-degree point"""
    cx, cy = c
    d = r / math.sin(math.radians(30))
    tip = (cx, cy - d) if up else (cx, cy + d)
    ang = math.radians(60)
    a = (cx - r * math.cos(math.radians(30)), cy - (r * math.sin(math.radians(30))) * (1 if up else -1))
    b = (cx + r * math.cos(math.radians(30)), a[1])
    return U(disc(c, r), Polygon([tip, a, b]))


def poly(*pts):
    return Polygon(pts)


def bar(p0, p1, t=2.6, cap=2):
    return LineString([p0, p1]).buffer(t / 2, cap_style=cap, join_style=2)


def flag(c, s=10.0, t=2.4):
    """pole + pennant. c = pole foot"""
    cx, cy = c
    pole = box(cx - t / 2, cy - s, cx + t / 2, cy)
    pen = Polygon([(cx + t / 2 + GAP * 0.0, cy - s), (cx + t / 2 + s * 0.75, cy - s * 0.78),
                   (cx + t / 2, cy - s * 0.52)])
    return U(pole, pen)


def eye(c, w, h, pupil=None):
    cx, cy = c
    # vesica from two big true circles
    r = (w * w / 4 + h * h / 4) / h
    up = disc((cx, cy + r - h / 2), r)
    dn = disc((cx, cy - r + h / 2), r)
    lens = up.intersection(dn)
    if pupil is None:
        pupil = h * 0.26
    hole = disc(c, pupil + GAP)
    return U(lens.difference(hole), disc(c, pupil))

"""3D models for placed gadgets (ItemDisplay, FIXED context).

Design space: 1 unit = 1 px (1/16 block), y up, ground at y=0, footprint centred on x=z=0.
Each model is scaled by k to fit Minecraft's -16..32 element range and blown back up with display.fixed,
so the in-game size is exactly the design size. Every face gets its own painted patch in a per-model atlas
(1 texel = 1 design px): 3-tone shading by face direction, dark outline, top-edge highlight, wear and grime.

Run via build_pack.py (write_all) or alone for previews: python3 gadget_models.py out.png
"""
import json, math, os, random
import numpy as np
from PIL import Image, ImageDraw

# ------------------------------------------------------------------ materials
# ramp: dark, mid, light, highlight ; style decides the surface detail
MAT = {
    "wood":    (("#3b2418", "#6a4128", "#8f5d38", "#b07a4c"), "wood"),
    "iron":    (("#24232c", "#3e3d4a", "#5e5d6e", "#9a99ad"), "metal"),
    "steel":   (("#1d2230", "#33405a", "#4f6384", "#8ea6c8"), "metal"),
    "gold":    (("#5a3a12", "#a8741f", "#e0a93a", "#ffe08a"), "metal"),
    "stone":   (("#2c2830", "#4a4450", "#6a6270", "#8a8290"), "stone"),
    "rope":    (("#4a3a26", "#7c6444", "#a68a5e", "#c8ad7e"), "rope"),
    "cloth":   (("#5c5c5c", "#9a9a9a", "#d0d0d0", "#f0f0f0"), "cloth"),   # tinted by team colour
    "paper":   (("#7a6448", "#c4a882", "#ffe8c8", "#fff6e6"), "cloth"),
    "crystal": (("#3a1d5c", "#7a45b8", "#b07ae8", "#ead2ff"), "crystal"),
    "soul":    (("#1c6a78", "#3ec8d8", "#9af4ff", "#e8ffff"), "glow"),
    "glass":   (("#1a2a30", "#2c4650", "#46707c", "#8ec6d0"), "glass"),
    "ink":     (("#120a17", "#22152a", "#3a2a44", "#553049"), "metal"),
    "feather": (("#5a4a3c", "#b8a690", "#e8dccb", "#ffffff"), "cloth"),
    "redwax":  (("#4a1018", "#8c2f3d", "#e2595e", "#ff9a9a"), "metal"),
    "gem":     (("#103a5a", "#2f86c8", "#6fc8f0", "#d8f4ff"), "glow"),
}


def rgb(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


class Model:
    def __init__(self, name, seed=1):
        self.name = name
        self.els = []
        self.rng = random.Random(seed)

    def box(self, a, b, mat, rot=None, tint=False, glow=0, faces=None, alpha_holes=None):
        """a, b: opposite corners. rot = (axis, angle, (ox, oy, oz))."""
        x0, y0, z0 = (min(a[i], b[i]) for i in range(3))
        x1, y1, z1 = (max(a[i], b[i]) for i in range(3))
        self.els.append(dict(f=(x0, y0, z0), t=(x1, y1, z1), mat=mat, rot=rot, tint=tint, glow=glow,
                             faces=faces or ["north", "south", "east", "west", "up", "down"], holes=alpha_holes))
        return self

    def c(self, cx, y, cz, w, h, d, mat, **kw):
        """centred box: w along x, d along z, from y to y+h."""
        return self.box((cx - w / 2, y, cz - d / 2), (cx + w / 2, y + h, cz + d / 2), mat, **kw)


# ------------------------------------------------------------------ the gadgets

def war_banner():
    m = Model("war_banner", 11)
    # stepped stone foot with iron rivets
    m.c(0, 0, 0, 8, 1.5, 8, "stone")
    m.c(0, 1.5, 0, 6, 1, 6, "stone")
    m.c(0, 2.5, 0, 3.6, 1, 3.6, "iron")
    for sx in (-3.25, 3.25):
        for sz in (-3.25, 3.25):
            m.c(sx, 1.5, sz, 1, 0.5, 1, "iron", faces=["north", "south", "east", "west", "up"])
    # pole with iron bands
    m.c(0, 3.5, 0, 2, 31, 2, "wood")
    for y in (8, 20, 31):
        m.c(0, y, 0, 2.5, 1, 2.5, "iron")
    # crossbar and gold caps
    m.c(0, 33, 0, 15, 1.5, 1.5, "wood")
    for sx in (-8, 8):
        m.c(sx, 32.75, 0, 1.5, 2, 2, "gold")
    # finial: gold spear point
    m.c(0, 34.5, 0, 3, 1, 3, "gold")
    m.c(0, 35.5, 0, 2, 1.5, 2, "gold")
    m.c(0, 37, 0, 1, 2, 1, "gold")
    # hanging rings
    for sx in (-5, 0, 5):
        m.c(sx, 31.5, 0, 1, 1.5, 0.8, "iron")
    # cloth (team tinted): main field + swallowtail
    m.c(0, 17, 0.9, 12, 14.5, 0.6, "cloth", tint=True)
    m.c(-3.5, 13.5, 0.9, 5, 3.5, 0.6, "cloth", tint=True)
    m.c(3.5, 13.5, 0.9, 5, 3.5, 0.6, "cloth", tint=True)
    m.c(-4.5, 11.5, 0.9, 3, 2, 0.6, "cloth", tint=True)
    m.c(4.5, 11.5, 0.9, 3, 2, 0.6, "cloth", tint=True)
    # gold border stripe and chevron emblem on the front
    m.c(0, 29.5, 1.3, 12, 1, 0.3, "gold", faces=["north", "south", "up", "down", "east", "west"])
    m.c(0, 20.5, 1.3, 1.2, 5.5, 0.3, "gold")                  # arrow shaft
    for i, (x, y) in enumerate(((-3, 23), (-2, 24), (-1, 25), (0, 26), (1, 25), (2, 24), (3, 23))):
        m.c(x, y, 1.3, 1.2, 1.2, 0.3, "gold")                      # pixel arrowhead
    for x in (-1.5, 1.5):
        m.c(x, 19.5, 1.3, 1.2, 1.6, 0.3, "gold")                   # fletching
    # tie rope
    m.c(1.4, 24, 0, 0.8, 3, 0.8, "rope")
    return m


def hang_trap():
    m = Model("hang_trap", 7)
    # rope net: 5 x 5 strands, slightly raised
    for i in range(5):
        p = -8 + i * 4
        m.c(p, 0.4, 0, 0.9, 0.7, 18, "rope", faces=["north", "south", "east", "west", "up"])
        m.c(0, 0.5, p, 18, 0.7, 0.9, "rope", faces=["north", "south", "east", "west", "up"])
    # knots at crossings of the inner grid
    for i in (-4, 0, 4):
        for j in (-4, 0, 4):
            m.c(i, 0.4, j, 1.6, 1.0, 1.6, "rope")
    # corner stakes with iron caps and rope loops
    for sx in (-9.5, 9.5):
        for sz in (-9.5, 9.5):
            m.c(sx, 0, sz, 2, 2.5, 2, "wood")
            m.c(sx, 2.5, sz, 2.4, 0.8, 2.4, "iron")
            m.c(sx * 0.93, 0.6, sz * 0.93, 1.2, 1.2, 1.2, "rope")
    # centre hook that springs the trap
    m.c(0, 0.4, 0, 3, 1.4, 3, "iron")
    m.c(0, 1.8, 0, 1, 2.2, 1, "iron")
    m.c(0.75, 3.4, 0, 1.5, 0.8, 0.8, "iron")
    return m


def lantern_trap():
    m = Model("lantern_trap", 5)
    # spike and three splayed feet
    m.c(0, 0, 0, 1.2, 2, 1.2, "iron")
    m.c(0, 0, 0, 5, 0.6, 1.2, "iron")
    m.c(0, 0, 0, 1.2, 0.6, 5, "iron")
    m.c(0, 0.6, 0, 3.5, 1, 3.5, "iron")
    # lantern: bottom plate, glass, glowing soul flame, corner posts, cap, handle
    m.c(0, 1.6, 0, 6, 1, 6, "ink")
    m.c(0, 2.6, 0, 3.6, 4.6, 3.6, "soul", glow=15)                # the flame fills the cage
    m.c(0, 2.6, 0, 4.4, 0.8, 4.4, "glass")
    m.c(0, 4.6, 0, 4.4, 0.6, 4.4, "iron")                           # cage band
    for sx in (-2.5, 2.5):
        for sz in (-2.5, 2.5):
            m.c(sx, 2.6, sz, 1, 4.6, 1, "iron")
    m.c(0, 7.2, 0, 6, 1, 6, "ink")
    m.c(0, 8.2, 0, 4, 1, 4, "iron")
    m.c(0, 9.2, 0, 2, 0.6, 2, "iron")
    m.c(-1.5, 9.8, 0, 0.8, 1.6, 0.8, "iron")
    m.c(1.5, 9.8, 0, 0.8, 1.6, 0.8, "iron")
    m.c(0, 11.4, 0, 3.8, 0.8, 0.8, "iron")
    # rivets on the cap
    for sx in (-2.2, 2.2):
        m.c(sx, 7.4, 2.8, 0.8, 0.6, 0.6, "gold")
    return m


def sonar_arrow():
    m = Model("sonar_arrow", 3)
    piv = (0, 0, 0)
    tilt = ("x", 22.5, piv)
    # crystal head half buried, shaft, binding, fletching (all tilted together)
    m.c(0, -1, 0, 3, 3, 3, "crystal", rot=tilt, glow=10)
    m.c(0, 2, 0, 2, 1.5, 2, "crystal", rot=tilt, glow=10)
    m.c(0, 3.5, 0, 1, 10, 1, "wood", rot=tilt)
    m.c(0, 5, 0, 1.5, 1, 1.5, "gold", rot=tilt)
    m.c(0, 9.5, 0, 1.5, 0.8, 1.5, "rope", rot=tilt)
    m.c(0, 10.5, 0, 4, 3, 0.3, "feather", rot=tilt)
    m.c(0, 10.5, 0, 0.3, 3, 4, "feather", rot=tilt)
    m.c(0, 13.5, 0, 1.3, 0.8, 1.3, "wood", rot=tilt)
    # ring of amethyst shards around the hit point
    pts = [(3.5, 0), (-3, 2.5), (-1, -3.8), (2.5, 3.2), (-3.8, -1.2)]
    for i, (x, z) in enumerate(pts):
        h = 2.5 + (i % 3)
        m.c(x, 0, z, 1.6, h, 1.6, "crystal", rot=("y", 45 if i % 2 else 22.5, (x, 0, z)), glow=8)
        m.c(x, h, z, 0.8, 1, 0.8, "crystal", rot=("y", 45 if i % 2 else 22.5, (x, 0, z)), glow=8)
    # cracked ground plate
    m.c(0, 0, 0, 7, 0.4, 7, "stone", faces=["north", "south", "east", "west", "up"])
    return m


def edict_stake():
    m = Model("edict_stake", 9)
    # stone footing, driven spikes
    m.c(0, 0, 0, 7, 1.5, 7, "stone")
    m.c(0, 1.5, 0, 5.5, 1, 5.5, "stone")
    for sx, sz in ((-3.8, 0), (3.8, 0), (0, -3.8), (0, 3.8)):
        m.c(sx, 0, sz, 1, 2.2, 1, "iron")
    # tapered steel column
    m.c(0, 2.5, 0, 4, 8, 4, "steel")
    m.c(0, 10.5, 0, 3.4, 7, 3.4, "steel")
    m.c(0, 17.5, 0, 2.8, 3, 2.8, "steel")
    for y in (2.5, 10, 17):
        m.c(0, y, 0, 4.6 - (y - 2.5) * 0.08, 1, 4.6 - (y - 2.5) * 0.08, "gold")
    # edict plaque with red wax seal on the front
    m.c(0, 11.5, 1.9, 3, 4.5, 0.5, "paper")
    m.c(0, 15.8, 1.95, 3.6, 0.8, 0.8, "wood")
    m.c(0, 11.2, 1.95, 3.6, 0.8, 0.8, "wood")
    m.c(0, 12.2, 2.2, 1.4, 1.4, 0.4, "redwax")
    # crown top with four points and a gem
    m.c(0, 20.5, 0, 4.4, 1.5, 4.4, "gold")
    for sx, sz in ((-1.7, -1.7), (1.7, -1.7), (-1.7, 1.7), (1.7, 1.7)):
        m.c(sx, 22, sz, 1, 1.8, 1, "gold")
    m.c(0, 22, 0, 2.4, 1, 2.4, "gold")
    m.c(0, 23, 0, 1.6, 1.6, 1.6, "gem", glow=12)
    return m


BUILDERS = [war_banner, hang_trap, lantern_trap, sonar_arrow, edict_stake]
NAMES_JA = {"war_banner": "進軍旗", "hang_trap": "吊り網", "lantern_trap": "ランタン罠", "sonar_arrow": "聴診矢", "edict_stake": "勅令の杭"}


# ------------------------------------------------------------------ painting

def face_dims(e, face):
    (x0, y0, z0), (x1, y1, z1) = e["f"], e["t"]
    w, h, d = x1 - x0, y1 - y0, z1 - z0
    return {"north": (w, h), "south": (w, h), "east": (d, h), "west": (d, h), "up": (w, d), "down": (w, d)}[face]


def paint(rng, mat, face, tw, th, tint):
    ramp, style = MAT[mat]
    dk, md, lt, hi = (np.array(rgb(c), float) for c in ramp)
    base = {"up": lt, "down": dk, "north": md, "south": md, "east": md * 0.88 + dk * 0.12, "west": md * 0.88 + dk * 0.12}[face]
    img = np.tile(base, (th, tw, 1))
    side = face not in ("up", "down")
    # surface detail
    if style == "wood":
        for x in range(tw):
            if rng.random() < 0.35:
                img[:, x] = img[:, x] * 0.86 + dk * 0.14
        for _ in range(max(1, tw * th // 18)):
            img[rng.randrange(th), rng.randrange(tw)] = dk
    elif style == "metal":
        if tw >= 3 and th >= 3:
            for _ in range(max(1, tw * th // 30)):
                y, x, n = rng.randrange(th), rng.randrange(tw), rng.randint(1, 3)
                img[y, x:x + n] = img[y, x:x + n] * 0.5 + hi * 0.5
    elif style == "stone":
        for _ in range(max(1, tw * th // 6)):
            y, x = rng.randrange(th), rng.randrange(tw)
            img[y, x] = img[y, x] * 0.7 + (dk if rng.random() < 0.6 else lt) * 0.3
        if tw >= 5 and th >= 3:
            y, x = rng.randrange(th), rng.randrange(tw - 3)
            for k in range(3):
                img[min(th - 1, y + (k % 2)), x + k] = dk
    elif style == "rope":
        for y in range(th):
            for x in range(tw):
                if (x + y) % 3 == 0:
                    img[y, x] = img[y, x] * 0.75 + dk * 0.25
    elif style == "cloth":
        if side and th >= 4:
            for y in range(0, th, 3):
                img[y, :] = img[y, :] * 0.92 + dk * 0.08
    elif style == "crystal":
        for x in range(tw):
            for y in range(th):
                if (x - y) % 4 == 0:
                    img[y, x] = img[y, x] * 0.6 + hi * 0.4
    elif style == "glow":
        img[:] = img * 0.6 + lt * 0.4
        if tw >= 2 and th >= 2:
            img[th // 2, tw // 2] = hi
    elif style == "glass":
        for k in range(min(tw, th)):
            if k % 3 == 0:
                img[min(th - 1, k), min(tw - 1, k)] = hi * 0.6 + img[0, 0] * 0.4

    # edges: dark outline, top highlight on sides, wear on corners, grime at the bottom
    if tw >= 3 and th >= 3 and style not in ("glow",):
        img[0, :] = img[0, :] * 0.45 + dk * 0.55
        img[-1, :] = img[-1, :] * 0.45 + dk * 0.55
        img[:, 0] = img[:, 0] * 0.45 + dk * 0.55
        img[:, -1] = img[:, -1] * 0.45 + dk * 0.55
        if side:
            img[1, 1:-1] = img[1, 1:-1] * 0.45 + hi * 0.55
            if th >= 5:
                img[-2, 1:-1] = img[-2, 1:-1] * 0.75 + dk * 0.25  # grime
        if style in ("metal", "wood") and rng.random() < 0.6:
            y, x = rng.choice([(1, 1), (1, tw - 2), (th - 2, 1), (th - 2, tw - 2)])
            img[y, x] = hi  # chipped paint / worn edge
    elif side and th >= 2 and style not in ("glow",):
        img[0, :] = img[0, :] * 0.5 + hi * 0.5
    out = np.clip(img, 0, 255).astype(np.uint8)
    if style == "glass":
        out[:, :, 3] = 255  # opaque, glass look comes from colour (keeps sorting simple)
    return out


class AtlasFull(Exception):
    pass


class Atlas:
    def __init__(self, size):
        self.size = size
        self.img = np.zeros((size, size, 4), np.uint8)
        self.x = self.y = self.row = 0

    def put(self, patch):
        h, w = patch.shape[:2]
        if self.x + w > self.size:
            self.x, self.y, self.row = 0, self.y + self.row, 0
        if self.y + h > self.size:
            raise AtlasFull()
        self.img[self.y:self.y + h, self.x:self.x + w] = patch
        r = (self.x, self.y, self.x + w, self.y + h)
        self.x += w
        self.row = max(self.row, h)
        return r


def bake(m):
    """returns (model json dict, atlas PIL image, per-face texture patches for the preview)"""
    for size in (32, 64, 128, 256):
        try:
            at = Atlas(size)
            uv = []
            rng = random.Random(m.rng.random())
            for e in m.els:
                fu = {}
                for face in e["faces"]:
                    w, h = face_dims(e, face)
                    tw, th = max(1, round(w)), max(1, round(h))
                    patch = paint(rng, e["mat"], face, tw, th, e["tint"])
                    fu[face] = (at.put(patch), patch)
                uv.append(fu)
            break
        except AtlasFull:
            continue
    # fit into the element range
    xs = [v for e in m.els for v in (e["f"][0], e["t"][0], e["f"][2], e["t"][2])]
    ys = [v for e in m.els for v in (e["f"][1], e["t"][1])]
    ext = max(max(abs(v) for v in xs), max(ys), -min(ys) if min(ys) < 0 else 0)
    k = min(1.0, 23.5 / ext)
    s = 1 / k
    T = at.size

    def mp(p):
        return [round(8 + p[0] * k, 4), round(8 + p[1] * k, 4), round(8 + p[2] * k, 4)]

    els = []
    for e, fu in zip(m.els, uv):
        faces = {}
        for face, (r, _) in fu.items():
            u0, v0, u1, v1 = (c * 16 / T for c in r)
            fd = {"uv": [round(u0, 4), round(v0, 4), round(u1, 4), round(v1, 4)], "texture": "#t"}
            if e["tint"]:
                fd["tintindex"] = 0
            faces[face] = fd
        el = {"from": mp(e["f"]), "to": mp(e["t"]), "faces": faces}
        if e["rot"]:
            ax, ang, o = e["rot"]
            el["rotation"] = {"origin": mp(o), "axis": ax, "angle": ang}
        if e["glow"]:
            el["light_emission"] = e["glow"]
        els.append(el)
    sc = round(s, 5)
    model = {"textures": {"t": f"bowconquest:item/gadget/{m.name}", "particle": f"bowconquest:item/gadget/{m.name}"},
             "elements": els,
             "display": {"fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [sc, sc, sc]},
                         "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [round(0.6 * min(s, 1.4), 4)] * 3},
                         "ground": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]}}}
    return model, Image.fromarray(at.img, "RGBA"), uv


def write_all(pack_assets, ns="bowconquest"):
    """pack_assets = <pack>/assets/<ns>. Writes items/gadget/*, models/item/gadget/*, textures/item/gadget/*."""
    for b in BUILDERS:
        m = b()
        model, tex, _ = bake(m)
        for sub, data in ((f"models/item/gadget/{m.name}.json", model),
                          (f"items/gadget/{m.name}.json", {"model": {"type": "minecraft:model", "model": f"{ns}:item/gadget/{m.name}",
                                                                      "tints": [{"type": "minecraft:custom_model_data", "index": 0, "default": 0xFFFFFF}]}})):
            p = os.path.join(pack_assets, sub)
            os.makedirs(os.path.dirname(p), exist_ok=True)
            json.dump(data, open(p, "w"), ensure_ascii=False)
        p = os.path.join(pack_assets, f"textures/item/gadget/{m.name}.png")
        os.makedirs(os.path.dirname(p), exist_ok=True)
        tex.save(p)
    return [b.__name__ for b in BUILDERS]


# ------------------------------------------------------------------ preview renderer (orthographic, painter's sort)

def rot_point(p, rot):
    if not rot:
        return p
    ax, ang, o = rot
    a = math.radians(ang)
    x, y, z = p[0] - o[0], p[1] - o[1], p[2] - o[2]
    c, s = math.cos(a), math.sin(a)
    if ax == "x":
        y, z = y * c - z * s, y * s + z * c
    elif ax == "y":
        x, z = x * c + z * s, -x * s + z * c
    else:
        x, y = x * c - y * s, x * s + y * c
    return (x + o[0], y + o[1], z + o[2])


def face_corners(e, face):
    (x0, y0, z0), (x1, y1, z1) = e["f"], e["t"]
    # corners in texture order: (u0,v0) (u1,v0) (u1,v1) (u0,v1); v grows downward
    return {
        "north": [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],
        "south": [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
        "east": [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)],
        "west": [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
        "up": [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)],
        "down": [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)],
    }[face]


def render(m, uv, S=8, yaw=35, pitch=28, tint=(229, 72, 77), size=None):
    cy, sy = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
    cp, sp = math.cos(math.radians(pitch)), math.sin(math.radians(pitch))

    def proj(p):
        x, y, z = p
        rx = x * cy - z * sy
        rz = x * sy + z * cy
        ry = y * cp - rz * sp
        depth = y * sp + rz * cp
        return rx, ry, depth

    polys = []
    for e, fu in zip(m.els, uv):
        for face, (r, patch) in fu.items():
            cs = [proj(rot_point(p, e["rot"])) for p in face_corners(e, face)]
            # back-face cull via 2D winding
            (ax, ay, _), (bx, by, _), (cx, cy2, _) = cs[0], cs[1], cs[2]
            if (bx - ax) * (cy2 - ay) - (by - ay) * (cx - ax) > 0:
                continue
            d = sum(c[2] for c in cs) / 4
            polys.append((d, cs, patch, e["tint"], face))
    pts = [c for q in polys for c in q[1]]
    minx, maxx = min(p[0] for p in pts), max(p[0] for p in pts)
    miny, maxy = min(p[1] for p in pts), max(p[1] for p in pts)
    W = size or int((maxx - minx) * S + 2 * S)
    H = size or int((maxy - miny) * S + 2 * S)
    ox = W / 2 - (minx + maxx) / 2 * S
    oy = H / 2 + (miny + maxy) / 2 * S
    im = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    dr = ImageDraw.Draw(im)
    light = {"up": 1.0, "south": 0.92, "north": 0.92, "east": 0.8, "west": 0.8, "down": 0.6}
    # split every face into texel quads and sort those (big faces no longer cover small ones in front)
    quads = []
    for _, cs, patch, tinted, face in polys:
        th, tw = patch.shape[:2]
        P = [np.array(c, float) for c in cs]
        for v in range(th):
            for u in range(tw):
                col = patch[v, u].astype(float)
                if tinted:
                    col[:3] = col[:3] * np.array(tint) / 255
                col[:3] *= light[face]
                q3 = []
                for du, dv in ((u, v), (u + 1, v), (u + 1, v + 1), (u, v + 1)):
                    a_, b_ = du / tw, dv / th
                    top = P[0] * (1 - a_) + P[1] * a_
                    bot = P[3] * (1 - a_) + P[2] * a_
                    q3.append(top * (1 - b_) + bot * b_)
                d = sum(q[2] for q in q3) / 4
                quads.append((d, [(q[0] * S + ox, -q[1] * S + oy) for q in q3], tuple(int(c) for c in col)))
    quads.sort(key=lambda q: q[0])
    for _, q, col in quads:
        dr.polygon(q, fill=col)
    return im


def preview(out):
    from PIL import ImageFont
    cells = []
    for b in BUILDERS:
        m = b()
        _, _, uv = bake(m)
        big = render(m, uv, S=9, size=300)
        small = render(m, uv, S=2, size=70)
        back = render(m, uv, S=6, yaw=215, size=200, tint=(62, 142, 247))
        cells.append((m.name, big, small, back))
    W = 300 + 200 + 70 * 2 + 40
    sheet = Image.new("RGBA", (W, len(cells) * 310 + 10), (18, 10, 23, 255))
    for i, (name, big, small, back) in enumerate(cells):
        y = 10 + i * 310
        sheet.alpha_composite(big, (10, y))
        sheet.alpha_composite(back, (320, y + 50))
        light_bg = Image.new("RGBA", (70, 70), (200, 214, 230, 255))
        light_bg.alpha_composite(small)
        sheet.alpha_composite(small, (530, y + 60))
        sheet.alpha_composite(light_bg, (530, y + 140))
    sheet.save(out)


if __name__ == "__main__":
    import sys
    preview(sys.argv[1])

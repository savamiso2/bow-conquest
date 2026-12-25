"""BowHeist のリソースパックを作る。heist/tools で: python3 build_pack.py
アイコン・3Dの大物・ポーチ画面・HUDグリフ・ポストエフェクトをすべてここで生成する。
文字の割り当ては Java 側の hud/Glyph.java と合わせること。"""
import json, os, shutil, random, zlib
from PIL import Image, ImageDraw

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
PACK = os.path.join(ROOT, "resourcepack")
NS = "bowheist"
random.seed(7)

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


def rgb(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def shade(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c[:3]) + (c[3],)


OUT = rgb("#1b1420")          # 輪郭
GOLD, GOLD_D, GOLD_L = rgb("#f2c14e"), rgb("#b07a24"), rgb("#fff0b0")
SILVER, SILVER_D = rgb("#cfd6de"), rgb("#7d8794")


def canvas(wc, hc):
    return Image.new("RGBA", (16 * wc, 16 * hc), (0, 0, 0, 0))


def outline(img):
    """不透明部分のまわりに1pxの輪郭を足す。"""
    src = img.copy()
    px, sp = img.load(), src.load()
    for y in range(img.height):
        for x in range(img.width):
            if sp[x, y][3] == 0:
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    nx, ny = x + dx, y + dy
                    if 0 <= nx < img.width and 0 <= ny < img.height and sp[nx, ny][3] > 0:
                        px[x, y] = OUT
                        break
    return img


# ---------------------------------------------------------------- small loot icons (pouch cells)
def coin():
    im = canvas(1, 1); d = ImageDraw.Draw(im)
    d.ellipse((3, 3, 12, 12), fill=GOLD_D); d.ellipse((3, 2, 12, 11), fill=GOLD)
    d.ellipse((5, 4, 10, 9), outline=GOLD_D); d.point((5, 4), fill=GOLD_L); d.point((6, 3), fill=GOLD_L)
    return outline(im)


def ring():
    im = canvas(1, 1); d = ImageDraw.Draw(im)
    d.ellipse((3, 5, 12, 13), outline=GOLD, width=2); d.arc((3, 5, 12, 13), 200, 260, fill=GOLD_L)
    d.polygon([(7, 1), (10, 4), (7, 7), (4, 4)], fill=rgb("#e2595e")); d.point((6, 3), fill=rgb("#ffc2c2"))
    return outline(im)


def key():
    im = canvas(1, 1); d = ImageDraw.Draw(im)
    d.ellipse((2, 2, 7, 7), outline=GOLD, width=2)
    d.line((6, 6, 13, 13), fill=GOLD, width=2)
    d.line((10, 12, 12, 10), fill=GOLD_D); d.line((12, 14, 14, 12), fill=GOLD_D); d.point((3, 3), fill=GOLD_L)
    return outline(im)


def gem():
    im = canvas(1, 1); d = ImageDraw.Draw(im)
    b, bd, bl = rgb("#4fb3ff"), rgb("#2463b8"), rgb("#c8ecff")
    d.polygon([(3, 6), (6, 3), (10, 3), (13, 6), (8, 13)], fill=b)
    d.polygon([(8, 13), (13, 6), (10, 6)], fill=bd); d.line((3, 6, 13, 6), fill=bd)
    d.line((6, 4, 7, 4), fill=bl); d.point((5, 7), fill=bl)
    return outline(im)


def chalice():  # 1x2
    im = canvas(1, 2); d = ImageDraw.Draw(im)
    d.polygon([(3, 5), (13, 5), (11, 13), (5, 13)], fill=GOLD); d.line((4, 6, 5, 11), fill=GOLD_L)
    d.rectangle((3, 4, 12, 5), fill=GOLD_L)
    d.polygon([(10, 6), (13, 5), (11, 13), (9, 13)], fill=GOLD_D)
    d.rectangle((7, 14, 8, 23), fill=GOLD_D); d.rectangle((7, 14, 7, 23), fill=GOLD)
    d.ellipse((6, 16, 9, 19), fill=rgb("#4fb3ff"))
    d.polygon([(4, 28), (11, 28), (9, 24), (6, 24)], fill=GOLD)
    d.rectangle((3, 28, 12, 29), fill=GOLD_D)
    return outline(im)


def scroll():  # 2x1
    im = canvas(2, 1); d = ImageDraw.Draw(im)
    p, pd = rgb("#efe0bf"), rgb("#c2a978")
    d.rectangle((5, 3, 26, 12), fill=p)
    for x in (8, 12, 16, 20):
        d.line((x, 6, x + 2, 6), fill=pd); d.line((x, 9, x + 3, 9), fill=pd)
    d.rectangle((2, 2, 5, 13), fill=rgb("#8a5a35")); d.rectangle((26, 2, 29, 13), fill=rgb("#8a5a35"))
    d.line((3, 2, 3, 13), fill=rgb("#b07a4a")); d.line((27, 2, 27, 13), fill=rgb("#b07a4a"))
    d.rectangle((14, 6, 17, 9), fill=rgb("#c2373c")); d.point((15, 7), fill=rgb("#ff8a8a"))
    return outline(im)


def idol():  # 1x2
    im = canvas(1, 2); d = ImageDraw.Draw(im)
    j, jd, jl = rgb("#56c48a"), rgb("#2b7a52"), rgb("#b9f3d3")
    d.ellipse((4, 2, 11, 9), fill=j); d.point((6, 5), fill=OUT); d.point((9, 5), fill=OUT)
    d.rectangle((5, 10, 10, 22), fill=j); d.rectangle((9, 10, 10, 22), fill=jd)
    d.line((3, 12, 5, 16), fill=j); d.line((12, 12, 10, 16), fill=jd)
    d.rectangle((3, 23, 12, 28), fill=rgb("#8d7d6b")); d.rectangle((3, 23, 12, 23), fill=rgb("#b5a58f"))
    d.point((5, 3), fill=jl); d.line((6, 11, 6, 20), fill=jl)
    return outline(im)


def crown():  # 2x2
    im = canvas(2, 2); d = ImageDraw.Draw(im)
    d.polygon([(4, 24), (4, 10), (10, 17), (16, 6), (22, 17), (28, 10), (28, 24)], fill=GOLD)
    d.polygon([(22, 17), (28, 10), (28, 24), (22, 24)], fill=GOLD_D)
    d.rectangle((4, 22, 28, 27), fill=GOLD_D); d.line((4, 22, 28, 22), fill=GOLD_L)
    for x, c in ((9, "#e2595e"), (16, "#4fb3ff"), (23, "#56c48a")):
        d.ellipse((x - 2, 23, x + 2, 26), fill=rgb(c))
    for x, y in ((4, 10), (16, 6), (28, 10)):
        d.ellipse((x - 2, y - 2, x + 2, y + 2), fill=GOLD_L)
    d.line((6, 13, 6, 20), fill=GOLD_L)
    return outline(im)


def shard():
    im = canvas(1, 1); d = ImageDraw.Draw(im)
    d.polygon([(3, 10), (7, 3), (13, 6), (11, 13), (5, 13)], fill=rgb("#c8794a"))
    d.polygon([(7, 3), (13, 6), (10, 7)], fill=rgb("#e7a074")); d.line((5, 9, 10, 9), fill=rgb("#2a1a14"))
    return outline(im)


def arrow_icon(head, fletch, n=3, extra=None):
    im = canvas(1, 1); d = ImageDraw.Draw(im)
    for i in range(n):
        o = (i - n // 2) * 3
        d.line((3 + o, 13, 11 + o, 5), fill=rgb("#a0784f"))
        d.line((2 + o, 12, 3 + o, 14), fill=fletch); d.line((2 + o, 13, 4 + o, 13), fill=fletch)
        d.polygon([(11 + o, 3), (13 + o, 5), (12 + o, 6), (10 + o, 4)], fill=head)
    if extra:
        extra(d)
    return outline(im)


def bandage():
    im = canvas(1, 1); d = ImageDraw.Draw(im)
    d.ellipse((3, 3, 12, 12), fill=rgb("#f3efe6")); d.ellipse((6, 6, 9, 9), fill=rgb("#c9c1b0"))
    d.rectangle((10, 9, 14, 12), fill=rgb("#f3efe6")); d.line((4, 5, 5, 4), fill=(255, 255, 255, 255))
    d.rectangle((7, 1, 8, 4), fill=rgb("#e2595e")); d.rectangle((6, 2, 9, 3), fill=rgb("#e2595e"))
    return outline(im)


def bag():
    im = canvas(1, 1); d = ImageDraw.Draw(im)
    l, ld = rgb("#9a6a3f"), rgb("#6d4526")
    d.ellipse((2, 5, 13, 15), fill=l); d.polygon([(5, 6), (10, 6), (12, 2), (3, 2)], fill=ld)
    d.line((4, 6, 11, 6), fill=GOLD); d.ellipse((9, 9, 13, 13), fill=ld); d.point((4, 8), fill=rgb("#c99566"))
    return outline(im)


def hand():
    im = canvas(1, 1); d = ImageDraw.Draw(im)
    s = rgb("#f0c9a0")
    d.rectangle((4, 7, 11, 13), fill=s)
    for x in (4, 6, 8, 10):
        d.rectangle((x, 3, x + 1, 7), fill=s)
    d.rectangle((1, 8, 3, 10), fill=s); d.line((5, 12, 10, 12), fill=shade(s, 0.8))
    return outline(im)


def unknown_icon():
    """まだ見えていない箱の中身。布をかぶった影と「？」。"""
    im = canvas(1, 1); d = ImageDraw.Draw(im)
    c = rgb("#5a4a3c")
    d.rounded_rectangle((2, 3, 13, 14), 3, fill=c)
    q = rgb("#d8c7b0")
    d.rectangle((6, 5, 9, 5), fill=q); d.rectangle((10, 6, 10, 8), fill=q); d.rectangle((5, 6, 5, 6), fill=q)
    d.rectangle((8, 9, 9, 9), fill=q); d.rectangle((7, 10, 8, 10), fill=q); d.rectangle((7, 12, 8, 12), fill=q)
    return outline(im)


def pouch_icon():
    im = canvas(1, 1); d = ImageDraw.Draw(im)
    l = rgb("#7b5233")
    d.rounded_rectangle((2, 4, 13, 14), 2, fill=l); d.rectangle((2, 4, 13, 7), fill=shade(l, 1.25))
    d.rectangle((7, 6, 8, 9), fill=GOLD); d.line((4, 3, 11, 3), fill=shade(l, 0.7))
    return outline(im)


def bell(d):
    d.ellipse((9, 9, 14, 14), fill=GOLD); d.point((11, 10), fill=GOLD_L)


def puff(d):
    d.ellipse((8, 8, 14, 14), fill=rgb("#b8b4bd")); d.ellipse((10, 9, 13, 12), fill=rgb("#dcd9e0"))


def burst(d):
    d.polygon([(11, 9), (12, 11), (14, 11), (12, 12), (13, 14), (11, 13), (9, 14), (10, 12), (8, 11), (10, 11)], fill=rgb("#f08a3c"))


def hook(d):
    c = rgb("#5fbf6a")
    d.line((12, 8, 12, 12), fill=c); d.line((12, 12, 10, 14), fill=c); d.line((10, 14, 9, 12), fill=c)


def blade(d):
    d.polygon([(9, 13), (14, 8), (14, 10), (11, 13)], fill=rgb("#e2595e")); d.line((9, 13, 14, 8), fill=(255, 255, 255, 255))


def chain(d):
    c = rgb("#7fb0e8")
    d.rectangle((9, 9, 11, 11), outline=c); d.rectangle((12, 12, 14, 14), outline=c); d.point((12, 11), fill=c)


SMALL = {  # id: (img, w, h)
    "coin": (coin(), 1, 1), "ring": (ring(), 1, 1), "key": (key(), 1, 1), "gem": (gem(), 1, 1),
    "chalice": (chalice(), 1, 2), "scroll": (scroll(), 2, 1), "idol": (idol(), 1, 2), "crown": (crown(), 2, 2),
    "shard": (shard(), 1, 1), "bandage": (bandage(), 1, 1),
    "arrow": (arrow_icon(SILVER, rgb("#e8e8e8")), 1, 1),
    "arrow_impact": (arrow_icon(rgb("#4a4f58"), rgb("#f08a3c"), 2, burst), 1, 1),
    "arrow_pull": (arrow_icon(SILVER, rgb("#5fbf6a"), 2, hook), 1, 1),
    "arrow_cut": (arrow_icon(SILVER, rgb("#e2595e"), 2, blade), 1, 1),
    "arrow_pin": (arrow_icon(SILVER_D, rgb("#7fb0e8"), 2, chain), 1, 1),
    "arrow_smoke": (arrow_icon(SILVER_D, rgb("#9c9aa3"), 2, puff), 1, 1),
}
OTHER_ICONS = {"bag": bag(), "hand": hand(), "pouch": pouch_icon(), "unknown": unknown_icon()}


def flat_model(path, tex):
    w(f"assets/{NS}/models/item/{path}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/{tex}"}})
    return {"type": "minecraft:model", "model": f"{NS}:item/{path}"}


# 地面に落ちている時と手に持つ時は1枚絵、ポーチではマス目ごとに切った絵を使う。
for sid, (img, wc, hc) in SMALL.items():
    w(f"assets/{NS}/textures/item/loot/{sid}.png", img)
    whole = flat_model(f"loot/{sid}", f"loot/{sid}")
    cases = []
    for rot in (0, 1):
        im = img if rot == 0 else img.transpose(Image.Transpose.ROTATE_270)
        cw, ch = (wc, hc) if rot == 0 else (hc, wc)
        if rot == 1 and wc == hc:
            continue
        for ty in range(ch):
            for tx in range(cw):
                tile = im.crop((tx * 16, ty * 16, tx * 16 + 16, ty * 16 + 16))
                name = f"r{rot}_{tx}_{ty}"
                w(f"assets/{NS}/textures/item/tile/{sid}/{name}.png", tile)
                cases.append({"when": name, "model": flat_model(f"tile/{sid}/{name}", f"tile/{sid}/{name}")})
    w(f"assets/{NS}/items/loot/{sid}.json", {"model": {
        "type": "minecraft:select", "property": "minecraft:custom_model_data", "index": 0,
        "cases": cases, "fallback": whole}})

for sid, img in OTHER_ICONS.items():
    w(f"assets/{NS}/textures/item/ui/{sid}.png", img)
    m = flat_model(f"ui/{sid}", f"ui/{sid}")
    w(f"assets/{NS}/items/ui/{sid}.json", {"model": m})


# ---------------------------------------------------------------- big loot (3D, cracks by custom_model_data float)
def noise_tex(base, var=0.08, seed=0, pattern=None):
    r = random.Random(seed)
    im = Image.new("RGBA", (16, 16)); px = im.load()
    for y in range(16):
        for x in range(16):
            px[x, y] = shade(base, 1 + r.uniform(-var, var))
    if pattern:
        pattern(ImageDraw.Draw(im))
    return im


def crack(im, stage, seed):
    if stage == 0:
        return im
    im = im.copy(); d = ImageDraw.Draw(im); r = random.Random(seed)
    for _ in range(stage * 2):
        x, y = r.randint(2, 13), r.randint(1, 14)
        for _ in range(4 + stage * 2):
            nx, ny = x + r.choice((-1, 0, 1)), y + r.choice((-1, 1))
            d.line((x, y, nx, ny), fill=(26, 18, 22, 255))
            x, y = max(0, min(15, nx)), max(0, min(15, ny))
    return im


def pot_pat(d):
    d.line((0, 5, 15, 5), fill=rgb("#2a1a14")); d.line((0, 10, 15, 10), fill=rgb("#2a1a14"))
    for x in range(1, 16, 4):
        d.polygon([(x, 6), (x + 2, 6), (x + 1, 9)], fill=rgb("#f2d3a6"))


def chest_pat(d):
    for y in (3, 8, 13):
        d.line((0, y, 15, y), fill=rgb("#4a2f1a"))
    d.rectangle((0, 0, 1, 15), fill=GOLD_D); d.rectangle((14, 0, 15, 15), fill=GOLD_D)


def canvas_pat(d):
    d.rectangle((0, 0, 15, 15), fill=rgb("#3a6ea5")); d.rectangle((0, 9, 15, 15), fill=rgb("#4c8a4a"))
    d.ellipse((9, 2, 13, 6), fill=rgb("#ffd84a")); d.polygon([(0, 10), (5, 5), (10, 10)], fill=rgb("#6b7b8c"))


def gem_pat(d):
    d.line((0, 0, 15, 15), fill=rgb("#c9a7ff")); d.line((0, 8, 8, 0), fill=rgb("#b28cf0"))
    d.rectangle((3, 3, 4, 4), fill=rgb("#f3e9ff"))


TEX = {
    "gem": noise_tex(rgb("#7b4fd6"), 0.07, 9, gem_pat),
    "clay": noise_tex(rgb("#c8794a"), 0.06, 1, pot_pat),
    "clay_plain": noise_tex(rgb("#b56a3e"), 0.06, 2),
    "marble": noise_tex(rgb("#e8e4dc"), 0.05, 3),
    "marble_dark": noise_tex(rgb("#a9a397"), 0.05, 4),
    "wood": noise_tex(rgb("#8a5a35"), 0.08, 5, chest_pat),
    "gold": noise_tex(GOLD, 0.05, 6),
    "frame": noise_tex(rgb("#9b6b2f"), 0.1, 7),
    "canvas": noise_tex(rgb("#3a6ea5"), 0.02, 8, canvas_pat),
}


def el(a, b, tex):
    faces = {}
    for f in ("north", "south", "east", "west", "up", "down"):
        faces[f] = {"texture": "#" + tex}
    return {"from": a, "to": b, "faces": faces}


BIG = {
    "pot": [el([5, 0, 5], [11, 1, 11], "b"), el([3, 1, 3], [13, 9, 13], "a"), el([4, 9, 4], [12, 11, 12], "b"),
            el([6, 11, 6], [10, 14, 10], "b"), el([5, 14, 5], [11, 15, 11], "a")],
    "bust": [el([4, 0, 4], [12, 3, 12], "b"), el([3, 3, 5], [13, 8, 11], "a"), el([6, 8, 6], [10, 10, 10], "a"),
             el([5, 10, 5], [11, 16, 11], "a"), el([5, 15, 4], [11, 16, 12], "b")],
    "chest": [el([1, 0, 3], [15, 8, 13], "a"), el([1, 8, 3], [15, 11, 13], "a"), el([7, 5, 13], [9, 8, 14], "b"),
              el([1, 7, 3], [15, 8, 13], "b")],
    "painting": [el([0, 0, 7], [16, 14, 9], "b"), el([1, 1, 6.9], [15, 13, 9.1], "a")],
    # 球（半径7/16）。重ねた箱で丸く見せ、金の帯で転がっているのが分かるようにする
    "orb": [el([2, 3, 3], [14, 13, 13], "a"), el([3, 2, 3], [13, 14, 13], "a"), el([3, 3, 2], [13, 13, 14], "a"),
            el([1, 5, 5], [15, 11, 11], "a"), el([5, 1, 5], [11, 15, 11], "a"), el([5, 5, 1], [11, 11, 15], "a"),
            el([1.4, 7, 4], [14.6, 9, 12], "b"), el([4, 7, 1.4], [12, 9, 14.6], "b")],
}
BIG_TEX = {"pot": ("clay", "clay_plain"), "bust": ("marble", "marble_dark"), "chest": ("wood", "gold"),
           "painting": ("canvas", "frame"), "orb": ("gem", "gold")}
BIG_DISPLAY = {"fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
               "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]}}

for name, tex in TEX.items():
    for st in range(4):
        w(f"assets/{NS}/textures/item/big/{name}_{st}.png", crack(tex, st, hash(name) % 1000 + st))

def recenter(elements):
    """物理の中心とモデルの中心を合わせるため、形の外枠の中心を (8,8,8) に寄せる。"""
    lo = [min(e["from"][i] for e in elements) for i in range(3)]
    hi = [max(e["to"][i] for e in elements) for i in range(3)]
    off = [8 - (lo[i] + hi[i]) / 2 for i in range(3)]
    for e in elements:
        e["from"] = [e["from"][i] + off[i] for i in range(3)]
        e["to"] = [e["to"][i] + off[i] for i in range(3)]
        if "rotation" in e and "origin" in e["rotation"]:
            e["rotation"]["origin"] = [e["rotation"]["origin"][i] + off[i] for i in range(3)]
    return [(hi[i] - lo[i]) / 32 for i in range(3)]


def crack_big(im, stage, seed):
    """大きいアトラス用のヒビ。16pxの区画ごとに crack を当てる。"""
    if stage == 0:
        return im
    im = im.convert("RGBA").copy()
    for bx in range(0, im.width, 16):
        for by in range(0, im.height, 16):
            tile = im.crop((bx, by, bx + 16, by + 16))
            if tile.getextrema()[3][1] == 0:
                continue
            cracked = crack(tile, stage, seed * 131 + bx * 7 + by)
            alpha = tile.getchannel("A")
            cracked.putalpha(alpha)
            im.paste(cracked, (bx, by))
    return im


# Blockbench で作ったモデル（heist/models/<名前>.json と .png）があればそちらを使う
MODELS_DIR = os.path.join(ROOT, "models")
for fn in sorted(os.listdir(MODELS_DIR)):
    if fn.endswith(".json") and fn[:-5] not in BIG:
        BIG[fn[:-5]] = []
for bid in list(BIG):
    src = os.path.join(MODELS_DIR, bid + ".json")
    if not os.path.exists(src):
        continue
    m = json.load(open(src, encoding="utf-8"))
    tex = Image.open(os.path.join(MODELS_DIR, bid + ".png")).convert("RGBA")
    for st in range(4):
        w(f"assets/{NS}/textures/item/big/{bid}_bb_{st}.png", crack_big(tex, st, zlib.crc32(bid.encode()) % 1000 + st))
    for e in m["elements"]:
        for f in e.get("faces", {}).values():
            f["texture"] = "#a"
        e.pop("name", None)
    BIG[bid] = m["elements"]
    BIG_TEX[bid] = ("bb:" + bid, None)


for bid, elements in BIG.items():
    half = recenter(elements)
    print("half extents", bid, half)
    a, b = BIG_TEX[bid]
    entries = []
    for st in range(4):
        path = f"big/{bid}_{st}"
        if a.startswith("bb:"):
            textures = {"a": f"{NS}:item/big/{bid}_bb_{st}", "particle": f"{NS}:item/big/{bid}_bb_0"}
        else:
            textures = {"a": f"{NS}:item/big/{a}_{st}", "b": f"{NS}:item/big/{b}_{st}", "particle": f"{NS}:item/big/{a}_0"}
        w(f"assets/{NS}/models/item/{path}.json", {
            "textures": textures, "elements": elements, "display": BIG_DISPLAY})
        entries.append({"threshold": float(st), "model": {"type": "minecraft:model", "model": f"{NS}:item/{path}"}})
    w(f"assets/{NS}/items/big/{bid}.json", {"model": {
        "type": "minecraft:range_dispatch", "property": "minecraft:custom_model_data", "index": 0,
        "entries": entries, "fallback": entries[0]["model"]}})

# ---------------------------------------------------------------- 搬入口の光の柱（1x1x1 の筒。大きさはプラグインが決める）
def beam_frame(col, k, frames, rings):
    """縦じまが上へ薄れ、明るい輪がゆっくり昇る。"""
    im = Image.new("RGBA", (16, 64))
    for y in range(64):
        v = 1 - (y + 0.5) / 64          # 0=足元 1=てっぺん
        fall = (1 - v) ** 1.6
        d = abs((v * 2 - k / frames) % 1 - 0.5)
        ring = max(0.0, 1 - d / 0.07) if rings else 0.0
        for x in range(16):
            stripe = 1.0 if x % 4 in (1, 2) else 0.55
            a = fall * (stripe * 0.62 + ring * 0.55)
            m = min(1.0, ring * 0.7 + max(0.0, 0.10 - v) * 5)   # 輪と足元は白っぽく
            im.putpixel((x, y), tuple(int(c + (255 - c) * m) for c in col[:3]) + (int(min(0.88, a) * 255),))
    return im


for name, col, rings in (("red", "#ff5a46", True), ("blue", "#4a96ff", True), ("next", "#fff3d0", False)):
    frames = 14 if rings else 1
    sheet = Image.new("RGBA", (16, 64 * frames))
    for k in range(frames):
        sheet.paste(beam_frame(rgb(col), k, frames, rings), (0, 64 * k))
    tex = f"assets/{NS}/textures/item/pad/{name}.png"
    w(tex, sheet)
    if rings:
        w(tex + ".mcmeta", {"animation": {"width": 16, "height": 64, "frametime": 4, "interpolate": True}})
    side = {"uv": [0, 0, 16, 16], "texture": "#a"}
    w(f"assets/{NS}/models/item/pad/{name}.json", {
        "textures": {"a": f"{NS}:item/pad/{name}", "particle": f"{NS}:item/pad/{name}"},
        "elements": [   # 厚み0の板4枚。内側に立っても見えるよう両面に張る
            {"from": [0, 0, z], "to": [16, 16, z], "faces": {"north": side, "south": side}} for z in (0, 16)
        ] + [
            {"from": [x, 0, 0], "to": [x, 16, 16], "faces": {"west": side, "east": side}} for x in (0, 16)
        ]})
    w(f"assets/{NS}/items/pad/{name}.json", {"model": {"type": "minecraft:model", "model": f"{NS}:item/pad/{name}"}})

# ---------------------------------------------------------------- 掴む光の帯（z 方向に 1 の長さ。芯は不透明、外は半透明）
def band_frame(col, k, frames, hot):
    im = Image.new("RGBA", (16, 32))
    for y in range(32):
        d = abs((y / 32 + k / frames) % 1 - 0.5)
        pulse = max(0.0, 1 - d / 0.22)
        for x in range(8):       # 左半分 = 外の光
            edge = 1 - abs(x - 3.5) / 5
            m = min(1.0, pulse * 0.6 + hot * 0.4)
            im.putpixel((x, y), tuple(int(c + (255 - c) * m) for c in col[:3]) + (int(min(1, (0.26 + 0.42 * pulse + 0.2 * hot) * edge) * 255),))
        for x in range(8, 16):   # 右半分 = 芯
            m = 0.6 + 0.4 * max(pulse, hot)
            im.putpixel((x, y), tuple(int(c + (255 - c) * m) for c in col[:3]) + (255,))
    return im


for name, col in (("red", "#ff5a46"), ("blue", "#4a96ff")):
    for hot in (0, 1):
        n = name + ("_tug" if hot else "")
        frames = 8
        sheet = Image.new("RGBA", (16, 32 * frames))
        for k in range(frames):
            sheet.paste(band_frame(rgb(col), k, frames, hot), (0, 32 * k))
        tex = f"assets/{NS}/textures/item/grab/{n}.png"
        w(tex, sheet)
        w(tex + ".mcmeta", {"animation": {"width": 16, "height": 32, "frametime": 1 if hot else 2}})

        # 線は短い帯をつないで曲げる。模様は4個で1周するので、4つに切ったモデルを作る
        for q in range(4):
            def tube(lo, hi, u0, u1):
                a, b = q * 4, q * 4 + 4
                f = lambda flip, rot: {"uv": [u0, b, u1, a] if flip else [u0, a, u1, b], "texture": "#a", **({"rotation": rot} if rot else {})}
                return {"from": [lo, lo, 0], "to": [hi, hi, 16],
                        "faces": {"up": f(False, 0), "down": f(True, 0), "east": f(False, 90), "west": f(False, 270)}}
            w(f"assets/{NS}/models/item/grab/{n}_{q}.json", {
                "textures": {"a": f"{NS}:item/grab/{n}", "particle": f"{NS}:item/grab/{n}"},
                "elements": [tube(5.5, 10.5, 8, 16), tube(0, 16, 0, 8)]})
            w(f"assets/{NS}/items/grab/{n}_{q}.json", {"model": {"type": "minecraft:model", "model": f"{NS}:item/grab/{n}_{q}"}})

# ---------------------------------------------------------------- 弓（形はバニラのまま。画面の下と持ち物画面ではアイコンを出さない）
bow = lambda s: {"type": "minecraft:model", "model": "minecraft:item/bow" + s}
w(f"assets/{NS}/items/bow.json", {"model": {
    "type": "minecraft:select", "property": "minecraft:display_context",
    "cases": [{"when": "gui", "model": {"type": "minecraft:empty"}}],
    "fallback": {"type": "minecraft:condition", "property": "minecraft:using_item", "on_false": bow(""),
                 "on_true": {"type": "minecraft:range_dispatch", "property": "minecraft:use_duration", "scale": 0.05, "fallback": bow("_pulling_0"),
                             "entries": [{"threshold": 0.65, "model": bow("_pulling_1")}, {"threshold": 0.9, "model": bow("_pulling_2")}]}}}})

# ---------------------------------------------------------------- 効果音（tools/build_sounds.py が heist/sounds/ に作る）
SOUNDS = {}
for fn in sorted(os.listdir(os.path.join(ROOT, "sounds"))):
    if fn.endswith(".ogg"):
        SOUNDS.setdefault(fn[:-4].rsplit("_", 1)[0], []).append(f"{NS}:{fn[:-4]}")
        os.makedirs(os.path.join(PACK, "assets", NS, "sounds"), exist_ok=True)
        shutil.copyfile(os.path.join(ROOT, "sounds", fn), os.path.join(PACK, "assets", NS, "sounds", fn))
w(f"assets/{NS}/sounds.json", {k: {"sounds": v} for k, v in SOUNDS.items()})

# ---------------------------------------------------------------- fonts: HUD icons + pouch background
FONT_TEX = f"assets/{NS}/textures/font"


def hud_icon(src):
    im = src.resize((16, 16), Image.NEAREST)
    return im


HUD_ICONS = [("coin", SMALL["coin"][0]), ("arrow", SMALL["arrow"][0]), ("bag", OTHER_ICONS["bag"]),
             ("hand", OTHER_ICONS["hand"]), ("pouch", OTHER_ICONS["pouch"])]


def exit_icon():
    im = canvas(1, 1); d = ImageDraw.Draw(im)
    d.rectangle((3, 2, 12, 14), fill=rgb("#3b2c22")); d.rectangle((4, 3, 11, 14), fill=rgb("#ffd84a"))
    d.polygon([(6, 8), (9, 5), (9, 7), (12, 7), (12, 9), (9, 9), (9, 11)], fill=rgb("#3b2c22"))
    return outline(im)


def clock_icon():
    im = canvas(1, 1); d = ImageDraw.Draw(im)
    d.ellipse((2, 2, 13, 13), fill=rgb("#efe0bf")); d.line((8, 8, 8, 4), fill=OUT); d.line((8, 8, 11, 8), fill=OUT)
    return outline(im)


HUD_ICONS += [("exit", exit_icon()), ("clock", clock_icon())]
sheet = Image.new("RGBA", (16 * len(HUD_ICONS), 16))
for i, (_, im) in enumerate(HUD_ICONS):
    sheet.paste(hud_icon(im), (i * 16, 0))
w(f"{FONT_TEX}/hud_icons.png", sheet)

# ポーチ画面の背景（チェスト6段ぶん: 176x222）。左に6列×N段の格子、右に情報欄、下はプレイヤーのインベントリ。
LEATHER, LEATHER_D, LEATHER_L = rgb("#5c3d27"), rgb("#3c2617"), rgb("#7d5638")
SLOT_BG, SLOT_EDGE = rgb("#241812"), rgb("#140c08")


def slot(d, x, y, bg=SLOT_BG):
    d.rectangle((x, y, x + 17, y + 17), fill=bg)
    d.line((x, y, x + 17, y), fill=SLOT_EDGE); d.line((x, y, x, y + 17), fill=SLOT_EDGE)
    d.line((x + 1, y + 17, x + 17, y + 17), fill=LEATHER_L); d.line((x + 17, y + 1, x + 17, y + 17), fill=LEATHER_L)


def pouch_bg(rows):
    im = Image.new("RGBA", (176, 222), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.rounded_rectangle((0, 0, 175, 221), 4, fill=LEATHER, outline=OUT)
    r = random.Random(3)
    for _ in range(500):
        x, y = r.randint(2, 173), r.randint(2, 219)
        d.point((x, y), fill=shade(LEATHER, r.uniform(0.85, 1.12)))
    # 縫い目
    for x in range(4, 172, 4):
        d.point((x, 3), fill=LEATHER_L); d.point((x, 218), fill=LEATHER_L)
    # ポーチの格子
    d.rectangle((5, 15, 5 + 18 * 6 + 1, 15 + 18 * rows + 1), fill=LEATHER_D)
    for row in range(rows):
        for col in range(6):
            slot(d, 7 + 18 * col - 1, 17 + 18 * row - 1)
    # 段が足りないところは縫い付けた布
    for row in range(rows, 5):
        d.rectangle((6, 17 + 18 * row - 1, 6 + 18 * 6 - 1, 17 + 18 * row + 16), fill=LEATHER_D)
        for x in range(8, 6 + 18 * 6 - 2, 3):
            d.point((x, 17 + 18 * row + 7), fill=LEATHER)
    # 右の情報欄（列7〜8）と下段のボタン（列8, 段5）
    for row in range(5):
        for col in (7, 8):
            slot(d, 7 + 18 * col - 1, 17 + 18 * row - 1, rgb("#2e2018"))
    slot(d, 7 + 18 * 8 - 1, 17 + 18 * 5 - 1, rgb("#4a1d1d"))
    # プレイヤーのインベントリ
    for row in range(3):
        for col in range(9):
            slot(d, 7 + 18 * col, 139 + 18 * row)
    for col in range(9):
        slot(d, 7 + 18 * col, 197)
    return im


def shop_bg():
    im = pouch_bg(0); d = ImageDraw.Draw(im)
    d.rectangle((5, 15, 170, 126), fill=LEATHER)
    for row in range(3):
        for col in range(9):
            slot(d, 7 + 18 * col - 1, 17 + 18 * row - 1, rgb("#2e2018"))
    return im


w(f"{FONT_TEX}/pouch4.png", pouch_bg(4))
w(f"{FONT_TEX}/pouch5.png", pouch_bg(5))
w(f"{FONT_TEX}/shop.png", shop_bg())

E = 0xE000
hud_chars = "".join(chr(E + i) for i in range(len(HUD_ICONS)))
w(f"assets/{NS}/font/hud.json", {"providers": [
    {"type": "bitmap", "file": f"{NS}:font/hud_icons.png", "height": 8, "ascent": 7, "chars": [hud_chars]},
]})
w(f"assets/{NS}/font/gui.json", {"providers": [
    {"type": "bitmap", "file": f"{NS}:font/pouch4.png", "height": 222, "ascent": 13, "chars": [chr(0xE100)]},
    {"type": "bitmap", "file": f"{NS}:font/pouch5.png", "height": 222, "ascent": 13, "chars": [chr(0xE101)]},
    {"type": "bitmap", "file": f"{NS}:font/shop.png", "height": 222, "ascent": 13, "chars": [chr(0xE102)]},
]})
adv = {}
for i in range(9):
    adv[chr(0xF800 + i)] = -(1 << i)
    adv[chr(0xF820 + i)] = 1 << i
w(f"assets/{NS}/font/space.json", {"providers": [{"type": "space", "advances": adv}]})

# ---------------------------------------------------------------- post effects (light)
w(f"assets/{NS}/shaders/core/fullscreen.vsh", """#version 330
#extension GL_ARB_separate_shader_objects : require

// 26.3 の4頂点クアッドでも 26.4 の3頂点でも動く全画面頂点シェーダー
layout(location = 0) out vec2 texCoord;

void main() {
    vec2 uv = vec2((gl_VertexIndex << 1) & 2, gl_VertexIndex & 2);
    gl_Position = vec4(uv * 2.0 - 1.0, 0.0, 1.0);
    texCoord = uv;
}
""")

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
    # 抱えている間: 周りが少し暗く温かい色になり、視野が狭くなった感じ
    "carry": ("CarryConfig", [("Strength", "float", 0.35), ("Tint", "vec3", [0.42, 0.27, 0.12])], """
void main() {
    vec3 c = texture(InSampler, texCoord).rgb;
    float v = vignette(texCoord, 0.45, 0.95);
    c = mix(c, c * Tint * 1.6, v * Strength);
    fragColor = vec4(c, 1.0);
}
"""),
    "low_health": ("LowHealthConfig", [("Strength", "float", 0.5), ("Edge", "vec3", [0.80, 0.18, 0.20])], """
void main() {
    vec3 c = texture(InSampler, texCoord).rgb;
    float v = vignette(texCoord, 0.35, 0.95);
    c = mix(c, Edge, v * Strength);
    fragColor = vec4(c, 1.0);
}
"""),
    "downed": ("DownedConfig", [("Amount", "float", 0.85), ("Dark", "float", 0.55)], """
void main() {
    vec3 c = texture(InSampler, texCoord).rgb;
    float g = dot(c, vec3(0.299, 0.587, 0.114));
    c = mix(c, vec3(g) * vec3(1.0, 0.92, 0.9), Amount);
    c *= 1.0 - Dark * vignette(texCoord, 0.2, 0.9);
    fragColor = vec4(c, 1.0);
}
"""),
    "smoke": ("SmokeConfig", [("Amount", "float", 0.6), ("Color", "vec3", [0.62, 0.60, 0.64])], """
void main() {
    vec3 c = texture(InSampler, texCoord).rgb;
    float v = 0.6 + 0.4 * vignette(texCoord, 0.0, 0.7);
    c = mix(c, Color, Amount * v);
    fragColor = vec4(c, 1.0);
}
"""),
    # 脱出の瞬間: 金色にふわっと明るく
    "extract": ("ExtractConfig", [("Strength", "float", 0.55), ("Glow", "vec3", [1.0, 0.85, 0.45])], """
void main() {
    vec3 c = texture(InSampler, texCoord).rgb;
    float v = 1.0 - vignette(texCoord, 0.1, 0.9) * 0.5;
    c = mix(c, Glow, Strength * v);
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

# ---------------------------------------------------------------- pack.mcmeta + preview sheet
w("pack.mcmeta", {"pack": {"description": "BowHeist", "min_format": 97, "max_format": 97}})
w("pack.png", SMALL["crown"][0].resize((128, 128), Image.NEAREST))

prev = Image.new("RGBA", (16 * 16, 48), (40, 30, 36, 255))
x = 4
for sid, (img, wc, hc) in SMALL.items():
    prev.paste(img, (x, 4), img); x += 16 * wc + 4
os.makedirs(os.path.join(ROOT, "build"), exist_ok=True)
prev.resize((prev.width * 4, prev.height * 4), Image.NEAREST).save(os.path.join(ROOT, "build", "icons_preview.png"))
print("pack written to", PACK)


# ---------------------------------------------------------------- 手描きのドット絵（tools/pixel_art.py が heist/art/ に描く）で上書き
# そのあと heist/icons/（2026-12-23 に描き直したアイコン）で上書き
for src in (os.path.join(ROOT, "art"), os.path.join(ROOT, "icons")):
    for dirpath, _, files in os.walk(src):
        for fn in files:
            if fn.endswith(".png"):
                rel = os.path.relpath(os.path.join(dirpath, fn), src)
                dst = os.path.join(PACK, "assets", NS, "textures", rel)
                os.makedirs(os.path.dirname(dst), exist_ok=True)
                shutil.copyfile(os.path.join(dirpath, fn), dst)

# ---------------------------------------------------------------- HUD（帯・数字・アイコンの文字と、文字のシェーダー）
import hud_art
hud_art.build(ROOT, PACK)

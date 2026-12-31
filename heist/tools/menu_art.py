"""特殊矢を選ぶ画面の札と、WANTED の貼り紙を作る。build_pack.py の最後に呼ばれる。
札は1つのアイテムの絵で、マスからはみ出して描く（items の oversized_in_gui）。1枚 128x128 で、画面の 64x64px に当たる。"""
import json, os
from PIL import Image, ImageDraw
from feed_art import kanji
from result_art import GOLD, INK, NS, letter5x7, pages, pic, rgb

# game/Arrow.java の SPECIAL と同じ順番
ARROWS = [("arrow_impact", "衝撃矢"), ("arrow_pull", "牽引矢"), ("arrow_cut", "切断矢"), ("arrow_pin", "固定矢"), ("arrow_smoke", "煙矢")]
SIZE, STEP = 128, 33          # 札の間隔（画面のpx）。マスは36pxおきなので、外の札ほど内へ寄せる
NIGHT, PLATE, EDGE = rgb("#17131d"), rgb("#2b2433"), rgb("#4d4459")
CHECK = [".......kk", "......kgk", ".....kggk", "kk..kggk.", "kgkkggk..", "kgggggk..", ".kgggk...", "..kgk....", "...k....."]


def tint(im, c):
    out = Image.new("RGBA", im.size, tuple(c) + (255,))
    out.putalpha(im.getchannel("A"))
    return out


def bare(c):
    """影なしの白い字。"""
    im = letter5x7(c)
    for i, p in enumerate(im.getdata()):
        if p[:3] != (255, 255, 255):
            im.putpixel((i % im.width, i // im.width), (0, 0, 0, 0))
    return im


def dim(im, k, to=NIGHT):
    r = Image.blend(im.convert("RGB"), Image.new("RGB", im.size, tuple(to)), 1 - k).convert("RGBA")
    r.putalpha(im.getchannel("A"))
    return r


def big(im, k):
    return im.resize((im.width * k, im.height * k), Image.NEAREST)


def box(d, x0, y0, x1, y1, rings, fill):
    """角を1段落とした枠。座標は画面のpx（2倍して描く）。"""
    for i, c in enumerate(rings + [fill]):
        a, b, e, f = x0 + i, y0 + i, x1 - i, y1 - i
        cut = 1 if i < 2 else 0
        d.rectangle((2 * (a + cut), 2 * b, 2 * (e - cut) - 1, 2 * f - 1), fill=c + (255,))
        d.rectangle((2 * a, 2 * (b + cut), 2 * e - 1, 2 * (f - cut) - 1), fill=c + (255,))


def word(text):
    im = Image.new("RGBA", (16 * len(text), 16))
    for i, c in enumerate(text):
        im.alpha_composite(kanji(c), (16 * i, 0))
    return im


def card(arrow, name, on, shift):
    im = Image.new("RGBA", (SIZE, SIZE)); d = ImageDraw.Draw(im)
    x, up = 32 + shift, 2 if on else 0                # 選んだ札は少し浮く
    top, bottom = 7 - up, 57 - up
    if on:
        d.rectangle((2 * (x - 15), 2 * 56, 2 * (x + 15) - 1, 2 * 58 - 1), fill=(0, 0, 0, 110))
        box(d, x - 16, top, x + 16, bottom, [INK, GOLD[3], GOLD[2]], rgb("#5b3a14"))
        d.rectangle((2 * (x - 13), 2 * (top + 3), 2 * (x + 13) - 1, 2 * (top + 19) - 1), fill=rgb("#7a5220") + (255,))
        d.rectangle((2 * (x - 13), 2 * (bottom - 15), 2 * (x + 13) - 1, 2 * (bottom - 3) - 1), fill=GOLD[3] + (255,))
    else:
        box(d, x - 16, top, x + 16, bottom, [INK, EDGE], PLATE)
    a = big(arrow, 3) if on else big(dim(arrow, 0.62, PLATE), 3)
    im.alpha_composite(a, (2 * x - 24, 2 * (top + 7)))
    n = tint(word(name), INK if on else rgb("#a79fb3"))
    im.alpha_composite(n, (2 * x - n.width // 2, 2 * (bottom - 13)))
    if on:
        im.alpha_composite(big(pic(CHECK, {"k": INK, "g": rgb("#6fe07a")}), 2), (2 * (x + 16) - 14, 2 * top - 4))
    return im


def chosen(arrow):
    im = Image.new("RGBA", (SIZE, SIZE)); d = ImageDraw.Draw(im)
    if arrow is None:                                  # 空き: 破線の枠
        box(d, 14, 14, 50, 50, [INK], NIGHT)
        for i in range(17, 47, 6):
            for a, b in ((i, 17), (i, 46)):
                d.rectangle((2 * a, 2 * b, 2 * a + 7, 2 * b + 1), fill=EDGE + (255,))
                d.rectangle((2 * b, 2 * a, 2 * b + 1, 2 * a + 7), fill=EDGE + (255,))
        return im
    box(d, 14, 14, 50, 50, [INK, GOLD[3], GOLD[1]], rgb("#2d2016"))
    im.alpha_composite(big(arrow, 4), (32, 30))
    two = big(bare("2"), 2)                       # 2本ずつ
    for ox, oy in ((-2, 0), (2, 0), (0, -2), (0, 2), (2, 2)):
        im.alpha_composite(tint(two, INK), (84 + ox, 80 + oy))
    im.alpha_composite(tint(two, (255, 255, 255)), (84, 80))
    return im


def poster():
    """貼り紙 44x52。"""
    im = Image.new("RGBA", (44, 52)); d = ImageDraw.Draw(im)
    paper, light, dark, red = rgb("#e6cf9c"), rgb("#f6e6bd"), rgb("#b8965a"), rgb("#a3271f")
    d.rectangle((0, 1, 43, 50), fill=INK + (255,)); d.rectangle((1, 0, 42, 51), fill=INK + (255,))
    d.rectangle((1, 1, 42, 50), fill=paper + (255,))
    d.rectangle((1, 1, 42, 2), fill=light + (255,)); d.rectangle((1, 48, 42, 50), fill=dark + (255,)); d.rectangle((41, 3, 42, 50), fill=dark + (255,))
    for x, y in ((0, 13), (0, 14), (43, 30), (43, 31), (12, 51), (13, 51), (30, 0)):     # やぶれ
        im.putpixel((x, y), (0, 0, 0, 0))
    for i, c in enumerate("WANTED"):
        im.alpha_composite(tint(bare(c), red), (4 + 6 * i, 6))
    d.rectangle((4, 15, 38, 15), fill=red + (255,))
    d.rectangle((9, 18, 33, 40), fill=dark + (255,)); d.rectangle((10, 19, 32, 39), fill=rgb("#5b3a14") + (255,))
    gem = pic(["....kkkkkkk....", "...kwwwyyyyk...", "..kwwwyyyyook..", ".kwwwyyyyyoook.", "kkkkkkkkkkkkkkk", "kwwyyyyyyyyoook", ".kwwyyyyyyoook.", "..kwwyyyyoook..", "...kwyyyyook...", "....kwyyook....", ".....kyyok.....", "......kok......", ".......k......."],
              {"k": INK, "w": GOLD[4], "y": GOLD[3], "o": GOLD[2]})
    im.alpha_composite(gem, (14, 23))
    for y, w in ((43, 24), (45, 18)):
        d.rectangle((22 - w // 2, y, 21 + w // 2, y), fill=dark + (255,))
    return im


MINI = ["kkkkkkkkkk", "kpppppppdk", "krrrrrrrdk", "kpppppppdk", "kppkkkppdk", "kpkyyykpdk", "kpkyyokpdk", "kppkkkppdk", "kpppppppdk", "kddddddddk", "kkkkkkkkkk"]


def mini():
    return pic(MINI, {"k": INK, "p": rgb("#e6cf9c"), "d": rgb("#b8965a"), "r": rgb("#a3271f"), "y": GOLD[3], "o": GOLD[2]})


def build(pack):
    a = os.path.join(pack, "assets", NS)
    tex = lambda *p: os.path.join(a, "textures", *p)

    def put(path, data):
        os.makedirs(os.path.dirname(path), exist_ok=True)
        data.save(path) if isinstance(data, Image.Image) else json.dump(data, open(path, "w"), indent=1)

    def item(name, im):
        put(tex("item", "ui", name + ".png"), im)
        put(os.path.join(a, "models", "item", "ui", name + ".json"), {
            "textures": {"0": f"{NS}:item/ui/{name}", "particle": f"{NS}:item/ui/{name}"}, "gui_light": "front",
            "elements": [{"from": [-16, -16, 8], "to": [32, 32, 8], "faces": {"south": {"uv": [0, 0, 16, 16], "texture": "#0"}}}],
            "display": {"gui": {"scale": [4 / 3, 4 / 3, 4 / 3]}}})
        put(os.path.join(a, "items", "ui", name + ".json"), {"oversized_in_gui": True, "model": {"type": "minecraft:model", "model": f"{NS}:item/ui/{name}"}})

    for i, (aid, name) in enumerate(ARROWS):
        arrow = Image.open(tex("item", "loot", aid + ".png")).convert("RGBA")
        for on in (False, True):
            item(f"pick/{aid}_{'on' if on else 'off'}", card(arrow, name, on, (STEP - 36) * (i - 2)))
        item("chosen/" + aid, chosen(arrow))
    item("chosen/none", chosen(None))
    put(os.path.join(a, "items", "ui", "blank.json"), {"model": {"type": "minecraft:empty"}})

    # 背景: 5マスと1マスの枠を消して、無地にする
    shop = Image.open(tex("font", "shop.png")).convert("RGBA")
    left = shop.crop((5, 74, 71, 95)); patch = Image.new("RGBA", (166, 21))
    for x in (0, 66, 132):
        patch.paste(left, (x, 0))
    for y in range(18, 126, 21):
        shop.paste(patch.crop((0, 0, 166, min(21, 126 - y))), (5, y))
    shop.save(tex("font", "shop.png"))

    put(tex("font", "wanted.png"), poster())
    put(os.path.join(a, "font", "wanted.json"), {"providers": [{"type": "bitmap", "file": f"{NS}:font/wanted.png", "height": 52, "ascent": 52, "chars": ["\ue000"]}]})

"""Gadget blockouts (pixels, 16 = 1 block, y up, origin = centre of footprint at ground).
Rendered as front / side / top silhouettes for approval before texturing."""
import os
from PIL import Image, ImageDraw

def b(x0, y0, z0, x1, y1, z1):
    return (x0, y0, z0, x1, y1, z1)

def sym(x, y0, z, w, h, d):
    return b(-w / 2 + x, y0, -d / 2 + z, w / 2 + x, y0 + h, d / 2 + z)

GADGETS = {
    "jump_pad 跳躍パッド": [sym(0, 0, 0, 19, 1, 15), sym(0, 0, 0, 15, 1, 19), sym(0, 1, 0, 13, 2, 13), sym(0, 3, 0, 9, 1, 9),
                       sym(0, 4, -2.5, 5, 1, 2), sym(0, 4, 0.5, 3, 1, 2), sym(-8, 0, -8, 3, 2, 3), sym(8, 0, -8, 3, 2, 3), sym(-8, 0, 8, 3, 2, 3), sym(8, 0, 8, 3, 2, 3)],
    "watchstone 見張り石": [sym(0, 0, 0, 10, 2, 10), sym(0, 2, 0, 8, 7, 8), sym(0, 9, 0, 6, 2, 6), sym(0, 11, 0, 3, 3, 3), sym(0, 5, -4.2, 4, 2, 0.6)],
    "tripwire 罠糸": [sym(0, 0, 0, 2, 9, 2), sym(0, 0, 0, 4, 1, 4), sym(0, 7, 1.5, 3, 3, 1), sym(0, 4, 0, 4, 2, 4)],
    "supply_box 補給箱": [sym(0, 0, 0, 13, 8, 10), sym(0, 8, 0, 14, 2, 11), sym(-7, 3, 0, 1, 2, 4), sym(7, 3, 0, 1, 2, 4),
                       sym(-3, 10, -1, 1, 6, 1), sym(-1, 10, 1, 1, 7, 1), sym(1, 10, -1, 1, 5, 1), sym(3, 10, 1, 1, 6, 1), sym(0, 0, 0, 14, 1, 11)],
    "forward_flag 前線の旗": [sym(0, 0, 0, 1.5, 35, 1.5), sym(0, 0, 0, 6, 1, 6), sym(0, 1, 0, 3, 2, 3), b(0.75, 24, -0.5, 13, 34, 0.5), sym(0, 35, 0, 2.5, 2, 2.5)],
    "war_banner 進軍旗": [sym(0, 0, 0, 2, 41, 2), sym(0, 0, 0, 8, 2, 8), sym(0, 39, 0, 14, 1.5, 1.5), b(-6, 18, -0.5, 6, 39, 0.5), sym(0, 41, 0, 3, 2, 3)],
    "capture_jammer 占領ジャマー": [sym(0, 2, 0, 7, 4, 7), sym(0, 6, 0, 5, 1, 5), sym(1.5, 7, 1.5, 1, 6, 1), sym(1.5, 13, 1.5, 2, 1, 2),
                                sym(-3, 0, -3, 1, 3, 1), sym(3, 0, -3, 1, 3, 1), sym(-3, 0, 3, 1, 3, 1), sym(3, 0, 3, 1, 3, 1)],
    "snare 足止め網": [sym(0, 0, 0, 22, 0.5, 22), sym(-10, 0, -10, 3, 2, 3), sym(10, 0, -10, 3, 2, 3), sym(-10, 0, 10, 3, 2, 3), sym(10, 0, 10, 3, 2, 3), sym(0, 0, 0, 4, 1.5, 4)],
}

def view(boxes, axis, S=6, size=46):
    im = Image.new("RGBA", (size * S, size * S), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    c = size / 2
    for x0, y0, z0, x1, y1, z1 in boxes:
        if axis == "front":
            r = (x0, y0, x1, y1)
        elif axis == "side":
            r = (z0, y0, z1, y1)
        else:
            r = (x0, z0, x1, z1)
        if axis == "top":
            d.rectangle(((c + r[0]) * S, (c + r[1]) * S, (c + r[2]) * S - 1, (c + r[3]) * S - 1), fill=(255, 232, 200, 255))
        else:
            d.rectangle(((c + r[0]) * S, (size - 2 - r[3]) * S, (c + r[2]) * S - 1, (size - 2 - r[1]) * S - 1), fill=(255, 232, 200, 255))
    return im

if __name__ == "__main__":
    import sys
    names = list(GADGETS)
    S, size = 5, 46
    cw = size * S
    sheet = Image.new("RGBA", (3 * cw + 40, len(names) * (cw + 8) + 8), (34, 21, 42, 255))
    for i, n in enumerate(names):
        for k, ax in enumerate(("front", "side", "top")):
            sheet.alpha_composite(view(GADGETS[n], ax, S, size), (8 + k * (cw + 8), 8 + i * (cw + 8)))
    sheet.save(sys.argv[1])

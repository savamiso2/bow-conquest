import sys
from PIL import Image, ImageDraw
from glyphs import G
from badge import badge
from catalog import skills, ARCANA

Z = int(sys.argv[2]) if len(sys.argv) > 2 else 4
out = sys.argv[1]
rows = list(skills())
cols = 9  # per char: s1 s2 ult in ready/active/cooldown? -> ready x3 + cooldown x3 + active x3
W = 40 * Z
pad = 6 * Z // 4
sheet = Image.new("RGBA", (pad + 15 * 0 + 3 * 3 * (W + pad) + 40 * 2 + 20, pad + 15 * (W + pad)), (42, 30, 46, 255))
for i, a in enumerate(ARCANA):
    for j, slot in enumerate((4, 5, 6)):
        sid = a[slot]
        shape = next(r[1] for r in rows if r[0] == sid)
        for k, st in enumerate(("ready", "active", "cooldown")):
            im = badge(G[sid](), shape, a[3], st).resize((W, W), Image.NEAREST)
            x = pad + (k * 3 + j) * (W + pad) + k * 12
            y = pad + i * (W + pad)
            sheet.alpha_composite(im, (x, y))
        # real size copy at the end
        im1 = badge(G[sid](), shape, a[3])
        sheet.alpha_composite(im1, (pad + 9 * (W + pad) + 30 + j * 42, pad + i * (W + pad)))
sheet.save(out)
print(sheet.size)

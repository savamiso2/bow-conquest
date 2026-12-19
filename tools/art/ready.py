import sys
from PIL import Image
from glyphs import G
from badge import badge
from catalog import skills
Z = int(sys.argv[2]) if len(sys.argv) > 2 else 3
rows = list(skills())
W = 40 * Z; p = 8
cols = 9
sheet = Image.new("RGBA", (p + cols * (W + p), p + ((len(rows) + cols - 1) // cols) * (W + p)), (60, 44, 64, 255))
for n, (sid, shape, role, slot, a) in enumerate(rows):
    im = badge(G[sid](), shape, role).resize((W, W), Image.NEAREST)
    sheet.alpha_composite(im, (p + (n % cols) * (W + p), p + (n // cols) * (W + p)))
sheet.save(sys.argv[1])

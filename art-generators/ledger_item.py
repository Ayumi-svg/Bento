import sys
from PIL import Image
from paint import ramp, mix
im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
def px(x, y, c): im.putpixel((x, y), tuple(int(v) for v in c) + (255,))
# book: cover (mahogany wood), cream pages on the right edge, emerald clasp, red bookmark
for y in range(2, 14):
    for x in range(3, 13):
        t = 0.72 - 0.4 * (y - 2) / 11
        c = ramp("wood", t)
        if x == 3: c = mix(c, (252, 236, 210), 0.18)
        if y == 2: c = mix(c, (252, 236, 210), 0.35)
        px(x, y, c)
for y in range(3, 14):
    px(13, y, ramp("cream", 0.85 - 0.4 * (y - 3) / 10))
    px(12, y, ramp("cream", 0.6 - 0.3 * (y - 3) / 10))
for y in range(2, 14): px(4, y, ramp("dark", 0.35))          # spine shadow
for x in range(5, 12): px(x, 7, ramp("steel", 0.6)); px(x, 8, ramp("steel", 0.4))  # steel strap
for (x, y, t) in ((9, 6, 0.85), (10, 6, 0.95), (9, 7, 0.7), (10, 7, 0.75), (9, 8, 0.55), (10, 8, 0.6), (9, 9, 0.4), (10, 9, 0.45)):
    px(x, y, mix((60, 170, 90), (150, 240, 160), t))         # emerald clasp
for y in range(12, 16): px(7, y, (200, 70, 70) if y < 15 else (150, 45, 50))  # bookmark ribbon
im.save(sys.argv[1])
im.resize((256, 256), Image.NEAREST).save("out/ledger_big.png")

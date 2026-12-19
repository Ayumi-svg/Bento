"""32x32 waiter mascot for the HUD: villager waiter (cream shirt, maroon vest, teal bow tie)
holding a steel cloche tray up on one hand. Jelly shading, faded light rims, no outlines."""
import sys
from PIL import Image
import paint
from paint import ramp, mix
OUT = sys.argv[1]
paint.RAMPS["skin"] = [(118, 70, 54), (156, 98, 76), (188, 128, 98), (212, 158, 124), (230, 186, 150)]
paint.RAMPS["eye"] = [(30, 80, 40), (60, 150, 70), (110, 200, 110), (150, 230, 150)]
im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
RIM = (252, 236, 210)

def px(x, y, c):
    if 0 <= x < 32 and 0 <= y < 32: im.putpixel((x, y), tuple(int(v) for v in c) + (255,))

def rect(x0, y0, x1, y1, mat, top=0.8, bot=0.35, rim=True, side=True):
    """Soft vertical gradient; one faded light row on top, light left fade, dark right/bottom fade."""
    for y in range(y0, y1):
        t = top + (bot - top) * (y - y0) / max(1, y1 - y0 - 1)
        for x in range(x0, x1):
            c = ramp(mat, t)
            if rim and y == y0: c = mix(c, RIM, 0.32)
            elif rim and y == y0 + 1: c = mix(c, RIM, 0.1)
            if side and x == x0: c = mix(c, RIM, 0.12)
            if side and x == x1 - 1: c = mix(c, (20, 10, 16), 0.12)
            px(x, y, c)

# --- body (bust): maroon vest, cream shirt front, shoulders
rect(5, 22, 27, 32, "maroon", 0.95, 0.5)
rect(12, 22, 20, 32, "cream", 0.85, 0.55, rim=False)
# vest lapels cutting in (V shape)
for i in range(7):
    wv = min(3, 1 + i // 2)
    for x in range(12, 12 + wv): px(x, 25 + i, ramp("maroon", 0.85 - i * 0.04))
    for x in range(20 - wv, 20): px(x, 25 + i, ramp("maroon", 0.8 - i * 0.04))
# two vest buttons
for by in (28, 31): px(16, by, ramp("mustard", 0.7)); px(15, by, ramp("mustard", 0.45))
# bow tie: two wings + knot
for (x0, x1) in ((11, 15), (17, 21)): rect(x0, 22, x1, 25, "teal", 0.95, 0.5, rim=False)
rect(15, 22, 17, 25, "teal", 1.0, 0.75, rim=False, side=False)

# --- head (villager): tall block, unibrow, green eyes, big nose
rect(8, 3, 24, 22, "skin", 0.9, 0.5)
# hair fringe on top (maroon), faded into the forehead
rect(8, 3, 24, 5, "maroon", 0.95, 0.75)
for x in range(8, 24): px(x, 5, mix(ramp("skin", 0.85), ramp("maroon", 0.8), 0.35))
# unibrow
for x in range(10, 22): px(x, 9, ramp("maroon", 0.85))
# eyes
for ex in (10, 18):
    for x in range(ex, ex + 4): px(x, 10, ramp("cream", 0.95)); px(x, 11, ramp("cream", 0.8))
    px(ex + 2 if ex == 10 else ex + 1, 10, ramp("eye", 0.75)); px(ex + 2 if ex == 10 else ex + 1, 11, ramp("eye", 0.45))
# nose (sticks out, so a bit darker below)
rect(14, 11, 18, 20, "skin", 0.72, 0.3, rim=False)
for x in range(14, 18): px(x, 11, mix(ramp("skin", 0.8), RIM, 0.2))
# soft rosy cheeks
for (cx) in (10, 20):
    for x in range(cx, cx + 2): px(x, 15, mix(ramp("skin", 0.62), (200, 96, 92), 0.35))
# little smile
for x in range(12, 14): px(x, 19, ramp("skin", 0.22))
for x in range(18, 20): px(x, 19, ramp("skin", 0.22))

# --- raised arm on the right: cream sleeve rising from the shoulder, hand under the tray
rect(24, 17, 28, 25, "cream", 0.9, 0.5)
rect(24, 15, 28, 17, "skin", 0.85, 0.55, rim=False)
# tray (steel plate) resting on the hand
rect(21, 13, 32, 15, "steel", 0.95, 0.45)
# cloche dome + knob
rect(23, 8, 30, 13, "steel", 1.0, 0.5)
for x in (23, 29): px(x, 8, (0, 0, 0)) if False else None
im.putpixel((23, 8), (0, 0, 0, 0)); im.putpixel((29, 8), (0, 0, 0, 0))
rect(25, 6, 28, 8, "steel", 1.0, 0.7, rim=False)
im.putpixel((25, 6), (0, 0, 0, 0)); im.putpixel((27, 6), (0, 0, 0, 0))

im.save(OUT)
print("mascot ok")

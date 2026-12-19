"""Customer outfits, staff uniforms and staff extras, in villager UV layout."""
import os, sys, zlib
from PIL import Image
sys.path.insert(0, os.path.dirname(__file__))
from paint import face, blit, ramp, mix

OUT = sys.argv[1]
os.makedirs(OUT + "/customer", exist_ok=True)
os.makedirs(OUT + "/staff", exist_ok=True)


def box(u, v, w, h, d):
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d),
            "right": (u, v + d, d, h), "front": (u + d, v + d, w, h),
            "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}


HAT = box(32, 0, 8, 10, 8)
BODY = box(16, 20, 8, 12, 6)
ROBE = box(0, 38, 8, 20, 6)
ARM = box(44, 22, 4, 8, 4)
LEG = box(0, 22, 4, 12, 4)


def paint(img, rect, mat, seed, kind="side", base=0.55, rows=None):
    x, y, w, h = rect
    r = face(w, h, mat, kind, seed, cell=2, base=base)
    if rows is not None:
        r = [r[i] if i in rows else None for i in range(h)]
        for i, row in enumerate(r):
            if row is not None:
                blit(img, x, y + i, [row])
        return
    blit(img, x, y, r)


def fill_box(img, b, mat, seed, faces=("top", "front", "back", "left", "right", "bottom"), rows=None, base=0.55):
    for k, f in enumerate(faces):
        kind = "top" if f in ("top", "bottom") else "side"
        paint(img, b[f], mat, seed + k * 7, kind, base, rows if kind == "side" else None)


def px(img, x, y, c):
    img.putpixel((x, y), tuple(int(v) for v in c) + (255,))


def outfit(spec, seed):
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    shirt, coat, pants = spec["shirt"], spec["coat"], spec["pants"]
    fill_box(img, BODY, shirt, seed)
    fill_box(img, ARM, spec.get("sleeve", shirt), seed + 1, faces=("top", "front", "back", "left", "right"))
    # legs: trousers, soft darker shoes at the bottom
    fill_box(img, LEG, pants, seed + 2, faces=("front", "back", "left", "right", "bottom"))
    for f in ("front", "back", "left", "right"):
        x, y, w, h = LEG[f]
        for yy in range(y + h - 2, y + h):
            for xx in range(x, x + w):
                px(img, xx, yy, ramp(spec.get("shoes", "maroon"), 0.35 + 0.2 * (yy == y + h - 2)))
    # robe / coat
    style = spec.get("style", "coat")
    fill_box(img, ROBE, coat, seed + 3, faces=("top", "front", "back", "left", "right"), base=spec.get("coat_base", 0.55))
    fx, fy, fw, fh = ROBE["front"]
    if style == "open":       # open front shows the shirt in a centre strip
        for yy in range(fy, fy + 11):
            for xx in range(fx + 3, fx + 5):
                px(img, xx, yy, ramp(shirt, 0.62 - 0.2 * (yy - fy) / 11))
    if style in ("open", "coat"):  # lower robe reads as trousers under a coat hem
        hem = spec.get("hem", 13)
        for f in ("front", "back", "left", "right"):
            x, y, w, h = ROBE[f]
            r = face(w, h - hem, pants, "side", seed + 9, cell=2, rim=False, base=0.5)
            blit(img, x, y + hem, r)
            for xx in range(x, x + w):  # soft shadow under the hem, one row, fading
                c = img.getpixel((xx, y + hem))[:3]
                px(img, xx, y + hem, mix(c, ramp(pants, 0.0), 0.35))
    if spec.get("belt"):
        for f in ("front", "back", "left", "right"):
            x, y, w, h = ROBE[f]
            for xx in range(x, x + w):
                px(img, xx, y + 10, ramp(spec["belt"], 0.55))
                px(img, xx, y + 11, ramp(spec["belt"], 0.35))
    if spec.get("buttons"):
        for yy in (fy + 3, fy + 6, fy + 9):
            px(img, fx + 4, yy, ramp(spec["buttons"], 0.85))
            px(img, fx + 3, yy, ramp(spec["buttons"], 0.55))
    if spec.get("apron"):      # long apron on the front and halfway round the sides
        a = spec["apron"]
        top = 9
        r = face(fw, fh - top, a, "side", seed + 11, cell=2)
        blit(img, fx, fy + top, r)
        for f in ("left", "right"):
            x, y, w, h = ROBE[f]
            cols = range(x, x + 2) if f == "left" else range(x + w - 2, x + w)
            for yy in range(y + top, y + h):
                for xx in cols:
                    px(img, xx, yy, ramp(a, 0.5 - 0.25 * (yy - y - top) / (h - top)))
        for xx in range(fx, fx + fw):  # apron string, soft
            px(img, xx, fy + top, mix(ramp(a, 0.6), (252, 236, 210), 0.3))
    if spec.get("scarf"):
        s = spec["scarf"]
        for f in ("front", "back", "left", "right"):
            x, y, w, h = ROBE[f]
            for xx in range(x, x + w):
                px(img, xx, y, ramp(s, 0.8))
                px(img, xx, y + 1, ramp(s, 0.6))
        x, y, w, h = ROBE["top"]
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                px(img, xx, yy, ramp(s, 0.75))
        for yy in range(fy + 2, fy + 6):  # scarf tail hanging on the chest
            px(img, fx + 5, yy, ramp(s, 0.6 - 0.05 * (yy - fy)))
            px(img, fx + 6, yy, ramp(s, 0.45 - 0.05 * (yy - fy)))
    hat = spec.get("hat")
    if hat:
        kind, mat = hat
        x, y, w, h = HAT["top"]
        blit(img, x, y, face(w, h, mat, "top", seed + 21, cell=2))
        depth = 3 if kind == "beanie" else 2
        for f in ("front", "back", "left", "right"):
            x, y, w, h = HAT[f]
            r = face(w, depth + 1, mat, "side", seed + 22, cell=2, rim=False)
            blit(img, x, y, r[:depth])
            for xx in range(x, x + w):  # folded cuff line, soft and lighter
                px(img, xx, y + depth, mix(ramp(mat, 0.7), (252, 236, 210), 0.2) if kind == "beanie" else ramp(mat, 0.35))
        if kind == "scarf":  # headscarf knot at the back
            x, y, w, h = HAT["back"]
            for yy in range(y + 2, y + 5):
                for xx in range(x + 3, x + 5):
                    px(img, xx, yy, ramp(mat, 0.5))
    return img


CUSTOMERS = [
    dict(shirt="cream", coat="rose", pants="dark", style="open"),
    dict(shirt="steel", coat="mustard", pants="maroon", style="coat", hat=("beanie", "rose")),
    dict(shirt="cream", coat="sage", pants="dark", style="coat", scarf="mustard"),
    dict(shirt="rose", coat="cream", pants="steel", style="dress", belt="rose"),
    dict(shirt="mustard", coat="steel", pants="dark", style="open", hat=("beanie", "cream")),
    dict(shirt="sage", coat="maroon", pants="wood", style="coat", scarf="cream", coat_base=0.7),
    dict(shirt="cream", coat="mustard", pants="sage", style="dress", hat=("scarf", "rose")),
    dict(shirt="steel", coat="rose", pants="dark", style="coat", hat=("beanie", "sage")),
]
# 8 = food critic: dark maroon coat, cream scarf, steel beret (hat brim reads as a beret)
CUSTOMERS.append(dict(shirt="cream", coat="maroon", pants="dark", style="coat", scarf="cream", hat=("beanie", "steel"), coat_base=0.35))
for i, spec in enumerate(CUSTOMERS):
    outfit(spec, 100 + i * 31).save(f"{OUT}/customer/outfit_{i}.png")

# Cashier: caramel vest over a cream shirt, steel buttons, teal belt, dark trousers (+ teal cap)
outfit(dict(shirt="cream", coat="wood", pants="maroon", style="open", buttons="steel", belt="teal", hem=12, coat_base=0.68,
            sleeve="cream", shoes="maroon"), 7).save(f"{OUT}/staff/cashier.png")
# Waiter: cream shirt, maroon vest, long teal apron (+ teal bow tie)
outfit(dict(shirt="cream", coat="maroon", pants="dark", style="dress", apron="teal", sleeve="cream",
            coat_base=0.75, shoes="maroon"), 9).save(f"{OUT}/staff/waiter.png")

# Extras atlas 64x32: cap (crown + brim) and bow tie, see StaffExtrasModel
ex = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
crown = box(0, 0, 9, 3, 9)
brim = box(0, 12, 9, 1, 4)
for k, f in enumerate(("top", "front", "back", "left", "right", "bottom")):
    x, y, w, h = crown[f]
    kind = "top" if f in ("top", "bottom") else "side"
    blit(ex, x, y, face(w, h, "teal", kind, 300 + k, cell=2, base=0.6))
    if f != "top" and f != "bottom":  # caramel band around the crown, middle row
        for xx in range(x, x + w):
            px(ex, xx, y + 2, ramp("wood", 0.6))
for k, f in enumerate(("top", "front", "back", "left", "right", "bottom")):
    x, y, w, h = brim[f]
    blit(ex, x, y, face(w, h, "teal", "top", 320 + k, cell=2, base=0.45))
for n, u in enumerate((0, 8, 16)):
    b = box(u, 20, 3, 3, 1) if n != 1 else box(u, 20, 2, 2, 1)
    for f in ("top", "front", "back", "left", "right", "bottom"):
        x, y, w, h = b[f]
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                if 0 <= xx < 64 and 0 <= yy < 32:
                    px(ex, xx, yy, ramp("teal", 0.55 if n == 1 else 0.4 + 0.15 * (yy == y)))
ex.save(f"{OUT}/staff/extras.png")
print("ok")

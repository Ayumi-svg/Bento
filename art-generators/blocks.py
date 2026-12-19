"""Builds Bento block models + per-face atlases (2 px per model unit)."""
import json, math, os, sys, zlib
from PIL import Image
sys.path.insert(0, os.path.dirname(__file__))
from paint import face, blit, mix, ramp

RES = sys.argv[1]
TEX = os.path.join(RES, "assets/bento/textures/block")
MOD = os.path.join(RES, "assets/bento/models/block")
os.makedirs(TEX, exist_ok=True)
os.makedirs(MOD, exist_ok=True)
PX = 2


def E(frm, to, mat, top=None, special=None, skip=(), fm=None):
    return {"from": frm, "to": to, "mat": mat, "top": top or mat, "special": special or {}, "skip": set(skip), "fm": fm or {}}


def dims(e, d):
    (x1, y1, z1), (x2, y2, z2) = e["from"], e["to"]
    return {"north": (x2 - x1, y2 - y1), "south": (x2 - x1, y2 - y1),
            "east": (z2 - z1, y2 - y1), "west": (z2 - z1, y2 - y1),
            "up": (x2 - x1, z2 - z1), "down": (x2 - x1, z2 - z1)}[d]


def keypad(w, h, seed):
    rows = face(w, h, "cream", "top", seed)
    kw, kh = max(2, w // 5), max(2, h // 4)
    for r in range(2):
        for c in range(3):
            x0 = 2 + c * (kw + (w - 4 - 3 * kw) // 2)
            y0 = 2 + r * (kh + 2)
            for y in range(y0, min(h - 1, y0 + kh)):
                for x in range(x0, min(w - 1, x0 + kw)):
                    t = 0.75 - 0.3 * (y - y0) / max(1, kh - 1)
                    rows[y][x] = ramp("steel" if (r + c) % 3 else "teal", t)
    return rows


def screen(w, h, seed):
    rows = face(w, h, "teal", "side", seed, base=0.5)
    # soft glowing digits band (an emerald-coloured price readout)
    for x in range(3, w - 3):
        for y in range(h // 2 - 1, h // 2 + 1):
            if (x // 2) % 3 != 2:
                rows[y][x] = mix(rows[y][x], (120, 210, 130), 0.55)
    return rows


def glass(w, h, seed):
    rows = [[None] * w for _ in range(h)]
    for y in range(h):
        for x in range(w):
            edge = x == 0 or y == 0 or x == w - 1 or y == h - 1
            if edge:
                rows[y][x] = mix(ramp("steel", 0.85), (252, 246, 230), 0.4)
    # two soft glints
    for k in range(min(w, h) // 3):
        for gx, gy in ((2 + k, h - 3 - k), (5 + k, h - 3 - k)):
            if 0 < gx < w - 1 and 0 < gy < h - 1:
                rows[gy][gx] = mix(ramp("steel", 0.95), (255, 255, 255), 0.5)
    return rows

FONT = {"O": ["111", "101", "101", "101", "111"], "P": ["111", "101", "111", "100", "100"], "E": ["111", "100", "110", "100", "111"],
        "N": ["101", "111", "111", "111", "101"], "C": ["111", "100", "100", "100", "111"], "L": ["100", "100", "100", "100", "111"],
        "S": ["111", "100", "111", "001", "111"], "D": ["110", "101", "101", "101", "110"], "M": ["101", "111", "111", "101", "101"],
        "U": ["101", "101", "101", "101", "111"]}

def lettered(word, mat, ink):
    def f(w, h, seed):
        rows = face(w, h, mat, "side", seed, base=0.5)
        tw = len(word) * 4 - 1
        x0, y0 = (w - tw) // 2, (h - 5) // 2
        for i, ch in enumerate(word):
            for yy, line in enumerate(FONT[ch]):
                for xx, bit in enumerate(line):
                    if bit == "1" and 0 <= x0 + i * 4 + xx < w and 0 <= y0 + yy < h:
                        rows[y0 + yy][x0 + i * 4 + xx] = ink
        return rows
    return f

def board(w, h, seed):
    return face(w, h, "teal", "side", seed, base=0.45, rim=True)

SPECIAL = {"keypad": keypad, "screen": screen, "glass": glass, "board": board,
           "open": lettered("OPEN", "teal", (236, 224, 180)), "closed": lettered("CLOSED", "maroon", (236, 224, 206))}


def build(name, elements, particle_mat="wood"):
    faces = []
    for i, e in enumerate(elements):
        for d in ("north", "south", "east", "west", "up", "down"):
            if d in e["skip"]:
                continue
            if d == "down" and e["from"][1] == 0:
                continue
            w, h = dims(e, d)
            pw, ph = max(1, math.ceil(w * PX - 1e-6)), max(1, math.ceil(h * PX - 1e-6))
            faces.append((i, d, pw, ph))
    # shelf packing, tallest first
    order = sorted(range(len(faces)), key=lambda k: -faces[k][3])
    size = 64
    while True:
        placed, x, y, rowh, ok = {}, 0, 0, 0, True
        for k in order:
            _, _, pw, ph = faces[k]
            if x + pw > size:
                x, y, rowh = 0, y + rowh, 0
            if y + ph > size:
                ok = False
                break
            placed[k] = (x, y)
            x += pw
            rowh = max(rowh, ph)
        if ok:
            break
        size *= 2
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    model_elems = [dict(frm=e["from"], to=e["to"], faces={}) for e in elements]
    for k, (i, d, pw, ph) in enumerate(faces):
        e = elements[i]
        px, py = placed[k]
        seed = zlib.crc32(f"{name}{i}{d}".encode())
        kind = "top" if d in ("up", "down") else "side"
        mat = e["fm"].get(d, e["top"] if d == "up" else e["mat"])
        sp = e["special"].get(d)
        if sp:
            rows = SPECIAL[sp](pw, ph, seed)
        else:
            w, h = dims(e, d)
            grain = "v" if (kind == "side" and h > w * 1.6) else "h"
            rows = face(pw, ph, mat, kind, seed, grain=grain)
        if d == "down":
            rows = [[(mix(c, (0, 0, 0), 0.25) if c is not None else None) for c in r] for r in rows]
        for yy, r in enumerate(rows):
            for xx, c in enumerate(r):
                if c is not None:
                    img.putpixel((px + xx, py + yy), tuple(int(round(v)) for v in c) + (255,))
        s = 16.0 / size
        model_elems[i]["faces"][d] = {"uv": [round(px * s, 4), round(py * s, 4), round((px + pw) * s, 4), round((py + ph) * s, 4)], "texture": "#all"}
    img.save(os.path.join(TEX, name + ".png"))
    model = {
        "parent": "minecraft:block/block",
        "textures": {"all": "bento:block/" + name, "particle": "bento:block/" + name},
        "elements": [{"from": m["frm"], "to": m["to"], "faces": m["faces"]} for m in model_elems],
    }
    with open(os.path.join(MOD, name + ".json"), "w") as f:
        json.dump(model, f, indent=1)
    print(name, size, len(faces), "faces")


# Facing north = front toward -z. Seen from the front, +x is on the viewer's left.
build("cash_register", [
    E([1, 0, 1.5], [15, 1.5, 15], "dark"),                          # stepped foot
    E([1.5, 1.5, 2], [14.5, 4.5, 14.5], "dark"),                    # drawer case
    E([3, 2, 1.5], [13, 4, 2], "wood"),                             # drawer front
    E([7, 2.5, 1], [9, 3.5, 1.5], "steel"),                         # drawer pull
    E([2, 4.5, 3.5], [14, 8.5, 14], "wood"),                        # body
    E([1.5, 7.5, 3], [14.5, 8.5, 4], "steel"),                      # steel strap over the front edge
    E([3, 8.5, 4], [13, 9.5, 10], "cream", special={"up": "keypad"}),  # keypad
    E([6.5, 8.5, 11], [9.5, 11, 13], "steel"),                      # display post
    E([2.5, 11, 10], [13.5, 15.5, 13.5], "wood"),                   # display frame
    E([3.5, 11.5, 13.5], [12.5, 15, 14], "teal", special={"south": "screen"}),  # customer-side screen (faces the line)
])

build("display_shelf", [
    E([0, 0, 2], [2, 15, 16], "dark"),                              # left post
    E([14, 0, 2], [16, 15, 16], "dark"),                            # right post
    E([2, 0, 14], [14, 15, 16], "maroon", fm={"south": "dark", "up": "dark"}),                          # dark backing
    E([2, 0, 2.5], [14, 2, 14], "wood"),                            # bottom board
    E([2, 7, 2.5], [14, 9, 14], "wood"),                            # middle board
    E([2, 1.2, 2], [14, 2.2, 2.6], "steel"),                        # bottom price lip
    E([2, 8.2, 2], [14, 9.2, 2.6], "steel"),                        # middle price lip
    E([-0.5, 15, 1], [16.5, 17, 16.5], "wood"),                     # overhanging cornice
])

build("serving_counter", [
    E([0.5, 0, 0.5], [15.5, 1.5, 15.5], "dark"),                    # stepped base
    E([1, 1.5, 1.5], [15, 12.5, 14.5], "wood"),                     # body (inset panel shows between frame)
    E([1, 1.5, 1], [3, 12.5, 1.5], "dark"),                         # front stiles / rails
    E([13, 1.5, 1], [15, 12.5, 1.5], "dark"),
    E([3, 1.5, 1], [13, 3.5, 1.5], "dark"),
    E([3, 10.5, 1], [13, 12.5, 1.5], "dark"),
    E([0, 12.5, 0], [16, 13, 16], "steel"),                         # steel band under the top
    E([0, 13, 0], [16, 15, 16], "wood"),                            # top
])

build("dining_table_top", [
    E([0, 13, 0], [16, 15, 16], "wood"),                            # top (seamless when joined)
])
build("dining_table_apron", [
    E([0, 11, 1], [16, 13, 2.5], "dark"),                           # north rail, inset under the top
])
build("dining_table_leg", [
    E([1, 0, 1], [3.5, 11, 3.5], "dark"),                           # corner leg (north-west)
    E([0.6, 0, 0.6], [3.9, 1.2, 3.9], "dark"),                      # little foot
    E([0.7, 7, 0.7], [3.8, 8, 3.8], "steel"),                       # steel strap
])
build("dining_table", [                                             # item / standalone look
    E([0, 13, 0], [16, 15, 16], "wood"),
    E([0, 11, 1], [16, 13, 2.5], "dark"), E([0, 11, 13.5], [16, 13, 15], "dark"),
    E([1, 11, 0], [2.5, 13, 16], "dark"), E([13.5, 11, 0], [15, 13, 16], "dark"),
    E([1, 0, 1], [3.5, 11, 3.5], "dark"), E([12.5, 0, 1], [15, 11, 3.5], "dark"),
    E([1, 0, 12.5], [3.5, 11, 15], "dark"), E([12.5, 0, 12.5], [15, 11, 15], "dark"),
    E([0.7, 7, 0.7], [3.8, 8, 3.8], "steel"), E([12.2, 7, 0.7], [15.3, 8, 3.8], "steel"),
    E([0.7, 7, 12.2], [3.8, 8, 15.3], "steel"), E([12.2, 7, 12.2], [15.3, 8, 15.3], "steel"),
])

build("dining_chair", [
    E([2.5, 0, 2.5], [4.5, 7, 4.5], "dark"),
    E([11.5, 0, 2.5], [13.5, 7, 4.5], "dark"),
    E([2.5, 0, 11.5], [4.5, 7, 13.5], "dark"),
    E([11.5, 0, 11.5], [13.5, 7, 13.5], "dark"),
    E([2, 7, 2], [14, 8.5, 14], "wood"),                            # seat
    E([3, 8.5, 3], [13, 9.5, 12], "cream"),                         # cushion
    E([2.5, 8.5, 12], [4.5, 17.5, 14], "dark"),                     # back posts
    E([11.5, 8.5, 12], [13.5, 17.5, 14], "dark"),
    E([4.5, 11.5, 12.5], [11.5, 16.5, 13.5], "wood"),               # back rest
    E([2, 17.5, 11.5], [14, 19, 14.5], "wood"),                     # cap rail
])

build("market_crate", [
    E([0, 0, 8.5], [16, 1.5, 16], "dark"),                          # back crate base
    E([0, 1.5, 8.5], [16, 12, 9.5], "wood"),                        # back crate front wall (low lip)
    E([0, 1.5, 15], [16, 13, 16], "wood"),                          # back wall
    E([0, 1.5, 9.5], [1.5, 13, 15], "wood"),                        # sides
    E([14.5, 1.5, 9.5], [16, 13, 15], "wood"),
    E([1.5, 1.5, 9.5], [14.5, 9, 15], "dark"),                      # raised floor of the back bin
    E([0, 0, 1], [16, 1, 8.5], "dark"),                             # front crate base
    E([0, 1, 1], [16, 6, 2], "wood"),                               # front crate walls
    E([0, 1, 7.5], [16, 6, 8.5], "wood"),
    E([0, 1, 2], [1.5, 6, 7.5], "wood"),
    E([14.5, 1, 2], [16, 6, 7.5], "wood"),
    E([1.5, 1, 2], [14.5, 2.5, 7.5], "dark"),                       # front bin floor
    E([-0.3, 3, 0.7], [16.3, 4, 1.3], "steel"),                     # steel band
    E([-0.3, 9, 8.2], [16.3, 10, 8.8], "steel"),
])

build("pastry_case", [
    E([0, 0, 0], [16, 1.5, 16], "dark"),                            # stepped base
    E([0.5, 1.5, 0.5], [15.5, 6, 15.5], "wood"),                    # cabinet
    E([0, 6, 0], [16, 7, 16], "steel"),                             # steel lip
    E([0.5, 7, 0.5], [15.5, 15, 15.5], "cream", special={"north": "glass", "south": "glass", "east": "glass", "west": "glass", "up": "glass"}),
    E([1, 10.6, 1], [15, 11.2, 15], "cream"),                       # inner shelf
    E([0, 15, 0], [16, 16, 1.2], "wood"),                           # thin top frame
    E([0, 15, 14.8], [16, 16, 16], "wood"),
    E([0, 15, 1.2], [1.2, 16, 14.8], "wood"),
    E([14.8, 15, 1.2], [16, 16, 14.8], "wood"),
    E([0, 7, 0], [1.2, 15, 1.2], "wood"), E([14.8, 7, 0], [16, 15, 1.2], "wood"),   # corner posts
    E([0, 7, 14.8], [1.2, 15, 16], "wood"), E([14.8, 7, 14.8], [16, 15, 16], "wood"),
])

build("menu_board", [
    E([0, 2, 14], [16, 15, 16], "wood"),                            # frame against the wall
    E([1, 3, 13.5], [15, 14, 14], "teal", special={"north": "board"}),  # chalk board
    E([0.5, 14.5, 13], [15.5, 16, 16], "wood"),                     # little cornice
])

build("shop_sign_open", [
    E([7, 0, 7], [9, 10, 9], "dark"),                               # post
    E([5.5, 0, 5.5], [10.5, 1, 10.5], "dark"),                      # foot
    E([1, 10, 7.25], [15, 16, 8.75], "teal", special={"north": "open", "south": "open"}),
    E([0.5, 15.5, 7], [15.5, 16.5, 9], "wood"),                     # cap
])
build("shop_sign_closed", [
    E([7, 0, 7], [9, 10, 9], "dark"),
    E([5.5, 0, 5.5], [10.5, 1, 10.5], "dark"),
    E([1, 10, 7.25], [15, 16, 8.75], "maroon", special={"north": "closed", "south": "closed"}),
    E([0.5, 15.5, 7], [15.5, 16.5, 9], "wood"),
])

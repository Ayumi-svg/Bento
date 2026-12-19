"""Shared texture painter in NamiSan's jelly/matte style."""
import random

RAMPS = {
    "wood":   [(92, 48, 42), (136, 80, 58), (172, 108, 72), (202, 138, 90), (228, 168, 112)],
    "dark":   [(70, 36, 36), (106, 58, 48), (142, 84, 62), (174, 112, 78), (206, 144, 96)],
    "steel":  [(62, 86, 110), (96, 122, 146), (130, 156, 178), (176, 204, 218)],
    "cream":  [(184, 160, 146), (214, 196, 178), (236, 224, 206), (252, 246, 230)],
    "teal":   [(18, 48, 46), (34, 70, 64), (50, 96, 84), (70, 122, 104)],
    "maroon": [(30, 14, 26), (52, 26, 38), (72, 38, 48), (90, 48, 56)],
    "rose":   [(120, 52, 56), (160, 76, 74), (196, 108, 98), (222, 146, 128)],
    "mustard": [(130, 92, 40), (176, 132, 56), (214, 170, 78), (238, 204, 120)],
    "sage":   [(58, 80, 60), (84, 110, 82), (114, 140, 104), (150, 172, 132)],
}
CREAM_TINT = (252, 236, 210)
GRAINY = {"wood", "dark"}


def ramp(name, t):
    """Continuous sample of a ramp, t in 0..1 (0 dark, 1 light)."""
    r = RAMPS[name]
    t = max(0.0, min(1.0, t)) * (len(r) - 1)
    i = min(int(t), len(r) - 2)
    f = t - i
    a, b = r[i], r[i + 1]
    return tuple(a[k] + (b[k] - a[k]) * f for k in range(3))


def mix(a, b, f):
    return tuple(a[k] + (b[k] - a[k]) * f for k in range(3))


def face(w, h, mat, kind="side", seed=0, grain="h", base=0.55, rim=True, cell=3):
    """Returns rows of RGB tuples for one face (w x h pixels)."""
    rnd = random.Random(seed)
    # 1) gentle block patches
    cw, ch = (w + cell - 1) // cell, (h + cell - 1) // cell
    states = [[0] * cw for _ in range(ch)]
    for cy in range(ch):
        for cx in range(cw):
            r = rnd.random()
            if cx > 0 and r < 0.6:
                states[cy][cx] = states[cy][cx - 1]
            elif cy > 0 and r < 0.8:
                states[cy][cx] = states[cy - 1][cx]
            else:
                states[cy][cx] = rnd.choice((-1, 0, 0, 1))
    step = 1.0 / (len(RAMPS[mat]) - 1)
    soft = 0.38 if mat in GRAINY else 0.28
    out = []
    for y in range(h):
        row = []
        for x in range(w):
            if kind == "side":
                g = base + 0.10 - 0.22 * (y / max(1, h - 1))   # lighter top, darker bottom
            else:
                g = base + 0.14                                   # calm, lighter top faces
            g += states[y // cell][x // cell] * step * soft
            row.append(ramp(mat, g))
        out.append(row)
    # 2) soft wood grain: short streaks along the plank
    if mat in GRAINY and w * h >= 24:
        n = max(1, (w * h) // 40)
        for _ in range(n):
            if grain == "h" and w >= 6:
                ln = rnd.randint(4, min(8, w))
                x0, y0 = rnd.randint(0, w - ln), rnd.randint(0, h - 1)
                for x in range(x0, x0 + ln):
                    out[y0][x] = mix(out[y0][x], ramp(mat, 0.1), 0.2)
            elif grain == "v" and h >= 6:
                ln = rnd.randint(4, min(8, h))
                x0, y0 = rnd.randint(0, w - 1), rnd.randint(0, h - ln)
                for y in range(y0, y0 + ln):
                    out[y][x0] = mix(out[y][x0], ramp(mat, 0.1), 0.2)
    # 3) one faded edge: warm pale top fading in, light left, darker bottom/right
    if rim and kind == "side" and w >= 4 and h >= 4:
        for x in range(w):
            out[0][x] = mix(out[0][x], CREAM_TINT, 0.40)
            if h >= 6:
                out[1][x] = mix(out[1][x], CREAM_TINT, 0.15)
            out[h - 1][x] = mix(out[h - 1][x], ramp(mat, 0.0), 0.30)
        for y in range(1, h - 1):
            out[y][0] = mix(out[y][0], CREAM_TINT, 0.16)
            out[y][w - 1] = mix(out[y][w - 1], ramp(mat, 0.0), 0.16)
    return out


def blit(img, x0, y0, rows):
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            img.putpixel((x0 + x, y0 + y), tuple(int(round(v)) for v in c) + (255,))

import math, sys
import numpy as np
from PIL import Image

import os
V = os.environ.get("VILLAGER_TEXTURE", "villager.png")


def cube(tex, u, v, x, y, z, w, h, d, g=0.0, pivot=(0, 0, 0), xrot=0.0, ts=(64, 64)):
    x1, y1, z1, x2, y2, z2 = x - g, y - g, z - g, x + w + g, y + h + g, z + d + g
    P = {}
    def pt(px, py, pz):
        c, s = math.cos(xrot), math.sin(xrot)
        yy, zz = py * c - pz * s, py * s + pz * c
        X, Y, Z = px + pivot[0], yy + pivot[1], zz + pivot[2]
        return np.array([X, 24 - Y, Z], float)
    R = {"front": ((u + d, v + d, w, h), pt(x1, y1, z1), pt(x2, y1, z1), pt(x1, y2, z1)),
         "back": ((u + 2 * d + w, v + d, w, h), pt(x2, y1, z2), pt(x1, y1, z2), pt(x2, y2, z2)),
         "right": ((u, v + d, d, h), pt(x1, y1, z2), pt(x1, y1, z1), pt(x1, y2, z2)),
         "left": ((u + d + w, v + d, d, h), pt(x2, y1, z1), pt(x2, y1, z2), pt(x2, y2, z1)),
         "top": ((u + d, v, w, d), pt(x1, y1, z2), pt(x2, y1, z2), pt(x1, y1, z1)),
         "bottom": ((u + d + w, v, w, d), pt(x1, y2, z1), pt(x2, y2, z1), pt(x1, y2, z2))}
    return [(tex, r, o, a, b, k) for k, (r, o, a, b) in R.items()]


SH = {"top": 1.0, "bottom": 0.5, "front": 0.9, "back": 0.7, "left": 0.75, "right": 0.75}


def draw(quads, out, yaw=200, size=300, scale=7):
    a = math.radians(yaw)
    Rm = np.array([[math.cos(a), 0, math.sin(a)], [0, 1, 0], [-math.sin(a), 0, math.cos(a)]])
    b = math.radians(12)
    Pm = np.array([[1, 0, 0], [0, math.cos(b), -math.sin(b)], [0, math.sin(b), math.cos(b)]])
    M = Pm @ Rm
    img = np.zeros((size, size, 3)) + np.array([226, 214, 196])
    zb = np.full((size, size), -1e9)
    def proj(p):
        q = M @ (p - np.array([0, 16, 0]))
        return np.array([size / 2 + q[0] * scale, size / 2 - q[1] * scale, q[2]])
    for tex, (ru, rv, rw, rh), o, u, v, k in quads:
        o, u, v = proj(o), proj(u), proj(v)
        eu, ev = u - o, v - o
        det = eu[0] * ev[1] - eu[1] * ev[0]
        if abs(det) < 1e-6: continue
        xs = [o[0], u[0], v[0], u[0] + ev[0]]; ys = [o[1], u[1], v[1], u[1] + ev[1]]
        x0, x1 = max(0, int(min(xs))), min(size - 1, int(max(xs)) + 1)
        y0, y1 = max(0, int(min(ys))), min(size - 1, int(max(ys)) + 1)
        if x1 <= x0 or y1 <= y0: continue
        X, Y = np.meshgrid(np.arange(x0, x1) + .5, np.arange(y0, y1) + .5)
        dx, dy = X - o[0], Y - o[1]
        s = (dx * ev[1] - dy * ev[0]) / det
        t = (eu[0] * dy - eu[1] * dx) / det
        ins = (s >= 0) & (s < 1) & (t >= 0) & (t < 1)
        z = o[2] + s * eu[2] + t * ev[2]
        th, tw = tex.shape[:2]
        tu = np.clip((ru + s * rw).astype(int), 0, tw - 1); tv = np.clip((rv + t * rh).astype(int), 0, th - 1)
        col = tex[tv, tu]
        sub = zb[y0:y1, x0:x1]
        ok = ins & (z > sub - 0.001) & (col[..., 3] > 0)
        sub[ok] = z[ok]
        img[y0:y1, x0:x1][ok] = col[..., :3][ok] * SH[k]
    Image.fromarray(img.clip(0, 255).astype(np.uint8)).save(out)


def villager(overlays, extras=None, role=None):
    base = np.asarray(Image.open(V).convert("RGBA")).astype(float)
    texs = [base] + [np.asarray(Image.open(o).convert("RGBA")).astype(float) for o in overlays]
    q = []
    for i, t in enumerate(texs):
        g = 0.001 * i
        q += cube(t, 0, 0, -4, -10, -4, 8, 10, 8, g)                 # head
        q += cube(t, 32, 0, -4, -10, -4, 8, 10, 8, 0.51 + g)          # hat layer
        q += cube(t, 24, 0, -1, -1, -6, 2, 4, 2, g, pivot=(0, -2, 0))  # nose
        q += cube(t, 16, 20, -4, 0, -3, 8, 12, 6, g)                  # body
        q += cube(t, 0, 38, -4, 0, -3, 8, 20, 6, 0.5 + g)             # robe
        for sx in (-2, 2):
            q += cube(t, 0, 22, -2, 0, -2, 4, 12, 4, g, pivot=(sx, 12, 0))
        q += cube(t, 44, 22, -8, -2, -2, 4, 8, 4, g, pivot=(0, 3, -1), xrot=-0.75)
        q += cube(t, 44, 22, 4, -2, -2, 4, 8, 4, g, pivot=(0, 3, -1), xrot=-0.75)
        q += cube(t, 40, 38, -4, 2, -2, 8, 4, 4, g, pivot=(0, 3, -1), xrot=-0.75)
    if extras:
        e = np.asarray(Image.open(extras).convert("RGBA")).astype(float)
        if role == "cashier":
            q += cube(e, 0, 0, -4.5, -12, -4.5, 9, 3, 9)
            q += cube(e, 0, 12, -4.5, -10, -8.5, 9, 1, 4)
        else:
            q += cube(e, 0, 20, -4, 0.2, -4.4, 3, 3, 1)
            q += cube(e, 8, 20, -1, 0.7, -4.8, 2, 2, 1)
            q += cube(e, 16, 20, 1, 0.2, -4.4, 3, 3, 1)
    return q


if __name__ == "__main__":
    T = sys.argv[1]
    items = [([f"{T}/staff/cashier.png"], "cashier"), ([f"{T}/staff/waiter.png"], "waiter")]
    items += [([f"{T}/customer/outfit_{i}.png"], None) for i in range(8)]
    tiles = []
    for i, (ov, role) in enumerate(items):
        p = f"out/p{i}.png"
        draw(villager(ov, f"{T}/staff/extras.png" if role else None, role), p, yaw=200)
        tiles.append(p)
    sheet = Image.new("RGB", (300 * 5, 300 * 2))
    for i, p in enumerate(tiles):
        sheet.paste(Image.open(p), ((i % 5) * 300, (i // 5) * 300))
    sheet.save("out/people.png")

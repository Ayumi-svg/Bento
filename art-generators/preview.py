"""Tiny ortho renderer for block-model JSON (affine textured quads, z-buffer)."""
import json, sys, math
import numpy as np
from PIL import Image

SHADE = {"up": 1.0, "down": 0.5, "north": 0.8, "south": 0.8, "east": 0.6, "west": 0.6}


def corners(f, t, d):
    (x1, y1, z1), (x2, y2, z2) = f, t
    # returns (origin=top-left of texture, u-axis end, v-axis end) as seen from outside
    if d == "north": return (x2, y2, z1), (x1, y2, z1), (x2, y1, z1)
    if d == "south": return (x1, y2, z2), (x2, y2, z2), (x1, y1, z2)
    if d == "west":  return (x1, y2, z1), (x1, y2, z2), (x1, y1, z1)
    if d == "east":  return (x2, y2, z2), (x2, y2, z1), (x2, y1, z2)
    if d == "up":    return (x1, y2, z1), (x2, y2, z1), (x1, y2, z2)
    if d == "down":  return (x1, y1, z2), (x2, y1, z2), (x1, y1, z1)


def render(model_path, tex_path, out, yaw=-35, pitch=30, size=420, scale=16):
    m = json.load(open(model_path))
    tex = np.asarray(Image.open(tex_path).convert("RGBA")).astype(float)
    th, tw = tex.shape[:2]
    a, b = math.radians(yaw), math.radians(pitch)
    R = np.array([[math.cos(a), 0, math.sin(a)], [0, 1, 0], [-math.sin(a), 0, math.cos(a)]])
    P = np.array([[1, 0, 0], [0, math.cos(b), -math.sin(b)], [0, math.sin(b), math.cos(b)]])
    M = P @ R
    img = np.zeros((size, size, 3)) + np.array([226, 214, 196])
    zb = np.full((size, size), -1e9)

    def proj(p):
        q = M @ (np.array(p, float) - 8)
        return np.array([size / 2 + q[0] * scale, size / 2 - q[1] * scale, q[2]])

    for el in m["elements"]:
        for d, fc in el["faces"].items():
            o, u, v = [proj(c) for c in corners(el["from"], el["to"], d)]
            eu, ev = u - o, v - o
            det = eu[0] * ev[1] - eu[1] * ev[0]
            if abs(det) < 1e-6: continue
            # back-face cull: normal facing away from viewer
            if det < 0: continue
            xs = [o[0], u[0], v[0], u[0] + ev[0]]; ys = [o[1], u[1], v[1], u[1] + ev[1]]
            x0, x1 = max(0, int(min(xs))), min(size - 1, int(max(xs)) + 1)
            y0, y1 = max(0, int(min(ys))), min(size - 1, int(max(ys)) + 1)
            if x1 <= x0 or y1 <= y0: continue
            X, Y = np.meshgrid(np.arange(x0, x1) + 0.5, np.arange(y0, y1) + 0.5)
            dx, dy = X - o[0], Y - o[1]
            s = (dx * ev[1] - dy * ev[0]) / det
            t = (eu[0] * dy - eu[1] * dx) / det
            inside = (s >= 0) & (s < 1) & (t >= 0) & (t < 1)
            z = o[2] + s * eu[2] + t * ev[2]
            uv = fc["uv"]
            tu = (uv[0] + s * (uv[2] - uv[0])) / 16 * tw
            tv = (uv[1] + t * (uv[3] - uv[1])) / 16 * th
            tu = np.clip(tu.astype(int), 0, tw - 1); tv = np.clip(tv.astype(int), 0, th - 1)
            col = tex[tv, tu]
            sub = zb[y0:y1, x0:x1]
            ok = inside & (z > sub) & (col[..., 3] > 0)
            sub[ok] = z[ok]
            img[y0:y1, x0:x1][ok] = col[..., :3][ok] * SHADE[d]
    Image.fromarray(img.clip(0, 255).astype(np.uint8)).save(out)


if __name__ == "__main__":
    import os
    res = sys.argv[1]
    outdir = sys.argv[2]
    tiles = []
    for name in ["cash_register", "display_shelf", "serving_counter", "dining_table", "dining_chair"]:
        for yaw, tag in ((-35, "front"), (145, "back")):
            p = f"{outdir}/{name}_{tag}.png"
            render(f"{res}/assets/bento/models/block/{name}.json", f"{res}/assets/bento/textures/block/{name}.png", p, yaw=yaw)
            tiles.append(p)
    ims = [Image.open(p) for p in tiles]
    sheet = Image.new("RGB", (420 * 4, 420 * 3), (226, 214, 196))
    for i, im in enumerate(ims):
        sheet.paste(im, ((i % 4) * 420, (i // 4) * 420))
    sheet.save(f"{outdir}/sheet.png")

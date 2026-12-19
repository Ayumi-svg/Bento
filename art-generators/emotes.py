"""Emotion bubbles 5 x 16px: love, happy, okay, angry, impatient."""
import sys
from PIL import Image
import paint
from paint import ramp, mix
paint.RAMPS["face"] = [(176, 120, 40), (222, 168, 64), (246, 204, 96), (255, 230, 150)]
paint.RAMPS["red"] = [(140, 40, 44), (196, 64, 64), (230, 98, 90), (246, 140, 128)]
im = Image.new("RGBA", (80, 16), (0, 0, 0, 0))
def px(x, y, c): im.putpixel((x, y), tuple(int(v) for v in c) + (255,))
def bubble(ox):
    for y in range(1, 13):
        for x in range(1, 15):
            if (x in (1, 14) and y in (1, 12)): continue
            t = 0.95 - 0.3 * (y - 1) / 11
            c = ramp("cream", t)
            if y == 1: c = mix(c, (255, 255, 255), 0.3)
            if y == 12 or x == 14: c = mix(c, ramp("cream", 0.0), 0.35)
            px(ox + x, y, c)
    for x, y in ((5, 13), (6, 13), (5, 14)):  # tail
        px(ox + x, y, ramp("cream", 0.5))
def blob(ox, mat, rows):
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != '.':
                t = {'#': 0.6 - 0.04 * y, 'h': 0.95, 'd': 0.15, 'w': None}[ch]
                c = (255, 248, 236) if ch == 'w' else ramp(mat, t)
                px(ox + 3 + x, 2 + y, c)
heart = ["..........", ".##...##..", "#h##.####.", "#h#######.", "#########.", ".#######..", "..#####...", "...###....", "....#....."]
face_happy = ["..######..", ".########.", "##d####d##", "##########", "#d######d#", "##dddddd##", ".########.", "..######.."]
face_okay = ["..######..", ".########.", "##d####d##", "##########", "##########", "###dddd###", ".########.", "..######.."]
face_angry = ["..######..", ".d######d.", "##dd##dd##", "##d####d##", "##########", "###dddd###", ".#d####d#.", "..######.."]
drop = ["....#.....", "...###....", "..#####...", "..##h##...", ".###h###..", ".#######..", "..#####...", "...###...."]
for i, (mat, rows) in enumerate([("red", heart), ("face", face_happy), ("face", face_okay), ("red", face_angry), ("steel", drop)]):
    bubble(i * 16)
    blob(i * 16, mat, rows)
im.save(sys.argv[1])
im.resize((640, 128), Image.NEAREST).save("out/emotes_big.png")
print("ok")

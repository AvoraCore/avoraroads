# Copyright (c) 2026 AvoraCore. All Rights Reserved.
"""Generates the road, paving and marking textures, 128x128 (models and icons: gen_models.py).

Deterministic: the same script always writes the same bytes, which documents
the origin of each texture (see PROVENANCE.md). Standard library only.

Usage: python tools/gen_textures.py
"""
import functools
import math
import random
import struct
import zlib
from pathlib import Path

OUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/avoraroads/textures/block"


def write_png(path, pixels):
    """pixels: square list of rows of (r, g, b) or (r, g, b, a) tuples."""
    size = len(pixels)
    channels = len(pixels[0][0])
    raw = b"".join(b"\x00" + bytes(c for px in row for c in px) for row in pixels)

    def chunk(tag, data):
        body = tag + data
        return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body) & 0xFFFFFFFF)

    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", size, size, 8, 6 if channels == 4 else 2, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(raw, 9))
    png += chunk(b"IEND", b"")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(png)


def clamp(v):
    return max(0, min(255, int(v)))


def shade(color, d):
    return tuple(clamp(c + d) for c in color)


ROAD = 128  # road and marking textures
UNIT = ROAD // 32  # marking shapes are written on a 32-unit grid


@functools.lru_cache(maxsize=None)
def soft_noise(name, cells):
    """Tileable smooth noise in -1..1 as rows of floats."""
    rng = random.Random(f"{name}/{cells}")
    grid = [[rng.uniform(-1, 1) for _ in range(cells)] for _ in range(cells)]
    axis = []
    for p in range(ROAD):
        f = p * cells / ROAD
        i, s = int(f), f % 1
        axis.append((i, (i + 1) % cells, s * s * (3 - 2 * s)))
    return [[(grid[y0][x0] * (1 - sx) + grid[y0][x1] * sx) * (1 - sy) + (grid[y1][x0] * (1 - sx) + grid[y1][x1] * sx) * sy
             for x0, x1, sx in axis] for y0, y1, sy in axis]


def aggregate(name, base, grain=4, mottle=4, stones=900, tone=16, relief=9):
    """Bound surface: soft patches, fine grain and embedded stones of 1-3 px, lit from the top left."""
    rng = random.Random(name)
    n4, n16, n64 = (soft_noise(name, c) for c in (4, 16, 64))
    lum = [[n4[y][x] * mottle + n16[y][x] * mottle * 0.7 + n64[y][x] * grain + rng.uniform(-grain, grain) * 0.6
            for x in range(ROAD)] for y in range(ROAD)]
    for _ in range(stones):
        cx, cy, d = rng.randrange(ROAD), rng.randrange(ROAD), rng.uniform(-0.45, 1) * tone
        rx, ry = rng.uniform(0.8, 2.3), rng.uniform(0.8, 2.3)
        for oy in range(-3, 4):
            for ox in range(-3, 4):
                q = (ox / rx) ** 2 + (oy / ry) ** 2
                if q <= 1:
                    lum[(cy + oy) % ROAD][(cx + ox) % ROAD] = d - (ox + oy) / (rx + ry) * relief + rng.uniform(-2, 2)
                elif q <= 2.6 and ox + oy > 0:  # shadow on the lower right
                    lum[(cy + oy) % ROAD][(cx + ox) % ROAD] -= relief * 0.7
    return [[shade(base, v) for v in row] for row in lum]


def crack(px, name, length, depth, start=None, angle=None):
    """Thin wandering crack with a lit lower edge; wraps around the borders and may branch."""
    rng = random.Random(name + "crack")
    x, y = start or (rng.randrange(ROAD), rng.randrange(ROAD))
    angle = rng.uniform(0, math.tau) if angle is None else angle
    for i in range(length):
        ix, iy = int(x) % ROAD, int(y) % ROAD
        fade = min(1, (length - i) / 25)
        px[iy][ix] = shade(px[iy][ix], -depth * fade)
        if rng.random() < 0.45:
            px[iy][(ix + 1) % ROAD] = shade(px[iy][(ix + 1) % ROAD], -depth * 0.6 * fade)
        px[(iy + 1) % ROAD][ix] = shade(px[(iy + 1) % ROAD][ix], 9 * fade)
        if length > 60 and i % 45 == 30:
            crack(px, f"{name}{i}", 38, depth * 0.8, (x, y), angle + rng.choice((-1, 1)))
        angle += rng.uniform(-0.45, 0.45)
        x, y = x + math.cos(angle), y + math.sin(angle)
    return px


def worn_asphalt(name):
    px = aggregate(name, (94, 93, 90), 5, 7, 1500, 24, 12)
    return crack(crack(px, name, 150, 42), name + "b", 80, 34)


def patched_asphalt(name):
    """Older asphalt with a newer repair, sealed with an uneven tar seam."""
    px = aggregate(name, (72, 72, 73), 5, 5, 1300, 20, 10)
    new = aggregate(name + "new", (48, 48, 50), 3, 3, 700, 11, 6)
    wobble, n = soft_noise(name + "seam", 16), soft_noise(name, 64)
    for y in range(ROAD):
        for x in range(ROAD):
            inside = min(x - 20, 107 - x, y - 24, 99 - y) + wobble[y][x] * 1.6
            if inside > 2.5:
                px[y][x] = new[y][x]
            elif inside > -2.5:
                px[y][x] = shade((27, 27, 29), n[y][x] * 4 + (9 if -0.8 < inside + (x + y) % 2 * 0.4 < 0.4 else 0))
    return px


def stones(name, base, joint, grid, spread, gap, jitter=0.2):
    """Irregular stones: tileable Voronoi cells, one jittered point per grid cell, domed shading."""
    rng = random.Random(name)
    step = ROAD / grid
    cells = {}
    for gy in range(grid):
        for gx in range(grid):
            cells[gx, gy] = ((gx + 0.25 + gy % 2 * 0.5 + rng.uniform(-jitter, jitter)) * step,
                             (gy + 0.5 + rng.uniform(-jitter, jitter)) * step, rng.uniform(-spread, spread))
    n8, n64 = soft_noise(name, 8), soft_noise(name, 64)
    px = []
    for y in range(ROAD):
        row = []
        for x in range(ROAD):
            wx, wy = x + n64[y][x] * 0.8, y + n64[x][y] * 0.8  # slightly rough outlines
            gx, gy = int(x / step), int(y / step)
            near = []
            for j in range(gy - 2, gy + 3):
                for i in range(gx - 2, gx + 3):
                    cx, cy, tone = cells[i % grid, j % grid]
                    dx, dy = wx - cx - (i // grid) * ROAD, wy - cy - (j // grid) * ROAD
                    near.append((dx * dx + dy * dy, dx, dy, tone))
            near.sort()
            (q0, dx, dy, tone), q1 = near[0], near[1][0]
            edge = (math.sqrt(q1) - math.sqrt(q0)) / step  # 0 on the border
            if edge < gap:
                row.append(shade(joint, n64[y][x] * 7 + rng.uniform(-4, 4) - 8 * (1 - edge / gap)))
            else:
                rim = max(0, 1 - (edge - gap) / 0.3)
                light = -(dx + dy) / step * 26 * (0.35 + rim)
                row.append(shade(base, tone + light - rim * 8 + n8[y][x] * 5 + n64[y][x] * 5 + rng.uniform(-4, 4)))
        px.append(row)
    return px


def bricks(name, base, joint, brick_at, spread, bevel=12, gap=1.6, corner=3.0, grain=4):
    """Paving stones. brick_at(x, y) -> (id, px from left, px from top, px to right, px to bottom)."""
    rng = random.Random(name)
    n4, n16, n64 = (soft_noise(name, c) for c in (4, 16, 64))
    tones = {}
    px = []
    for y in range(ROAD):
        row = []
        for x in range(ROAD):
            key, left, top, right, bottom = brick_at(x, y)
            if key not in tones:
                tones[key] = random.Random(f"{name}{key}").uniform(-spread, spread)
            h, v = min(left, right) + 0.5, min(top, bottom) + 0.5
            inner = gap + corner
            depth = min(h, v) if h > inner or v > inner else inner - math.hypot(inner - h, inner - v)
            depth += n64[y][x] * 0.5
            if depth < gap:
                row.append(shade(joint, n64[y][x] * 6 + rng.uniform(-4, 4) - 6 * (1 - max(0, depth) / gap)))
                continue
            slope = max(0, 1 - (depth - gap) / 3.2)
            side = (1 if left < right else -1) if h < v else (1 if top < bottom else -1)
            speck = -16 if rng.random() < 0.012 else 0
            row.append(shade(base, tones[key] + side * slope * bevel + n4[y][x] * 3 + n16[y][x] * 4
                             + n64[y][x] * grain + rng.uniform(-grain, grain) * 0.6 + speck))
        px.append(row)
    return px


def running(w, h, offset):
    def at(x, y):
        r = y // h
        sx = (x + r % 2 * offset) % ROAD
        return (sx // w, r), sx % w, y % h, w - 1 - sx % w, h - 1 - y % h
    return at


def herringbone(x, y):
    """64x32 stones; the pattern repeats every 128 pixels."""
    i, j, u, v = x // 32, y // 32, x % 32, y % 32
    k = (i - j) % 4
    if k < 2:  # lying stone, k = its left or right half
        return ("h", (i - k) % 4, j), k * 32 + u, v, 63 - k * 32 - u, 31 - v
    k = 3 - k  # standing stone, k = its upper or lower half
    return ("v", i, (j - k) % 4), u, k * 32 + v, 31 - u, 63 - k * 32 - v


def basket(x, y):
    """Pairs of 64x32 stones, turned from field to field."""
    i, j, u, v = x // 64, y // 64, x % 64, y % 64
    if (i + j) % 2:
        return (i, j, u // 32), u % 32, v, 31 - u % 32, 63 - v
    return (i, j, v // 32), u, v % 32, 63 - u, 31 - v % 32


def rough_concrete(name):
    """Cast concrete with air holes."""
    px = aggregate(name, (144, 142, 136), 5, 8, 260, 10, 5)
    rng = random.Random(name + "pits")
    for _ in range(70):
        cx, cy, radius = rng.randrange(ROAD), rng.randrange(ROAD), rng.uniform(0.6, 2.4)
        for oy in range(-3, 4):
            for ox in range(-3, 4):
                d = math.hypot(ox, oy)
                x, y = (cx + ox) % ROAD, (cy + oy) % ROAD
                if d <= radius:
                    px[y][x] = shade(px[y][x], -40 + (ox + oy) * 6)
                elif d <= radius + 1 and ox + oy > 0:
                    px[y][x] = shade(px[y][x], 12)
    return px


TEXTURES = {
    "asphalt": lambda n: aggregate(n, (57, 57, 59), 4, 4, 1300, 19, 9),
    "worn_asphalt": worn_asphalt,
    "dark_asphalt": lambda n: aggregate(n, (36, 36, 39), 3, 3, 900, 12, 6),
    "red_asphalt": lambda n: aggregate(n, (122, 55, 47), 5, 5, 1300, 19, 11),
    "patched_asphalt": patched_asphalt,
    "concrete_slab": lambda n: bricks(n, (167, 166, 161), (108, 107, 103), running(128, 128, 0), 0, 11, 1.6, 2),
    "rough_concrete": rough_concrete,
    "cobble_paving": lambda n: stones(n, (128, 124, 118), (66, 63, 58), 4, 17, 0.13),
    "clinker_paving": lambda n: bricks(n, (146, 73, 53), (92, 82, 74), herringbone, 15, 14, 1.8, 3, 7),
    "interlock_paving": lambda n: bricks(n, (129, 127, 122), (80, 78, 74), basket, 9, 13, 1.6, 4, 7),
    "chippings": lambda n: stones(n, (120, 116, 110), (62, 59, 55), 14, 30, 0.12, 0.42),
    "resin_surface": lambda n: aggregate(n, (160, 128, 83), 7, 5, 4200, 34, 18),
    "sidewalk_slabs": lambda n: bricks(n, (178, 176, 170), (122, 120, 114), running(64, 64, 0), 6, 11, 1.4, 2),
    "sidewalk_paving": lambda n: bricks(n, (161, 147, 137), (104, 96, 90), running(32, 32, 16), 9, 12, 1.4, 3, 5),
    "curb_stone": lambda n: aggregate(n, (190, 188, 183), 4, 3, 1700, 15, 4),
}


# Markings: shape(x, y) -> painted?  Coordinates run 0..32 across the block, y = 0 is the "forward" (north) edge before rotation.
def line(x, at=14, width=4):
    return at <= x < at + width


def dash(y):
    return 4 <= y % 16 < 12


def stroke(x, y, points, width=4.0):
    """Within width/2 of the line through the points."""
    for (x1, y1), (x2, y2) in zip(points, points[1:]):
        dx, dy = x2 - x1, y2 - y1
        k = max(0, min(1, ((x - x1) * dx + (y - y1) * dy) / ((dx * dx + dy * dy) or 1)))
        if math.hypot(x - x1 - k * dx, y - y1 - k * dy) <= width / 2:
            return True
    return False


def ring(x, y, cx, cy, radius, width=2.4):
    return abs(math.hypot(x - cx, y - cy) - radius) <= width / 2


def disc(x, y, cx, cy, radius):
    return math.hypot(x - cx, y - cy) <= radius


def head(x, y, tip, direction, length=9, half=7.5):
    """Triangular arrow head."""
    along = (tip[0] - x) * direction[0] + (tip[1] - y) * direction[1]
    across = abs((x - tip[0]) * direction[1] - (y - tip[1]) * direction[0])
    return 0 <= along <= length and across <= half * along / length


C = 16
UP, LEFT, RIGHT, DOWN = (0, -1), (-1, 0), (1, 0), (0, 1)


def mirror(shape):
    return lambda x, y: shape(32 - x, y)


def arrow_straight(x, y):
    return head(x, y, (C, 1), UP, 11) or (line(x) and 11 <= y <= 30)


def arrow_left(x, y):
    return head(x, y, (3, 12), LEFT) or (11 <= x < 22 and line(y, 10)) or (line(x, 18) and 10 <= y <= 30)


def arrow_straight_left(x, y):
    return (head(x, y, (20, 1), UP, 9, 6.5) or (line(x, 18) and 9 <= y <= 30)
            or head(x, y, (3, 21), LEFT, 8, 6.5) or (10 <= x < 20 and line(y, 19)))


def arrow_left_right(x, y):
    return (head(x, y, (1, 12), LEFT, 8, 6.5) or head(x, y, (31, 12), RIGHT, 8, 6.5)
            or (8 <= x < 24 and line(y, 10)) or (line(x) and 12 <= y <= 30))


def arrow_u_turn(x, y):
    return ((ring(x, y, C, 11, 7, 4) and y <= 11) or (line(x, 21) and 11 <= y <= 30)
            or (line(x, 7) and 11 <= y <= 18) or head(x, y, (9, 27), DOWN, 9, 6.5))


def arrow_merge_left(x, y):
    d = math.sqrt(0.5)
    return stroke(x, y, [(21, 30), (21, 19), (12, 10)]) or head(x, y, (5, 3), (-d, -d), 10, 7)


def bicycle(x, y):
    return (ring(x, y, 7, 21, 5.6) or ring(x, y, 24, 21, 5.6)
            or stroke(x, y, [(7, 21), (12, 13), (21, 13), (15, 21), (7, 21)], 2.4)
            or stroke(x, y, [(15, 21), (11, 10)], 2.4) or stroke(x, y, [(8.5, 10), (13.5, 10)], 2.4)
            or stroke(x, y, [(24, 21), (20, 9), (25, 9)], 2.4))


def disabled(x, y):
    wheel = ring(x, y, 14, 21, 7.5, 3) and not (x > 14 and y < 19)
    return disc(x, y, 13, 4, 2.8) or wheel or stroke(x, y, [(13, 8), (14, 18), (21, 18), (24, 27)], 3) or stroke(x, y, [(13.5, 12), (20, 12)], 2.6)


def pedestrian(x, y):
    return (disc(x, y, 16, 4, 2.8) or stroke(x, y, [(16, 9), (15.5, 18)], 5) or stroke(x, y, [(15.5, 18), (20, 23), (21, 30)], 3)
            or stroke(x, y, [(15.5, 18), (13, 24), (9, 30)], 3) or stroke(x, y, [(16, 10), (10, 13), (9, 18)], 2.6)
            or stroke(x, y, [(16, 10), (21, 14), (24, 14)], 2.6))


def bow(cx, cy, rx, ry, start, end):
    """Elliptic arc as points; degrees, 0 = right, 90 = down."""
    return [(cx + rx * math.cos(math.radians(start + (end - start) * i / 10)),
             cy + ry * math.sin(math.radians(start + (end - start) * i / 10))) for i in range(11)]


# Lettering as pen strokes in a box from (0, 0) to (1, 1).
OVAL = bow(.5, .25, .5, .25, 180, 360) + bow(.5, .75, .5, .25, 0, 180) + [(0, .25)]
GLYPHS = {
    "A": [[(0, 1), (.5, 0), (1, 1)], [(.18, .66), (.82, .66)]],
    "B": [[(0, .47), (0, 0), (.45, 0)] + bow(.45, .235, .45, .235, 270, 450) + [(0, .47), (0, 1), (.5, 1)]
          + bow(.5, .735, .5, .265, 90, -90) + [(0, .47)]],
    "C": [bow(.5, .25, .5, .25, 335, 180) + bow(.5, .75, .5, .25, 180, 25)],
    "D": [[(0, 0), (.4, 0)] + bow(.4, .3, .6, .3, 270, 360) + bow(.4, .7, .6, .3, 0, 90) + [(0, 1), (0, 0)]],
    "E": [[(1, 0), (0, 0), (0, 1), (1, 1)], [(0, .48), (.8, .48)]],
    "F": [[(1, 0), (0, 0), (0, 1)], [(0, .48), (.8, .48)]],
    "G": [bow(.5, .25, .5, .25, 335, 180) + bow(.5, .75, .5, .25, 180, 0) + [(1, .55), (.6, .55)]],
    "H": [[(0, 0), (0, 1)], [(1, 0), (1, 1)], [(0, .48), (1, .48)]],
    "I": [[(.5, 0), (.5, 1)]],
    "J": [[(1, 0), (1, .75)] + bow(.5, .75, .5, .25, 0, 170)],
    "K": [[(0, 0), (0, 1)], [(1, 0), (0, .6)], [(.35, .42), (1, 1)]],
    "L": [[(0, 0), (0, 1), (1, 1)]],
    "M": [[(0, 1), (0, 0), (.5, .55), (1, 0), (1, 1)]],
    "N": [[(0, 1), (0, 0), (1, 1), (1, 0)]],
    "O": [OVAL],
    "P": [[(0, 1), (0, 0), (.5, 0)] + bow(.5, .27, .5, .27, 270, 450) + [(0, .54)]],
    "Q": [OVAL, [(.6, .76), (1, 1)]],
    "R": [[(0, 1), (0, 0), (.5, 0)] + bow(.5, .27, .5, .27, 270, 450) + [(0, .54)], [(.5, .54), (1, 1)]],
    "S": [bow(.5, .25, .5, .25, 340, 180) + bow(.5, .25, .5, .25, 180, 90) + bow(.5, .75, .5, .25, 270, 360) + bow(.5, .75, .5, .25, 0, 160)],
    "T": [[(0, 0), (1, 0)], [(.5, 0), (.5, 1)]],
    "U": [[(0, 0), (0, .75)] + bow(.5, .75, .5, .25, 180, 0) + [(1, 0)]],
    "V": [[(0, 0), (.5, 1), (1, 0)]],
    "W": [[(0, 0), (.25, 1), (.5, .35), (.75, 1), (1, 0)]],
    "X": [[(0, 0), (1, 1)], [(1, 0), (0, 1)]],
    "Y": [[(0, 0), (.5, .5), (1, 0)], [(.5, .5), (.5, 1)]],
    "Z": [[(0, 0), (1, 0), (0, 1), (1, 1)]],
    "0": [OVAL],
    "1": [[(.1, .2), (.6, 0), (.6, 1)]],
    "2": [bow(.5, .25, .5, .25, 190, 380) + [(0, 1), (1, 1)]],
    "3": [bow(.5, .24, .5, .24, 200, 450) + bow(.5, .74, .5, .26, 270, 520)],
    "4": [[(.75, 1), (.75, 0), (0, .68), (1, .68)]],
    "5": [[(.95, 0), (.1, 0), (.05, .45)] + bow(.45, .68, .55, .32, 240, 520)],
    "6": [bow(.5, .7, .5, .3, 0, 360), [(.8, 0), (.03, .62)]],
    "7": [[(0, 0), (1, 0), (.35, 1)]],
    "8": [bow(.5, .23, .44, .23, 0, 360), bow(.5, .73, .5, .27, 0, 360)],
    "9": [bow(.5, .3, .5, .3, 0, 360), [(.97, .38), (.2, 1)]],
    "?": [bow(.5, .25, .5, .25, 190, 400) + [(.5, .58), (.5, .68)], [(.5, 1), (.5, 1)]],
    "!": [[(.5, 0), (.5, .68)], [(.5, 1), (.5, 1)]],
    "#": [[(.35, 0), (.2, 1)], [(.8, 0), (.65, 1)], [(0, .33), (1, .33)], [(0, .67), (1, .67)]],
    "/": [[(0, 1), (1, 0)]],
    "'": [[(.5, 0), (.5, .2)]],
}
NARROW = {"I": 0.05, "!": 0.05, "'": 0.05, "1": 0.55, "W": 1.8, "M": 1.3}


def text(word):
    """Lettering stretched lengthwise, as on real roads."""
    pen = {1: 3.8, 2: 3.4, 3: 2.7, 4: 2.1, 5: 1.6}[len(word)]
    wide = [NARROW.get(c, 1) for c in word]
    total = min(30, 20 * len(word))
    gap = pen + {1: 0, 2: 3, 3: 2, 4: 1.5, 5: 1.2}[len(word)]
    unit = (total - pen - gap * (len(word) - 1)) / sum(wide)
    letters, left = [], 16 - (total - pen) / 2
    for c, w in zip(word, wide):
        letters.append((left - pen, left + w * unit + pen, [[(left + px * w * unit, 2 + pen / 2 + py * (28 - pen)) for px, py in pts] for pts in GLYPHS[c]]))
        left += w * unit + gap
    return lambda x, y: any(x0 <= x <= x1 and any(stroke(x, y, pts, pen) for pts in paths) for x0, x1, paths in letters)


def band(v, *spans):
    return any(lo <= v < hi for lo, hi in spans)


def turn(*spans):
    """The same line turning from north to east."""
    return lambda x, y: band(min(x, 32 - y), *spans)


def rim(*spans):
    """The same edge line along west and north."""
    return lambda x, y: band(min(x, y), *spans)


THICK, DOUBLE, DOUBLE_THIN, DOUBLE_THICK = (11, 21), ((10, 14), (18, 22)), ((12, 14), (18, 20)), ((7, 14), (18, 25))


def curve_dashed(x, y):
    return ring(x, y, 32, 0, 16, 4) and band(math.degrees(math.atan2(y, 32 - x)) % 45, (11, 34))


def shift_left(x, y):
    """Smooth lane shift from the middle (south) to the edge line position (north)."""
    return abs(x - (10 - 6 * math.cos(math.pi * y / 32))) <= 2.1


def hatch(x, y, width=6):
    return (x + y) % 16 < width


def hatch_edge(width):
    return lambda x, y: line(x, 2) or (x >= 8 and hatch(x, -y, width))


def hatch_strip(width):
    return lambda x, y: line(x, 8, 3) or (13 <= x < 23 and (y - x * 0.5) % 16 < width)


def hatch_wedge(x, y):
    return abs(x - y) <= 2.8 or (x > y + 6 and hatch(x, -y))


def chevrons(width, half=99):
    return lambda x, y: abs(x - C) < half and (y - abs(x - C)) % 16 < width


def give_way_end(x, y):
    return (20 <= y < 26 and band(x % 16, (2, 14))) or (8 <= y < 14 and x < 14 and band(x % 16, (2, 14))) or (14 <= x < 17 and 8 <= y < 26)


def zebra_studs(x, y):
    return (x % 16 < 8 and 5 <= y < 27) or (band(x % 16, (0, 2), (6, 8)) and band(y, (0.5, 2.5), (29.5, 31.5)))


def box_cell(x, y):
    return rim((0, 3))(x, y) or max(x, y) >= 29 or abs(x - y) <= 2 or abs(x + y - 32) <= 2


def lattice(x, y):
    return (x + y) % 16 < 3 or (x - y) % 16 < 3


def arrow_all(x, y):
    return (head(x, y, (C, 1), UP, 8, 6) or (line(x) and 8 <= y <= 31) or head(x, y, (2, 15), LEFT, 7, 5.5)
            or (8 <= x < 16 and 13.2 <= y < 16.8) or head(x, y, (30, 23), RIGHT, 7, 5.5) or (16 <= x < 24 and 21.2 <= y < 24.8))


def arrow_curved_left(x, y):
    return stroke(x, y, bow(8, 30, 14, 21, 0, -75)) or head(x, y, (3, 8), (-0.97, -0.24), 10, 7)


def arrow_fork_right(x, y):
    d = math.sqrt(0.5)
    return (head(x, y, (9, 1), UP, 9, 6) or stroke(x, y, [(9, 9), (9, 30)]) or stroke(x, y, [(9, 26), (23, 12)])
            or head(x, y, (30, 5), (d, -d), 10, 6.5))


def yield_triangle(x, y):
    return stroke(x, y, [(5, 4), (27, 4), (16, 29), (5, 4)], 3) or (2 < y < 7 and 5 <= x <= 27)


def spearhead(width, inner=0):
    def shape(x, y):
        return (stroke(x, y, [(4, 2), (16, 30), (28, 2)], width)
                or (inner and abs(x - C) < 10 - y * 0.36 and inner <= 14 - y + 14 - abs(x - C) * 0.8 - 8 < inner + width + 2))
    return shape


MARKINGS = {
    "center_line": lambda x, y: line(x),
    "dashed_line": lambda x, y: line(x) and dash(y),
    "dashed_long": lambda x, y: line(x) and 6 <= y < 26,
    "double_line": lambda x, y: line(x, 10) or line(x, 18),
    "double_dashed": lambda x, y: (line(x, 10) or line(x, 18)) and dash(y),
    "solid_dashed": lambda x, y: line(x, 10) or (line(x, 18) and dash(y)),
    "thick_line": lambda x, y: line(x, 11, 10),
    "edge_line": lambda x, y: line(x, 2),
    "edge_dashed": lambda x, y: line(x, 2) and dash(y),
    "edge_both": lambda x, y: line(x, 2) or line(x, 26),
    "line_end": lambda x, y: line(x) and y >= 14,
    "curve": lambda x, y: ring(x, y, 32, 0, 16, 4),
    "corner": lambda x, y: (line(x) and y < 18) or (line(y) and x >= 14),
    "t_junction": lambda x, y: line(y) or (line(x) and y >= 14),
    "crossing": lambda x, y: line(x) or line(y),
    "edge_corner_outer": lambda x, y: (line(x, 2) and y >= 2) or (line(y, 2) and x >= 2),
    "edge_corner_inner": lambda x, y: (line(x, 2) and y < 6) or (line(y, 2) and x < 6),
    "diagonal_line": lambda x, y: abs(x - y) <= 2,
    "stop_line": lambda x, y: 10 <= y < 22,
    "wait_line": lambda x, y: 10 <= y < 22 and 3 <= x % 16 < 13,
    "give_way": lambda x, y: 6 <= y < 26 and abs(x % 16 - 8) <= 7.5 * (26 - y) / 20,
    "zebra": lambda x, y: (x // 8) % 2 == 0,
    "crosswalk": lambda x, y: line(y, 2) or line(y, 26),
    "parking_bay": lambda x, y: x < 2 or x >= 30 or y < 4,
    "diagonal_hatch": lambda x, y: (x + y) % 16 < 6,
    "box_junction": lambda x, y: (x + y) % 16 < 3 or (x - y) % 16 < 3,
    "chevron": lambda x, y: (y - abs(x - C)) % 16 < 7,
    "checker": lambda x, y: (x // 8 + y // 8) % 2 == 0,
    "half": lambda x, y: x < 16,
    "full": lambda x, y: True,
    "arrow_straight": arrow_straight,
    "arrow_left": arrow_left,
    "arrow_right": mirror(arrow_left),
    "arrow_straight_left": arrow_straight_left,
    "arrow_straight_right": mirror(arrow_straight_left),
    "arrow_left_right": arrow_left_right,
    "arrow_u_turn": arrow_u_turn,
    "arrow_merge_left": arrow_merge_left,
    "arrow_merge_right": mirror(arrow_merge_left),
    "symbol_bicycle": bicycle,
    "symbol_disabled": disabled,
    "symbol_pedestrian": pedestrian,
    "line_thin": lambda x, y: line(x, 15, 2),
    "thin_dashed": lambda x, y: line(x, 15, 2) and dash(y),
    "thin_corner": turn((15, 17)),
    "double_corner": turn(*DOUBLE),
    "double_thin": lambda x, y: band(x, *DOUBLE_THIN),
    "double_thin_corner": turn(*DOUBLE_THIN),
    "double_thick": lambda x, y: band(x, *DOUBLE_THICK),
    "double_thick_corner": turn(*DOUBLE_THICK),
    "double_merge": lambda x, y: stroke(x, y, [(12, -4), (16, 36)]) or stroke(x, y, [(20, -4), (16, 36)]),
    "solid_dashed_thin": lambda x, y: line(x, 12, 2) or (line(x, 18, 2) and dash(y)),
    "thick_corner": turn(THICK),
    "thick_dashed": lambda x, y: band(x, THICK) and dash(y),
    "line_ticks": lambda x, y: 9 <= x < 23 and 6 <= y % 16 < 10,
    "border_thin": lambda x, y: x < 2,
    "border_thin_corner": rim((0, 2)),
    "border_thick": lambda x, y: x < 6,
    "border_thick_corner": rim((0, 6)),
    "border_double": lambda x, y: band(x, (0, 2), (4, 6)),
    "border_double_corner": rim((0, 2), (4, 6)),
    "zigzag_left": lambda x, y: stroke(x, y, [(24, 34), (8, -2)]),
    "zigzag_right": lambda x, y: stroke(x, y, [(8, 34), (24, -2)]),
    "line_shift_left": shift_left,
    "line_shift_right": mirror(shift_left),
    "line_fork_left": lambda x, y: line(x) or shift_left(x, y),
    "line_fork_right": lambda x, y: line(x) or shift_left(32 - x, y),
    "curve_dashed": curve_dashed,
    "edge_curve": lambda x, y: ring(x, y, 32, 32, 28, 4),
    "give_way_single": lambda x, y: 20 <= y < 26 and band(x % 16, (2, 14)),
    "give_way_double": lambda x, y: band(y, (8, 14), (20, 26)) and band(x % 16, (2, 14)),
    "give_way_end_left": give_way_end,
    "give_way_end_right": mirror(give_way_end),
    "zebra_studs": zebra_studs,
    "box_cell": box_cell,
    "box_edge": lambda x, y: x < 3 or lattice(x, y),
    "box_corner": lambda x, y: x < 3 or y < 3 or lattice(x, y),
    "hatch_right": lambda x, y: hatch(x, -y),
    "hatch_thin": lambda x, y: hatch(x, y, 3),
    "hatch_right_thin": lambda x, y: hatch(x, -y, 3),
    "hatch_edge_left": hatch_edge(6),
    "hatch_edge_right": mirror(hatch_edge(6)),
    "hatch_edge_left_thin": hatch_edge(3),
    "hatch_edge_right_thin": mirror(hatch_edge(3)),
    "hatch_lane": lambda x, y: line(x, 2) or line(x, 26) or (8 <= x < 24 and hatch(x, -y, 4)),
    "hatch_strip_left": hatch_strip(9),
    "hatch_strip_right": mirror(hatch_strip(9)),
    "hatch_strip_left_thin": hatch_strip(5),
    "hatch_strip_right_thin": mirror(hatch_strip(5)),
    "hatch_wedge_left": hatch_wedge,
    "hatch_wedge_right": mirror(hatch_wedge),
    "chevron_thin": chevrons(4),
    "chevron_strip": chevrons(9, 9),
    "chevron_strip_thin": chevrons(5, 9),
    "arrow_all": arrow_all,
    "arrow_curved_left": arrow_curved_left,
    "arrow_curved_right": mirror(arrow_curved_left),
    "arrow_fork_left": mirror(arrow_fork_right),
    "arrow_fork_right": arrow_fork_right,
    "arrow_tip": lambda x, y: stroke(x, y, [(6, 21), (16, 11), (26, 21)]),
    "yield_triangle": yield_triangle,
    "spearhead": spearhead(5),
    "spearhead_thin": spearhead(2.5),
    "spearhead_filled": spearhead(4, 6),
    "spearhead_filled_thin": spearhead(2.5, 6),
}


# --- more line weights: every family thin, normal, thick and double
def spans(*at):
    """Upright lines at the given places."""
    return lambda x, y: band(x, *at)


def dashes(shape):
    return lambda x, y: dash(y) and shape(x, y)


def upper(shape):
    """Only the half towards north."""
    return lambda x, y: y < 16 and shape(x, y)


def end(shape):
    return lambda x, y: y >= 14 and shape(x, y)


def tee(half):
    """A line across with a branch to south."""
    return lambda x, y: abs(y - 16) < half or (abs(x - 16) < half and y >= 16)


def cross(half):
    return lambda x, y: abs(y - 16) < half or abs(x - 16) < half


def hollow(outer, inner):
    """Two parallel lines: the outline without its core."""
    return lambda x, y: outer(x, y) and not inner(x, y)


def slant(width, at=0):
    return lambda x, y: abs(x - y - at) <= width / 2 * math.sqrt(2)


def funnel(x, y):
    """Thin in the north, thick in the south, with a slanted change."""
    return abs(x - 16) < 1 + 4 * max(0, min(1, (y - 10) / 12))


def filter_lane(half):
    """The middle line goes on while a thick line leaves it towards the left edge."""
    def shape(x, y):
        bend = 16 - 12 * (1 + math.cos(math.pi * max(0, min(1, y / 26)))) / 2
        return abs(x - 16) < half or abs(x - bend) < 3.5
    return shape


def fork(x, y):
    return any(abs(x - 16 - side * 6 * (1 + math.cos(math.pi * y / 32))) <= 2 for side in (-1, 1))


def fork_chevron(width):
    def shape(x, y):
        inside = 6 * (1 + math.cos(math.pi * y / 32)) - 3.5
        return fork(x, y) or (abs(x - 16) < inside and (y - abs(x - 16)) % 10 < width)
    return shape


def edge_branch(x, y):
    return line(x, 2) or (abs(y - 16) < 2 and 2 <= x < 18)


SINGLE, THIN = spans((14, 18)), spans((15, 17))
MARKINGS.update({
    "line_half": upper(SINGLE),
    "thin_half": upper(THIN),
    "thick_half": upper(spans(THICK)),
    "double_half": upper(spans(*DOUBLE)),
    "double_thin_dashed": dashes(spans(*DOUBLE_THIN)),
    "double_thick_dashed": dashes(spans(*DOUBLE_THICK)),
    "solid_dashed_thick": lambda x, y: band(x, DOUBLE_THICK[0]) or (dash(y) and band(x, DOUBLE_THICK[1])),
    "dashed_solid": lambda x, y: band(x, DOUBLE[1]) or (dash(y) and band(x, DOUBLE[0])),
    "dashed_solid_thin": lambda x, y: band(x, DOUBLE_THIN[1]) or (dash(y) and band(x, DOUBLE_THIN[0])),
    "border_thin_dashed": dashes(spans((0, 2))),
    "border_thick_dashed": dashes(spans((0, 6))),
    "line_blocks": lambda x, y: band(x, THICK) and y % 8 < 4,
    "triple_line": spans((6, 10), (14, 18), (22, 26)),
    "border_both_thick": spans((0, 6), (26, 32)),
    "thin_t_junction": tee(1),
    "thin_crossing": cross(1),
    "thick_t_junction": tee(5),
    "thick_crossing": cross(5),
    "double_t_junction": hollow(tee(6), tee(2)),
    "double_crossing": hollow(cross(6), cross(2)),
    "thin_curve": lambda x, y: ring(x, y, 32, 0, 16, 2),
    "thick_curve": lambda x, y: ring(x, y, 32, 0, 16, 10),
    "double_curve": lambda x, y: ring(x, y, 32, 0, 12, 4) or ring(x, y, 32, 0, 20, 4),
    "thin_end": end(THIN),
    "thick_end": end(spans(THICK)),
    "double_end": end(spans(*DOUBLE)),
    "thin_to_thick": funnel,
    "filter_left": filter_lane(1),
    "filter_right": mirror(filter_lane(1)),
    "filter_thick_left": filter_lane(3.5),
    "filter_thick_right": mirror(filter_lane(3.5)),
    "fork_both": fork,
    "fork_chevron": fork_chevron(5),
    "fork_chevron_thin": fork_chevron(2.5),
    "diagonal_thin": slant(2),
    "diagonal_thick": slant(8),
    "diagonal_dashed": lambda x, y: dash(y) and slant(3)(x, y),
    "diagonal_double": lambda x, y: slant(3, -6)(x, y) or slant(3, 6)(x, y),
    "edge_branch_left": edge_branch,
    "edge_branch_right": mirror(edge_branch),
})
WORDS = "SLOW STOP BIKE BUS TAXI LANE KEEP CLEAR TURN LEFT RIGHT ONLY NO ENTRY TOWN CITY C'TRE 30 50 70 100".split()
SIGNS = {"?": "question", "!": "exclamation", "#": "hash", "/": "slash"}
MARKINGS.update({f"text_{SIGNS.get(w, w.lower().replace(chr(39), ''))}": text(w)
                 for w in WORDS + list("ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789?!#/")})

PAINT = (236, 236, 232)  # the game tints it, see Marking.Color
MARKING_OUT = OUT / "marking"


def marking_mask(shape):
    """Painted pixels: slightly uneven outline and a few worn spots."""
    n16, n64 = soft_noise("paint", 16), soft_noise("paint", 64)
    rows = []
    for y in range(ROAD):
        row = []
        for x in range(ROAD):
            rough = n64[y][x] * 0.14
            worn = n16[y][x] > 0.45 and n64[y][x] > 0.62
            row.append(not worn and shape((x + 0.5) / UNIT + rough, (y + 0.5) / UNIT + rough))
        rows.append(row)
    return rows


def marking(mask, color):
    n8, n64 = soft_noise("paint", 8), soft_noise("paint", 64)
    return [[(*shade(color, n8[y][x] * 6 + n64[y][x] * 7), 255) if mask[y][x] else (0, 0, 0, 0)
             for x in range(ROAD)] for y in range(ROAD)]


# --- connecting lines: which arms (north, east, south, west) each piece has
PIECES = {"": (1, 1, 1, 1), "_straight": (1, 0, 1, 0), "_corner": (1, 1, 0, 0), "_tee": (0, 1, 1, 1)}


def arms(piece, half):
    """Lines of the given half width from the middle to the edges the piece connects."""
    n, e, s, w = piece

    def at(x, y):
        u, v = x - 16, y - 16
        return (abs(u) < half and (abs(v) < half or (n if v < 0 else s))) or (abs(v) < half and abs(u) >= half and (w if u < 0 else e))
    return at


def connecting(piece):
    single, wide, narrow = arms(piece, 2), arms(piece, 6), arms(piece, 2)

    def dashed(shape):
        def at(x, y):
            far = max(abs(x - 16), abs(y - 16))
            return shape(x, y) and (far < 5 or far >= 12)
        return at
    thin, thick, double = arms(piece, 1), arms(piece, 5), hollow(wide, narrow)
    return {"line": single, "thin": thin, "thick": thick, "dashed": dashed(single), "double": double,
            "thin_dashed": dashed(thin), "thick_dashed": dashed(thick), "double_dashed": dashed(double),
            "double_thin": hollow(arms(piece, 4), narrow)}


for _suffix, _piece in PIECES.items():
    for _style, _shape in connecting(_piece).items():
        MARKINGS[f"connecting_{_style}{_suffix}"] = _shape


def main():
    for name, make in TEXTURES.items():
        write_png(OUT / f"{name}.png", make(name))
    for pattern, shape in MARKINGS.items():
        mask = marking_mask(shape)
        write_png(MARKING_OUT / f"{pattern}_white.png", marking(mask, PAINT))
    print(f"wrote {len(TEXTURES)} surface and {len(MARKINGS)} marking textures")


if __name__ == "__main__":
    main()

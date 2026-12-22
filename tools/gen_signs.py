# Copyright (c) 2026 AvoraCore. All Rights Reserved.
"""German road signs: textures, models, the RoadSign enum and the test stand function.

The CATALOG at the end is the single source; numbers and titles follow the German sign catalogue (VzKat).
All shapes are own rules, simplified to read well at block size. Deterministic, standard library only.

Usage: python tools/gen_signs.py
"""
import json
import math
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

from gen_models import MODELS, back_of, paint, sign as panel
from gen_textures import GLYPHS, OUT, bicycle, bow, disabled, pedestrian, shade, stroke, write_png

ROOT = Path(__file__).resolve().parent.parent
WHITE, RED, BLACK, YELLOW = (238, 238, 234), (190, 24, 30), (22, 22, 24), (246, 196, 0)
BLUE, GREEN, BROWN, GREY, ORANGE = (0, 80, 158), (0, 122, 70), (112, 60, 32), (150, 152, 152), (236, 110, 20)


# --- predicates; symbols live on a 32 x 32 grid, signs on 16 x 16
def P(*pts):
    """Filled polygon (even-odd)."""
    edges = list(zip(pts, pts[1:] + pts[:1]))

    def inside(x, y):
        hit = False
        for (x1, y1), (x2, y2) in edges:
            if (y1 > y) != (y2 > y) and x < (x2 - x1) * (y - y1) / (y2 - y1) + x1:
                hit = not hit
        return hit
    return inside


def D(cx, cy, r, ry=None):
    return lambda x, y: ((x - cx) / r) ** 2 + ((y - cy) / (ry or r)) ** 2 <= 1


def L(w, *pts):
    return lambda x, y: stroke(x, y, pts, w)


def R(x0, y0, x1, y1):
    return lambda x, y: x0 <= x < x1 and y0 <= y < y1


def U(*ps):
    return lambda x, y: any(p(x, y) for p in ps)


def M(a, *cut):
    return lambda x, y: a(x, y) and not any(c(x, y) for c in cut)


def F(p):
    """Mirrored left to right."""
    return lambda x, y: p(32 - x, y)


def TURN(p, deg):
    c, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
    return lambda x, y: p(16 + (x - 16) * c + (y - 16) * s, 16 - (x - 16) * s + (y - 16) * c)


def AT(p, cx, cy, size, wide=1.0):
    """Puts a 32-grid symbol onto a sign (or into another symbol)."""
    hx, hy = size * wide / 2, size / 2

    def at(x, y):
        return abs(x - cx) <= hx and abs(y - cy) <= hy and p((x - cx) / hx * 16 + 16, (y - cy) / hy * 16 + 16)
    return at


def RR(cx, cy, w, h, r):
    return lambda x, y: math.hypot(max(0, abs(x - cx) - w + r), max(0, abs(y - cy) - h + r)) <= r


def NGON(verts, centre, inset=0.0, r=1.0):
    """Polygon with an incircle around centre, shrunk by inset, corners rounded by r."""
    def depth(x, y):
        out = 99
        for (x1, y1), (x2, y2) in zip(verts, verts[1:] + verts[:1]):
            out = min(out, ((x2 - x1) * (y - y1) - (y2 - y1) * (x - x1)) / math.hypot(x2 - x1, y2 - y1))
        return out
    rho = depth(*centre)
    k = (rho - inset - r) / rho
    core = [(centre[0] + (x - centre[0]) * k, centre[1] + (y - centre[1]) * k) for x, y in verts]
    core.append(core[0])
    return lambda x, y: depth(x, y) >= inset + r or stroke(x, y, core, 2 * r)


def ARROW(w, *pts, length=9.0, half=7.0):
    """Line with a head at its last point."""
    (x1, y1), (x2, y2) = pts[-2:]
    d = math.hypot(x2 - x1, y2 - y1)
    ux, uy = (x2 - x1) / d, (y2 - y1) / d
    bx, by = x2 - ux * length, y2 - uy * length
    tip = P((x2, y2), (bx - uy * half, by + ux * half), (bx + uy * half, by - ux * half))
    line = list(pts[:-1]) + [(bx + ux, by + uy)]
    return lambda x, y: tip(x, y) or stroke(x, y, line, w)


# --- lettering: capitals and digits from gen_textures, lower case here (cap height 1, x height from 0.3)
def low(cy=.65, r=.35, a=0, b=360):
    return bow(.5, cy, .5, r, a, b)


LOWER = {
    "a": [low(), [(1, .3), (1, 1)]], "b": [low(), [(0, 0), (0, 1)]], "c": [low(a=320, b=40)], "d": [low(), [(1, 0), (1, 1)]],
    "e": [low(a=360, b=45), [(0, .63), (1, .63)]], "f": [bow(.75, .2, .35, .2, 290, 180) + [(.4, 1)], [(0, .32), (.9, .32)]],
    "g": [low(), [(1, .3), (1, 1.05)] + bow(.5, 1.05, .5, .22, 0, 150)], "h": [[(0, 0), (0, 1)], bow(.5, .6, .5, .3, 180, 360) + [(1, 1)]],
    "i": [[(.5, .32), (.5, 1)], [(.5, .04), (.5, .05)]], "j": [[(.6, .32), (.6, 1.1), (.2, 1.25)], [(.6, .04), (.6, .05)]],
    "k": [[(0, 0), (0, 1)], [(.9, .32), (0, .72)], [(.35, .58), (1, 1)]], "l": [[(.5, 0), (.5, 1)]],
    "m": [[(0, .32), (0, 1)], bow(.25, .55, .25, .24, 180, 360) + [(.5, 1)], bow(.75, .55, .25, .24, 180, 360) + [(1, 1)]],
    "n": [[(0, .32), (0, 1)], bow(.5, .6, .5, .3, 180, 360) + [(1, 1)]], "o": [low()], "p": [low(), [(0, .3), (0, 1.28)]],
    "q": [low(), [(1, .3), (1, 1.28)]], "r": [[(.1, .32), (.1, 1)], bow(.75, .65, .65, .34, 185, 290)],
    "s": [[(.95, .4), (.6, .3), (.1, .42), (.2, .58), (.8, .7), (.9, .88), (.45, 1), (0, .9)]],
    "t": [[(.45, .08), (.45, .85), (.6, 1), (.95, .97)], [(0, .32), (.95, .32)]], "u": [[(0, .32)] + bow(.5, .7, .5, .3, 180, 0) + [(1, .32)], [(1, .32), (1, 1)]],
    "v": [[(0, .32), (.5, 1), (1, .32)]], "w": [[(0, .32), (.25, 1), (.5, .45), (.75, 1), (1, .32)]],
    "x": [[(0, .32), (1, 1)], [(1, .32), (0, 1)]], "y": [[(0, .32), (.5, 1)], [(1, .32), (.3, 1.28)]], "z": [[(0, .32), (1, .32), (0, 1), (1, 1)]],
    "ß": [[(0, 1), (0, .25)] + bow(.45, .22, .45, .22, 180, 370) + [(.5, .45)] + bow(.45, .73, .5, .27, 270, 460)],
    ".": [[(.5, .98), (.5, .99)]], ",": [[(.5, .95), (.3, 1.2)]], "-": [[(0, .6), (1, .6)]], "%": [bow(.2, .22, .2, .2, 0, 360), bow(.8, .78, .2, .2, 0, 360), [(.9, 0), (.1, 1)]],
    ":": [[(.5, .4), (.5, .41)], [(.5, .95), (.5, .96)]], "+": [[(0, .55), (1, .55)], [(.5, .2), (.5, .9)]], " ": [],
}
for _u, _b in (("ä", "a"), ("ö", "o"), ("ü", "u")):
    LOWER[_u] = LOWER[_b] + [[(.25, .06), (.25, .07)], [(.75, .06), (.75, .07)]]
for _u, _b in (("Ä", "A"), ("Ö", "O"), ("Ü", "U")):
    LOWER[_u] = [[(x, .2 + y * .8) for x, y in p] for p in GLYPHS[_b]] + [[(.2, 0), (.2, .01)], [(.8, 0), (.8, .01)]]
WIDTH = {**dict.fromkeys("il.,:!'I", .06), **dict.fromkeys("jftr", .3), **dict.fromkeys("mw", .72), **dict.fromkeys("MW", .72), " ": .22, "1": .3, "-": .3, "%": .7, "/": .35}


GAP, NARROWEST = .27, .74


def fit(s, h, maxw, pen=.15):
    """Letter widths, height and squeeze of a line in maxw: squeezed at most to NARROWEST (letters merge below that), then smaller."""
    wide = [WIDTH.get(c, .44 if c.islower() else .52) for c in s]
    k = maxw / ((sum(wide) + GAP * (len(s) - 1) + pen) * h)
    return wide, h * min(1, k / NARROWEST), max(NARROWEST, min(1, k))


def TEXT(s, cx, cy, h, maxw=15.0, pen=.15):
    """One line, centred, narrowed or shrunk to maxw if needed."""
    gap = GAP
    wide, h, k = fit(s, h, maxw, pen)
    total = (sum(wide) + gap * (len(s) - 1) + pen) * h
    x, parts, thick = cx - total * k / 2 + pen * h * k / 2, [], pen * h * (.5 + .5 * k)
    for c, w in zip(s, wide):
        glyph = LOWER.get(c) or GLYPHS.get(c) or []
        assert glyph or c == " ", c
        lines = [[(x + px * w * h * k, cy - h / 2 + py * h) for px, py in g] for g in glyph]
        parts.append((x - thick, x + w * h * k + thick, lines))
        x += (w + gap) * h * k
    top, bottom = cy - h / 2 - thick, cy + h * .85
    return lambda x, y: top <= y <= bottom and any(a <= x <= b and any(stroke(x, y, g, thick) for g in ls) for a, b, ls in parts)


def LINES(rows, cx, cy, h, maxw=15.0, step=1.45):
    y0 = cy - (len(rows) - 1) * h * step / 2
    size = min(fit(r, h, maxw)[1] for r in rows)
    return U(*(TEXT(r, cx, y0 + i * h * step, size, maxw) for i, r in enumerate(rows)))


# --- symbols on the 32 grid
EXCLAMATION = U(P((13, 2), (19, 2), (17.6, 21), (14.4, 21)), D(16, 27, 2.9))
CROSSING = U(L(5, (7, 7), (25, 25)), L(5, (25, 7), (7, 25)))
CURVE = U(L(6, (12, 30), (12, 20), *bow(22, 20, 10, 11, 180, 250)))
DOUBLE_CURVE = L(5.5, (20, 30), (20, 23), (12, 13), (12, 3))
CAR_REAR = M(U(P((4, 25), (4, 16), (8, 13), (11, 6), (21, 6), (24, 13), (28, 16), (28, 25)), R(5, 24, 10, 29), R(22, 24, 27, 29)),
             P((11, 13), (12.7, 8.4), (19.3, 8.4), (21, 13)), D(8, 19, 1.7), D(24, 19, 1.7))
CAR_SIDE = M(U(P((1, 21), (2, 15), (8, 14), (12, 8), (21, 8), (25, 14), (31, 16), (31, 21)), D(8, 21.5, 3.6), D(24, 21.5, 3.6)),
             P((11, 14), (13.4, 10), (16, 10), (16, 14)), P((17.5, 14), (17.5, 10), (20.2, 10), (22.6, 14)), D(8, 21.5, 1.5), D(24, 21.5, 1.5))
LORRY = M(U(R(1, 7, 20, 22), P((21, 22), (21, 11), (27, 11), (31, 17), (31, 22)), D(7, 23, 3.4), D(25.5, 23, 3.4)),
          P((23, 16.5), (23, 13), (26, 13), (28.4, 16.5)), D(7, 23, 1.3), D(25.5, 23, 1.3))
LORRY_REAR = M(U(R(6, 4, 26, 25), R(7, 25, 12, 29), R(20, 25, 25, 29)), R(9, 7, 23, 9), R(8, 21, 11, 23), R(21, 21, 24, 23))
TRAILER = U(R(3, 10, 19, 21), D(11, 22.5, 3.2), L(2, (19, 20.5), (30, 20.5)))
LORRY_TRAILER = U(AT(LORRY, 22.5, 15.5, 19), AT(F(TRAILER), 6.5, 15.5, 15))
CAR_TRAILER = U(AT(CAR_SIDE, 22, 16, 19), AT(F(TRAILER), 6.6, 16.6, 14))
ARTICULATED = M(U(R(1, 7, 21, 20), P((22, 22), (22, 9), (27, 9), (31, 15), (31, 22)), R(14, 20, 24, 22), D(5, 23, 2.8), D(11.5, 23, 2.8), D(25.5, 23, 3)),
                P((24, 14.5), (24, 11), (26.4, 11), (28.6, 14.5)))
BUS = M(U(RR(16, 14.5, 15, 8, 2), D(8, 23, 3.3), D(24, 23, 3.3)), *(R(3 + i * 5.4, 9, 7.2 + i * 5.4, 14) for i in range(5)), D(8, 23, 1.2), D(24, 23, 1.2))
MOTORBIKE = U(M(D(7, 22, 5), D(7, 22, 2.6)), M(D(25, 22, 5), D(25, 22, 2.6)), P((8, 21), (11, 14), (20, 13), (23, 16), (18, 22), (10, 22)),
              L(2, (25, 22), (21, 11), (17.5, 10)), P((10, 15), (12, 6), (15, 5), (18, 10), (16.5, 11.5), (14.6, 9), (15, 15)), D(15.4, 3, 2.6), L(2.6, (13, 15), (17, 16), (16, 21)))
MOPED = U(bicycle, *(M(D(x, 21, 6.6), D(x, 21, 3.6)) for x in (7, 25)), P((10, 14), (22, 14), (20, 25), (12, 25)))
TRACTOR = M(U(D(9, 20, 8), D(26, 23.5, 4.4), P((9, 14), (29, 14), (29, 21), (12, 21)), R(6, 3, 17, 5), R(7, 4, 9, 13), R(14.6, 4, 16.2, 14), R(24, 8, 25.6, 14)),
            M(D(9, 20, 5.6), D(9, 20, 3)), D(26, 23.5, 1.6))
HORSE = U(P((6, 13), (20, 13), (24, 5), (26, 3), (27, 6), (31, 9), (29, 11), (26, 10.5), (23, 18), (22, 20), (8, 20)),
          L(2, (8, 18), (6, 24), (7.5, 30)), L(2, (10, 18), (11, 24), (9, 30)), L(2, (20, 18), (19, 24), (20.6, 30)), L(2, (22, 18), (26, 22), (25, 27)), L(2, (6, 14), (2.6, 17), (2, 23)))
RIDER = U(AT(HORSE, 16, 18, 27), D(14, 3, 2.5), P((11.4, 6), (16, 6), (17, 14), (12, 14)), L(1.8, (15, 7.6), (21, 11)), L(2.6, (14, 13), (17, 17), (15.6, 22)))
CART = U(AT(HORSE, 23, 17, 18), R(2, 12, 13, 19), M(D(7, 21, 5), D(7, 21, 3)), L(1.4, (12, 18), (19, 17)), L(1.2, (7, 16), (7, 26)), L(1.2, (2, 21), (12, 21)))
COW = U(P((5, 11), (22, 11), (24, 8), (27, 8), (31, 14), (29, 16.5), (25, 15.5), (22, 21), (7, 21)), L(1.6, (24, 9), (23, 5.5)), L(1.6, (26.5, 8.6), (28.5, 5.6)),
        *(L(2.3, (x, 19), (x, 28)) for x in (7, 10.4, 18.4, 21.4)), L(1.5, (5, 12), (3, 22)))
DEER = U(P((7, 16), (18, 12), (22, 5.5), (26, 4), (30, 7.4), (25.4, 9.6), (22.6, 17), (12, 21.6), (7, 20)), L(1.3, (24, 5), (20, 1), (15.6, 2)), L(1.3, (21, 2), (22, -1)),
         L(2, (9, 19), (4, 23), (2, 29)), L(2, (11, 20), (8, 25), (9, 30)), L(2, (21, 16), (27, 17), (30, 13)), L(2, (20, 17), (25.4, 20.6), (30, 19)))
FROG = U(D(16, 17, 7, 9), D(16, 8, 5.4, 4.6), D(12, 5, 2), D(20, 5, 2), L(2.4, (11, 12), (5, 11), (4, 5)), L(2.4, (21, 12), (27, 11), (28, 5)),
         L(2.8, (11, 22), (4.6, 18), (4, 28)), L(2.8, (21, 22), (27.4, 18), (28, 28)))
PLANE = TURN(U(D(16, 16, 2.3, 14), P((16, 11), (31, 20), (31, 23), (16, 18), (1, 23), (1, 20)), P((16, 25), (22, 29), (22, 31), (16, 29.6), (10, 31), (10, 29))), 45)
SNOWFLAKE = U(*(TURN(U(L(2, (16, 2), (16, 30)), L(1.7, (12, 4), (16, 8), (20, 4)), L(1.7, (12, 28), (16, 24), (20, 28))), a) for a in (0, 60, 120)))
ROCKS = U(P((0, 2), (14, 2), (15, 10), (20, 15), (19, 22), (25, 30), (0, 30)), *(P((x, y - r), (x + r, y - r * .2), (x + r * .6, y + r), (x - r * .8, y + r * .7), (x - r, y - r * .4)) for x, y, r in ((20, 6, 2.6), (25, 13, 3), (28, 22, 3.2))))
GRAVEL = U(AT(CAR_REAR, 11, 15, 19), *(D(x, y, 1.4) for x, y in ((22, 8), (26, 12), (22, 15), (28, 18), (24, 21), (29, 25), (23, 27), (27, 6), (19, 24.6))))
QUAY = U(TURN(AT(CAR_SIDE, 17, 10, 20), 28), R(0, 18, 11, 28), L(2, (12, 27), (16, 24.6), (20, 27), (24, 24.6), (28, 27), (32, 24.6)), L(2, (12, 31), (16, 28.6), (20, 31), (24, 28.6), (28, 31), (32, 28.6)))
CLEARANCE = U(P((0, 4), (0, 0), (32, 0), (32, 4), (28, 4), (24, 14), (22, 4)), AT(LORRY_REAR, 13, 18, 24))
DRAWBRIDGE = U(TURN(R(4, 13, 17, 16), -28), TURN(R(16, 13, 29, 16), 28), R(0, 17, 6, 27), R(26, 17, 32, 27), L(1.8, (7, 26), (11, 24), (15, 26), (19, 24), (23, 26)))
BUMPS = U(R(2, 21, 30, 25), D(9.6, 21, 6, 5.4), D(22.4, 21, 6, 5.4))
SKID = U(AT(CAR_REAR, 16, 9, 19), L(2, (10, 18), (13, 21), (8, 25), (11, 30)), L(2, (21, 18), (24, 21), (19, 25), (22, 30)))
WINDSOCK = U(R(24, 3, 26, 30), M(P((25, 4), (25, 14), (3, 13.6), (3, 9)), R(18, 0, 20.4, 20), R(11, 0, 13, 20)))
NARROW = U(L(4.2, (6, 30), (6, 21), (12, 13), (12, 3)), L(4.2, (26, 30), (26, 21), (20, 13), (20, 3)))
NARROW_RIGHT = U(L(4.2, (9, 30), (9, 3)), L(4.2, (25, 30), (25, 21), (18, 13), (18, 3)))
WORKER = U(D(17, 5, 3.1), P((12, 9), (18, 8), (20, 17), (13, 19)), L(3.2, (14.6, 18), (11, 23), (8, 30)), L(3.2, (18, 17), (20, 23), (19, 30)), L(2.4, (17, 10), (22, 15), (17, 18)),
           L(1.6, (13, 16), (27, 21)), P((22, 30), (27, 22), (32, 30)))
JAM = U(AT(CAR_REAR, 9, 23, 17), AT(CAR_REAR, 23, 23, 17), AT(CAR_REAR, 16, 9, 14))
TWO_WAY = U(ARROW(5, (9, 30), (9, 2)), ARROW(5, (23, 2), (23, 30)))
CHILDREN = U(AT(pedestrian, 10, 14, 27), AT(pedestrian, 23.5, 18, 21))
ZEBRA_WALK = U(AT(pedestrian, 16, 13, 25), *(P((x, 31), (x + 2.6, 26), (x + 5, 26), (x + 3.2, 31)) for x in (2, 8, 14, 20, 26)))
TRAIN = M(U(P((6, 26), (6, 9), (10, 3), (22, 3), (26, 9), (26, 26)), L(2, (10, 26), (6, 31)), L(2, (22, 26), (26, 31))), P((9, 14), (9, 9.6), (11.4, 6), (20.6, 6), (23, 9.6), (23, 14)), D(10.4, 21, 1.8), D(21.6, 21, 1.8))
TRAM = U(M(P((7, 28), (6, 9), (10, 7), (22, 7), (26, 9), (25, 28)), P((9, 17), (9, 11), (23, 11), (23, 17)), D(11, 23, 1.6), D(21, 23, 1.6)), L(1.5, (16, 7), (12, 4), (16, 1), (20, 1)))
PLUG = U(R(10, 3, 13, 10), R(19, 3, 22, 10), P((7, 10), (25, 10), (25, 17), (20, 23), (12, 23), (7, 17)), L(2.6, (16, 22), (16, 27), (22, 30)))
ECAR = U(AT(CAR_SIDE, 16, 10, 23), L(2, (15, 19), (12, 24), (18, 25), (18, 31), (26, 31)), R(26, 28, 31, 32))
SCOOTER = U(D(8, 27, 3), D(25, 27, 3), L(2.2, (8, 25), (22, 25), (18.6, 6), (22, 5.4)), AT(pedestrian, 12, 12, 20))
CAMPER = M(U(P((1, 22), (1, 7), (24, 7), (24, 11), (28, 12), (31, 18), (31, 22)), D(8, 23, 3.2), D(25, 23, 3.2)), R(4, 10, 10, 15), R(13, 10, 19, 15), P((24.4, 17), (24.4, 13), (27, 13), (28.6, 17)))
CARAVAN = M(U(RR(13, 14, 12, 8, 3), D(13, 23, 3.2), L(2, (24, 21), (31, 21))), R(5, 10, 11, 15), R(15, 10, 21, 15))
TENT = M(P((16, 5), (31, 27), (1, 27)), P((16, 14), (21, 27), (11, 27)))
PHONE = U(P((3, 13), (3, 8), (8, 4), (24, 4), (29, 8), (29, 13), (22, 13), (22, 9), (10, 9), (10, 13)), M(P((10, 12), (22, 12), (28, 27), (4, 27)), D(16, 19.4, 4)))
SOS = TEXT("SOS", 16, 16, 15, 30)
PUMP = M(U(RR(12, 16, 8, 13, 1.5), R(2, 27, 22, 30), L(2.2, (20, 15), (24, 17), (24, 24), (28, 24), (28, 10), (23, 5))), R(7, 6, 17, 12))
BED = U(R(2, 8, 5, 27), R(2, 19, 30, 23), R(27, 19, 30, 27), RR(10, 15.5, 4, 2.6, 2), P((14, 18), (14, 13), (26, 13), (30, 18)))
CUTLERY = U(L(3, (22, 3), (22, 29)), P((20.6, 3), (24, 3), (26, 10), (25, 17), (20.6, 17)), L(3, (10, 13), (10, 29)), *(L(1.6, (x, 3), (x, 11)) for x in (6.6, 10, 13.4)), P((5.8, 10), (14.2, 10), (12, 15), (8, 15)))
CUP = U(P((5, 12), (23, 12), (21, 24), (17, 27), (11, 27), (7, 24)), M(D(24, 17, 5), D(24, 17, 2.8)), R(3, 28, 26, 30), L(1.6, (10, 9), (12, 6), (10, 3)), L(1.6, (16, 9), (18, 6), (16, 3)))
WC = TEXT("WC", 16, 16, 18, 30)
CHAPEL = M(U(P((3, 29), (3, 18), (10, 12), (10, 29)), P((9, 29), (9, 13), (16, 6), (29, 18), (29, 29)), L(1.8, (16, 7), (16, 0)), L(1.8, (13.4, 2.4), (18.6, 2.4))), P((14, 29), (14, 22), (18, 22), (18, 29)))
INFO = U(D(16, 5, 3.4), P((11, 12), (19, 12), (19, 26), (22, 26), (22, 29), (10, 29), (10, 26), (13, 26), (13, 15), (11, 15)))
SPANNER = TURN(U(R(13.6, 9, 18.4, 26), M(D(16, 6, 6), R(13.4, -2, 18.6, 6)), D(16, 27, 3.6)), 40)
STAIRS_DOWN = U(P((2, 8), (9, 8), (9, 13), (15, 13), (15, 18), (21, 18), (21, 23), (30, 23), (30, 27), (17, 27), (17, 22), (11, 22), (11, 17), (5, 17), (5, 12), (2, 12)), AT(pedestrian, 21, 9, 17))
STAIRS_UP = F(U(P((2, 8), (9, 8), (9, 13), (15, 13), (15, 18), (21, 18), (21, 23), (30, 23), (30, 27), (17, 27), (17, 22), (11, 22), (11, 17), (5, 17), (5, 12), (2, 12)), AT(F(pedestrian), 21, 9, 17)))
AID = U(R(12, 4, 20, 28), R(4, 12, 28, 20))
HIKERS = U(AT(pedestrian, 10, 15, 27), AT(pedestrian, 22, 16, 24), L(1.4, (28, 11), (30, 28)))
DISC_CLOCK = U(M(D(16, 17, 11), D(16, 17, 8.8)), L(2, (16, 10), (16, 17), (21, 20)))
SKIER = U(D(19, 5, 2.8), L(3.6, (17, 9), (12, 16), (17, 21), (13, 27)), L(2, (16, 10), (23, 15)), L(1.7, (1, 24), (27, 32)), L(1.4, (23, 12), (27, 29)))
SLEDGE = U(D(14, 8, 3), L(4, (13, 13), (12, 20)), L(3, (12, 20), (20, 19), (24, 22)), L(2, (13, 14), (21, 16)), L(1.8, (4, 23), (25, 23), (29, 19)), L(1.8, (3, 28), (27, 28), (30, 24)), R(8, 23, 9.6, 28), R(21, 23, 22.6, 28))
SKATER = U(D(17, 4, 2.8), L(4, (16, 8), (13, 17)), L(3, (13, 17), (20, 21), (18, 28)), L(3, (13, 17), (8, 23), (3, 24)), L(2, (16, 9), (24, 12)), L(2, (15, 10), (8, 14)), *(D(x, 30, 1.3) for x in (16, 19, 22)))
BLIND = U(AT(pedestrian, 13, 16, 30), L(1.6, (17, 15), (29, 30)))
BARREL = M(RR(16, 16, 8, 12, 2), R(6, 10, 26, 11.6), R(6, 20, 26, 21.6))
WATER = U(*(L(2.2, *((x, y + 1.6 * math.sin(x * .8)) for x in range(2, 31, 2))) for y in (22, 27)))
TANKER = U(M(RR(11, 12, 10.4, 5.4, 4)), P((22.6, 19), (22.6, 8), (27, 8), (31, 13), (31, 19)), R(1, 17, 31, 19), D(6, 20, 2.6), D(12, 20, 2.6), D(26, 20, 2.6))
EXPLODE = U(D(16, 24, 2.4), *(P((16, 24), (16 + 15 * math.cos(math.radians(a)) - 1.6, 24 - 17 * math.sin(math.radians(a))), (16 + 15 * math.cos(math.radians(a)) + 1.6, 24 - 17 * math.sin(math.radians(a)))) for a in range(20, 170, 26)))
CHAINS = M(D(16, 16, 14), D(16, 16, 8), *(TURN(R(15, 2, 17, 8), a) for a in range(0, 360, 45)))
UTURN = ARROW(5, (23, 30), *bow(16, 12, 7, 8, 0, -180), (9, 26))
ROUNDABOUT = U(*(TURN(ARROW(4.6, *bow(16, 16, 10.4, 10.4, 60, -35), length=8, half=6.4), a) for a in (0, 120, 240)))
HAND = U(R(11, 14, 23, 28), *(L(2.6, (x, 15), (x, y)) for x, y in ((12.3, 6), (15.4, 3.4), (18.6, 4), (21.7, 7))), L(3, (12, 23), (6, 16)))
TOWN = U(P((1, 28), (1, 16), (5, 11), (9, 16), (9, 28)), R(9, 18, 20, 28), P((20, 28), (20, 12), (23, 4), (26, 12), (31, 12), (31, 28)))
HOUSE = U(P((16, 4), (30, 17), (2, 17)), R(6, 17, 26, 28))
BROOM = U(L(2.2, (25, 2), (14, 18)), P((9, 16), (18, 21), (12, 30), (2, 25)))
CONE_PARK = AT(CAR_SIDE, 16, 9, 22)
HELPER = U(AT(pedestrian, 21, 17, 26), L(1.6, (8, 30), (8, 9)), M(D(8, 6, 5.6), D(8, 6, 3.6)))
MAUT = U(M(D(16, 16, 14), D(16, 16, 11.4)), LINES(["Maut"], 16, 15.6, 8, 20))
STRAIGHT = ARROW(6, (16, 31), (16, 1), length=11, half=8.5)
HERE_RIGHT = ARROW(6, (1, 16), (31, 16), length=11, half=8.5)
AHEAD_RIGHT = ARROW(6, (9, 30), (9, 20), *bow(16, 20, 7, 7, 180, 270), (30, 13), length=10, half=8)
SLANT_DOWN_RIGHT = ARROW(6, (6, 6), (27, 27), length=12, half=8.5)
STRAIGHT_RIGHT = U(ARROW(5, (12, 31), (12, 1), length=9, half=7.4), ARROW(5, (12, 25), (17, 19), (30, 19), length=8, half=7))
LEFT_RIGHT = U(ARROW(5, (16, 30), (16, 17), (31, 13), length=9, half=7), ARROW(5, (16, 30), (16, 17), (1, 13), length=9, half=7))
SIDE_ARROW = ARROW(6, (3, 16), (30, 16), length=12, half=9)
BOTH_WAYS = U(ARROW(5, (16, 16), (31, 16)), ARROW(5, (16, 16), (1, 16)))
EXIT_ARROW = ARROW(6, (6, 28), (26, 7), length=13, half=8.5)
MOTORWAY = U(P((4, 30), (12, 6), (14.6, 6), (14.6, 30)), P((28, 30), (20, 6), (17.4, 6), (17.4, 30)), R(1, 11, 31, 14.4), R(3, 14, 5.4, 19), R(26.6, 14, 29, 19))
CARDS = {"left": 270, "right": 90}


# --- sign bases; each gives (outline name, colour function)
TRI = [(8, 1), (15.95, 14.8), (.05, 14.8)]
TRID = [(8, 15), (.05, 1.2), (15.95, 1.2)]
DIA = [(8, .2), (15.8, 8), (8, 15.8), (.2, 8)]
OCT = [(8 + 8.3 * math.cos(math.radians(a)), 8 + 8.3 * math.sin(math.radians(a))) for a in range(-158, 202, 45)]
OUTLINES = {
    "tri": NGON(TRI, (8, 10.2)), "trid": NGON(TRID, (8, 5.8)), "dia": NGON(DIA, (8, 8)), "oct": NGON(OCT, (8, 8), 0, .2),
    "round": D(8, 8, 7.8), "square": RR(8, 8, 7.8, 7.8, 1), "panel": RR(8, 8, 7.9, 5.2, .8), "extra": RR(8, 4.7, 7.8, 4.5, .6),
    "strip": RR(8, 8, 2.9, 7.9, .3), "flat": RR(8, 8, 7.9, 2.6, .3), "tall": RR(8, 8, 5.4, 7.9, .7),
    "right": P((0, 4.4), (12.6, 4.4), (16, 8), (12.6, 11.6), (0, 11.6)), "left": P((16, 4.4), (3.4, 4.4), (0, 8), (3.4, 11.6), (16, 11.6)),
    "saltire": AT(U(L(5.6, (3, 5), (29, 27)), L(5.6, (29, 5), (3, 27))), 8, 8, 16), "saltire_flat": AT(U(L(4.8, (3, 9), (29, 23)), L(4.8, (29, 9), (3, 23))), 8, 8, 16),
    "cone": U(P((6.8, .6), (9.2, .6), (12.4, 14), (3.6, 14)), R(1.4, 14, 14.6, 15.8)), "disc": D(8, 8, 5.4),
}


def sign(outline, base, *layers):
    """Later layers lie on top; a layer is (colour or colour function, predicate)."""
    edge = OUTLINES[outline]

    def at(x, y):
        if not edge(x, y):
            return None
        for colour, p in reversed(layers):
            if p(x, y):
                c = colour(x, y) if callable(colour) else colour
                if c is not None:
                    return c
        return base
    return outline, at


def FIT(layers, field, cx=8, cy=8):
    """Shrinks and shifts the layers together until they lie inside the field, so no symbol touches the border."""
    dots = [(x / 6, y / 6) for x in range(97) for y in range(97) if any(p(x / 6, y / 6) for _, p in layers)]
    shifts = sorted(((dx / 4, dy / 4) for dx in range(-6, 7) for dy in range(-6, 7)), key=lambda s: math.hypot(*s))
    for k in (1 - i * .03 for i in range(20)):
        for dx, dy in shifts:
            if all(field(cx + (x - cx) * k + dx, cy + (y - cy) * k + dy) for x, y in dots):
                return [(c, lambda x, y, p=p: p(cx + (x - cx - dx) / k, cy + (y - cy - dy) / k)) for c, p in layers]
    raise ValueError("symbol does not fit its sign")


def danger(*symbols, size=7.4, cy=10.4):
    """Red triangle; symbols are 32-grid predicates or (colour, predicate on the sign)."""
    layers = [s if isinstance(s, tuple) else (BLACK, AT(s, 8, cy, size)) for s in symbols]
    return sign("tri", WHITE, (RED, NGON(TRI, (8, 10.2), .25, .9)), (WHITE, NGON(TRI, (8, 10.2), 1.55, .4)), *FIT(layers, NGON(TRI, (8, 10.2), 1.95, .2), 8, cy))


def ban(*symbols, size=9.0, bar=()):
    layers = [s if isinstance(s, tuple) else (BLACK, AT(s, 8, 8, size)) for s in symbols]
    return sign("round", WHITE, (RED, D(8, 8, 7.5)), (WHITE, D(8, 8, 5.9)), *FIT(layers, D(8, 8, 5.5)), *bar)


def order(symbol, size=10.4, colour=BLUE):
    return sign("round", WHITE, (colour, D(8, 8, 7.4)), *FIT([(WHITE, AT(symbol, 8, 8, size))], D(8, 8, 6.6)))


BARS = U(*(L(.42, (1 + d, 15 + d), (15 + d, 1 + d)) for d in (-1.8, -.9, 0, .9, 1.8)))


def ending(symbol=None, size=9.0):
    return sign("round", BLACK, (WHITE, D(8, 8, 7.4)), *([(GREY, symbol if size is None else AT(symbol, 8, 8, size))] if symbol else []), (BLACK, M(BARS, M(D(8, 8, 99), D(8, 8, 7.4)))))


def board(colour, *layers, outline="square", rim=WHITE):
    """Rectangular panel with a thin rim."""
    inner = {"square": RR(8, 8, 7.4, 7.4, .8), "panel": RR(8, 8, 7.5, 4.8, .6), "extra": RR(8, 4.7, 7.5, 4.2, .5), "tall": RR(8, 8, 5, 7.5, .5), "flat": RR(8, 8, 7.6, 2.3, .2)}[outline]
    return sign(outline, rim, (colour, inner), *((c, lambda x, y, p=p: inner(x, y) and p(x, y)) for c, p in layers))


def info(symbol, name=None):
    """Blue service sign with a white field."""
    if name:
        return board(BLUE, (WHITE, RR(8, 6.4, 5, 5, .3)), (BLACK, AT(symbol, 8, 6.4, 8)), (WHITE, TEXT(name, 8, 13.4, 2.2, 13)))
    return board(BLUE, (WHITE, RR(8, 8, 5.4, 5.4, .3)), (BLACK, AT(symbol, 8, 8, 9)))


def inset(other, cx, cy, size):
    """A whole sign as a layer of another one."""
    _, at = other
    k = 16 / size
    return (lambda x, y: at((x - cx) * k + 8, (y - cy) * k + 8), lambda x, y: abs(x - cx) < size / 2 and abs(y - cy) < size / 2)


def zone(other, over=False, word="ZONE"):
    grey = tuple(120 for _ in range(3))
    colour, where = inset(other, 8, 6.2, 9.6)
    fade = (lambda x, y: (lambda c: c and tuple(int(sum(c) / 3 * .5 + 110) for _ in c))(colour(x, y))) if over else colour
    layers = [(fade, where), (grey if over else BLACK, TEXT(word, 8, 13.3, 2.6, 12.6))]
    return board(WHITE, *layers, *([(BLACK, BARS)] if over else []), rim=BLACK)


def over(base, *layers, bar=RED, outline="square"):
    """End sign: the panel with one bar across."""
    return board(base, *layers, (bar, L(1.3, (.6, 15.4), (15.4, .6))) if outline == "square" else (bar, L(1.2, (1, 12.4), (15, 3.6))), outline=outline)


def extra(*rows, h=None):
    """Supplementary panel with text."""
    size = h or {1: 3.2, 2: 2.45, 3: 1.75, 4: 1.35}[len(rows)]
    return board(WHITE, (BLACK, LINES(rows, 8, 4.65, size, 14)), outline="extra", rim=BLACK)


def extra_sym(symbol, *rows, size=6.4, wide=1.0):
    """Supplementary panel with a symbol, text below it."""
    if rows:
        return board(WHITE, (BLACK, AT(symbol, 8, 3.2, size * .8, wide)), (BLACK, LINES(rows, 8, 7.2 if len(rows) == 1 else 6.9, 1.9 if len(rows) == 1 else 1.15, 14)), outline="extra", rim=BLACK)
    return board(WHITE, (BLACK, AT(symbol, 8, 4.7, size, wide)), outline="extra", rim=BLACK)


def halt(cross, arrow=None):
    """No stopping (X) or no waiting (one bar); a small white arrow marks start, end or middle."""
    bars = [(RED, L(1.5, (3.4, 3.4), (12.6, 12.6)))] + ([(RED, L(1.5, (12.6, 3.4), (3.4, 12.6)))] if cross else [])
    arrows = {None: [], "start": [(WHITE, AT(F(SIDE_ARROW), 8, 8, 5.6))], "end": [(WHITE, AT(SIDE_ARROW, 8, 8, 5.6))], "mid": [(WHITE, AT(BOTH_WAYS, 8, 8, 6.4))]}[arrow]
    return sign("round", WHITE, (RED, D(8, 8, 7.5)), (BLUE, D(8, 8, 6.1)), *bars, *arrows)


def beacon(n, left=False):
    """Level crossing beacon with n red stripes falling towards the road."""
    slope = -.45 if left else .45
    return sign("strip", WHITE, *((RED, (lambda k: lambda x, y: abs(y - 12.6 + 3.9 * k - (x - 8) * slope) < 1.05)(i)) for i in range(n)))


def stripes(outline, colour=RED, left=False, width=1.9):
    d = 1 if left else -1
    return sign(outline, WHITE, (colour, lambda x, y: (x * d + y) % (2 * width) < width))


def marker(left=False):
    """Road marker panel: broad stripes falling towards the side to pass."""
    d = 1 if left else -1
    return sign("strip", WHITE, (RED, lambda x, y: (y + d * (x - 8)) % 5.3 < 2.65))


def curve_board(n, left=False):
    """White chevrons on red."""
    d = -1 if left else 1
    return sign("square" if n == 1 else "flat", RED, (WHITE, (lambda x, y: abs((x - 8) * d + abs(y - 8) - 1.4) < 2.1) if n == 1 else (lambda x, y: ((x - 8) * d + abs(y - 8) * 1.1) % 5.2 < 2.4)))


def pointer(left, colour, ink, rim, *rows, tag=None):
    """Direction arrow with an example town."""
    layers = [(colour, (lambda p: lambda x, y: p(8 + (x - 8) * 1.06, 8 + (y - 8) * 1.13))(OUTLINES["left" if left else "right"])), (ink, LINES(rows, 9.6 if left else 6.4, 8 if not tag else 9, 2.1, 10.6))]
    if tag:
        layers += [(tag[1], RR(9.6 if left else 6.4, 5.9, 1.6, .95, .2)), (tag[2], TEXT(tag[0], 9.6 if left else 6.4, 5.9, 1.2, 2.6))]
    return sign("left" if left else "right", rim, *layers)


def detour(symbol=None, word=None):
    layers = [(BLACK, TEXT(word, 8, 6 if symbol else 8, 2.6, 13.6))] if word else [(BLACK, TEXT("U", 5.2 if symbol else 8, 8, 5.4))]
    if symbol:
        layers.append((BLACK, AT(symbol, 8, 10.4, 4.2) if word else AT(symbol, 11, 8, 6.4)))
    return board(YELLOW, *layers, outline="panel", rim=BLACK)


def road_number(word, colour, ink):
    return board(colour, (ink, RR(8, 8, 6.9, 4.2, .4)), (colour, RR(8, 8, 6.4, 3.7, .3)), (ink, TEXT(word, 8, 8, 4.6, 11)), outline="panel", rim=colour)


def priority(outline_arm):
    """Course of the priority road: thick arm for it, thin for the others."""
    thick, thin = outline_arm
    ends = {"s": (16, 31), "w": (1, 16), "e": (31, 16), "n": (16, 1)}
    return extra_sym(U(*(L(6.4, (16, 16), ends[e]) for e in thick), *(L(2.2, (16, 16), ends[e]) for e in thin)), size=7.4)


LIGHTS = [(BLACK, RR(8, 10.3, 1.5, 3.7, .5)), (RED, D(8, 7.9, .95)), (YELLOW, D(8, 10.3, .95)), (GREEN, D(8, 12.7, .95))]
P_WHITE = (WHITE, TEXT("P", 8, 8, 9.4, pen=.19))


def parking(*layers, letter=(8, 8, 9.4)):
    return board(BLUE, (WHITE, TEXT("P", *letter, pen=.19)), *layers)


def pavement(across, whole, right):
    """Parking on the pavement: a car on or half on the kerb."""
    kerb = [(WHITE, R(8.4 if not whole else 3.4, 11.6, 14.6, 13.4)), (WHITE, R(1.4, 12.8, 14.6, 13.4))]
    car = (WHITE, AT(CAR_REAR if not across else CAR_SIDE, 8.8, 9.6 if whole else 10, 5.6))
    p = parking(*kerb, car, letter=(4.6, 4.4, 5))
    if right:
        return p
    _, at = parking(*[(c, (lambda q: lambda x, y: q(16 - x, y))(k)) for c, k in kerb + [car]], letter=(4.6, 4.4, 5))
    return "square", at


HOME_ZONE = [(WHITE, AT(HOUSE, 12, 5.6, 6)), (WHITE, AT(CAR_SIDE, 11.6, 12, 5)), (WHITE, AT(pedestrian, 4.4, 8, 8.4)), (WHITE, AT(pedestrian, 8, 9.6, 5)), (WHITE, D(6.4, 12.8, .5))]
TOWN_SIGN = [(BLACK, TEXT("Musterstadt", 8, 6.4, 2.6, 13.4)), (BLACK, TEXT("Landkreis Avora", 8, 10, 1.5, 12))]
DEAD_END = [(WHITE, R(6.7, 5.4, 9.3, 14.6)), (RED, R(4, 2.2, 12, 5.4))]
WET_CAR = [(BLACK, AT(CAR_REAR, 8, 6.4, 6.2)), (BLUE, AT(WATER, 8, 8.4, 8))]


def lanes(n, mode):
    """Hard shoulder: n lanes plus the shoulder on the right."""
    layers, w = [], 13 / (n + 1)
    for i in range(n + 1):
        cx, last = 1.5 + w * (i + .5), i == n
        if i:
            layers.append((WHITE, (lambda q, s: lambda x, y: abs(x - q) < .22 and 2 < y < 14 and (s or y % 2 < 1.2))(1.5 + w * i, last and mode == 2)))
        path = [(16, 31), (16, 2)] if not last or mode == 1 else [(20, 31), (20, 20), (6, 6)] if mode == 3 else None
        if path:
            layers.append((WHITE, AT(ARROW(5.4, *path, length=9, half=7), cx, 8, 11, w * .92 / 11)))
        else:
            layers.append((RED, AT(CROSSING, cx, 8, w * .8)))
    return board(BLUE, *layers)


def transfer(n, moved):
    """Lanes led over to the left at road works."""
    layers = []
    for i in range(n):
        x = 9.4 + (i - (n - 1) / 2) * 3.8
        path = ((x, 14), (x, 10.4), (x - 3.4, 6.4), (x - 3.4, 2)) if i < moved else ((x, 14), (x, 2))
        layers.append((BLACK, ARROW(1.1, *path, length=2.4, half=1.7)))
    return board(YELLOW, *layers, rim=BLACK)


def pick(symbol, arrow):
    """White on blue route hint for one kind of vehicle."""
    return board(WHITE, (BLACK, AT(symbol, 5 if arrow else 8, 8, 6)), *([(BLACK, AT(arrow, 11.6, 8, 5.4))] if arrow else []), outline="panel", rim=BLACK)


HAZARD_LOAD = (ORANGE, AT(LORRY, 8, 8, 9))
WATER_LOAD = [(ORANGE, AT(LORRY, 8, 6.8, 8)), (BLUE, AT(WATER, 8, 9.4, 7.4))]
LEFT_90, RIGHT_90 = F(SIDE_ARROW), SIDE_ARROW
AHEAD_LEFT = F(AHEAD_RIGHT)
SLANT_LEFT, SLANT_RIGHT = F(EXIT_ARROW), EXIT_ARROW

# (number, German title, English title or None for text panels, painter)
CATALOG = {
    "danger|Gefahr|Danger": [
        ("101", "Gefahrstelle", "Danger", lambda: danger(EXCLAMATION)),
        ("101-10", "Flugbetrieb", "Low-flying Aircraft", lambda: danger(PLANE)),
        ("101-11", "Fußgängerüberweg", "Pedestrian Crossing Ahead", lambda: danger(ZEBRA_WALK, size=7.8)),
        ("101-12", "Viehtrieb", "Cattle", lambda: danger(COW)),
        ("101-13", "Reiter", "Horse Riders", lambda: danger(RIDER)),
        ("101-14", "Amphibienwanderung", "Migrating Toads", lambda: danger(FROG, size=6.6)),
        ("101-15", "Steinschlag von links", "Falling Rocks Left", lambda: danger(ROCKS, size=7)),
        ("101-25", "Steinschlag von rechts", "Falling Rocks Right", lambda: danger(F(ROCKS), size=7)),
        ("101-51", "Schnee- oder Eisglätte", "Snow or Ice", lambda: danger(SNOWFLAKE, size=7)),
        ("101-52", "Splitt, Schotter", "Loose Chippings", lambda: danger(GRAVEL)),
        ("101-53", "Ufer", "Quayside", lambda: danger(QUAY)),
        ("101-54", "Unzureichendes Lichtraumprofil", "Limited Clearance", lambda: danger(CLEARANCE, size=6.6)),
        ("101-55", "Bewegliche Brücke", "Opening Bridge", lambda: danger(DRAWBRIDGE, size=8)),
        ("102", "Kreuzung mit Vorfahrt von rechts", "Crossroads, Priority to the Right", lambda: danger(CROSSING, size=7)),
        ("103-10", "Kurve links", "Bend Left", lambda: danger(F(CURVE))),
        ("103-20", "Kurve rechts", "Bend Right", lambda: danger(CURVE)),
        ("105-10", "Doppelkurve, zunächst links", "Double Bend, First Left", lambda: danger(DOUBLE_CURVE)),
        ("105-20", "Doppelkurve, zunächst rechts", "Double Bend, First Right", lambda: danger(F(DOUBLE_CURVE))),
        *((f"108-{n}", f"Gefälle {n} %", f"Descent {n} %", lambda n=n: danger((BLACK, P((3.7, 13), (12.3, 13), (4.9, 10.6))), (BLACK, TEXT(f"{n}%", 8.2, 9, 1.8, 3.7)))) for n in (5, 8, 10, 12, 15, 20)),
        *((f"110-{n}", f"Steigung {n} %", f"Ascent {n} %", lambda n=n: danger((BLACK, P((3.7, 13), (12.3, 13), (11.1, 10.6))), (BLACK, TEXT(f"{n}%", 7.8, 9, 1.8, 3.7)))) for n in (5, 8, 10, 12, 15, 20)),
        ("112", "Unebene Fahrbahn", "Uneven Road", lambda: danger(BUMPS, size=9, cy=9.4)),
        ("114", "Schleuder- oder Rutschgefahr", "Slippery Road", lambda: danger(SKID, size=8)),
        ("117-10", "Seitenwind von rechts", "Crosswind from the Right", lambda: danger(WINDSOCK)),
        ("117-20", "Seitenwind von links", "Crosswind from the Left", lambda: danger(F(WINDSOCK))),
        ("120", "Verengte Fahrbahn", "Road Narrows", lambda: danger(NARROW)),
        ("121-10", "Einseitig verengt rechts", "Road Narrows Right", lambda: danger(NARROW_RIGHT)),
        ("121-20", "Einseitig verengt links", "Road Narrows Left", lambda: danger(F(NARROW_RIGHT))),
        ("123", "Arbeitsstelle", "Road Works", lambda: danger(WORKER, size=8)),
        ("124", "Stau", "Traffic Jam", lambda: danger(JAM, size=8)),
        ("125", "Gegenverkehr", "Two-way Traffic", lambda: danger(TWO_WAY)),
        ("131", "Lichtzeichenanlage", "Traffic Signals", lambda: danger(*LIGHTS)),
        ("133", "Fußgänger", "Pedestrians", lambda: danger(pedestrian, size=8)),
        ("136", "Kinder", "Children", lambda: danger(CHILDREN, size=8)),
        ("138", "Radverkehr", "Cyclists", lambda: danger(bicycle, size=7.6)),
        ("142-10", "Wildwechsel", "Wild Animals", lambda: danger(DEER)),
        ("142-20", "Wildwechsel, von links", "Wild Animals from the Left", lambda: danger(F(DEER))),
        ("151", "Bahnübergang", "Level Crossing", lambda: danger(TRAIN)),
        *((f"{n}-{s}0", f"{w}streifige Bake {d}", f"{e}-stripe Beacon {de}", lambda k=k, s=s: beacon(k, s == 2))
          for n, k, w, e in ((157, 3, "Drei", "Three"), (159, 2, "Zwei", "Two"), (162, 1, "Ein", "One")) for s, d, de in ((1, "rechts", "Right"), (2, "links", "Left"))),
        ("201-50", "Andreaskreuz", "St Andrew's Cross", lambda: sign("saltire", RED, (WHITE, AT(U(L(3.4, (7.6, 8.4), (24.4, 23.6)), L(3.4, (24.4, 8.4), (7.6, 23.6))), 8, 8, 16)))),
        ("201-51", "Andreaskreuz mit Blitzpfeil", "St Andrew's Cross, Overhead Wire", lambda: sign("saltire", RED, (WHITE, AT(U(L(3.4, (7.6, 8.4), (24.4, 23.6)), L(3.4, (24.4, 8.4), (7.6, 23.6))), 8, 8, 16)), (RED, L(.7, (8.8, 5.6), (7.2, 8.2), (8.8, 8), (7.4, 10.6))))),
        ("201-52", "Andreaskreuz liegend", "St Andrew's Cross, Flat", lambda: sign("saltire_flat", RED, (WHITE, AT(U(L(2.8, (7.6, 11.4), (24.4, 20.6)), L(2.8, (24.4, 11.4), (7.6, 20.6))), 8, 8, 16)))),
    ],
    "order|Gebot|Orders": [
        ("205", "Vorfahrt gewähren", "Give Way", lambda: sign("trid", WHITE, (RED, NGON(TRID, (8, 5.8), .25, .9)), (WHITE, NGON(TRID, (8, 5.8), 1.7, .4)))),
        ("206", "Halt. Vorfahrt gewähren", "Stop", lambda: sign("oct", WHITE, (RED, NGON(OCT, (8, 8), .45, .2)), (WHITE, TEXT("STOP", 8, 8, 5, 12.4, .19)))),
        ("208", "Vorrang des Gegenverkehrs", "Priority for Oncoming Traffic", lambda: ban((BLACK, AT(ARROW(5.4, (16, 2), (16, 30), length=11, half=8), 5.9, 8, 8)), (RED, AT(STRAIGHT, 10.4, 8, 8)))),
        ("301", "Vorfahrt", "Priority at the Next Junction", lambda: danger(U(L(6.4, (16, 30), (16, 2)), L(3, (4, 18), (28, 18))))),
        ("306", "Vorfahrtstraße", "Priority Road", lambda: sign("dia", BLACK, (WHITE, NGON(DIA, (8, 8), .3, .9)), (YELLOW, NGON(DIA, (8, 8), 1.7, .4)))),
        ("307", "Ende der Vorfahrtstraße", "End of Priority Road", lambda: sign("dia", BLACK, (WHITE, NGON(DIA, (8, 8), .3, .9)), (YELLOW, NGON(DIA, (8, 8), 1.7, .4)), (BLACK, BARS))),
        ("308", "Vorrang vor dem Gegenverkehr", "Priority over Oncoming Traffic", lambda: board(BLUE, (WHITE, AT(STRAIGHT, 10.6, 8, 11)), (RED, AT(ARROW(5.4, (16, 2), (16, 30), length=11, half=8), 5, 8, 9)))),
        ("209", "Fahrtrichtung rechts", "Turn Right", lambda: order(AHEAD_RIGHT)),
        ("209-10", "Fahrtrichtung links", "Turn Left", lambda: order(AHEAD_LEFT)),
        ("209-30", "Fahrtrichtung geradeaus", "Ahead Only", lambda: order(STRAIGHT)),
        ("211", "Hier rechts", "Turn Right Here", lambda: order(HERE_RIGHT)),
        ("211-10", "Hier links", "Turn Left Here", lambda: order(F(HERE_RIGHT))),
        ("214", "Geradeaus oder rechts", "Ahead or Right", lambda: order(STRAIGHT_RIGHT)),
        ("214-10", "Geradeaus oder links", "Ahead or Left", lambda: order(F(STRAIGHT_RIGHT))),
        ("214-30", "Rechts oder links", "Right or Left", lambda: order(LEFT_RIGHT)),
        ("215", "Kreisverkehr", "Roundabout", lambda: order(ROUNDABOUT, 11.6)),
        ("220-10", "Einbahnstraße links", "One Way Left", lambda: board(BLUE, (WHITE, U(R(3.6, 5.4, 15, 10.6), P((.7, 8), (4.4, 3.8), (4.4, 12.2)))), (BLACK, TEXT("Einbahnstraße", 9.2, 7.9, 2, 10.6)), outline="panel")),
        ("220-20", "Einbahnstraße rechts", "One Way Right", lambda: board(BLUE, (WHITE, U(R(1, 5.4, 12.4, 10.6), P((15.3, 8), (11.6, 3.8), (11.6, 12.2)))), (BLACK, TEXT("Einbahnstraße", 6.8, 7.9, 2, 10.6)), outline="panel")),
        ("222", "Rechts vorbei", "Keep Right", lambda: order(SLANT_DOWN_RIGHT, 11)),
        ("222-10", "Links vorbei", "Keep Left", lambda: order(F(SLANT_DOWN_RIGHT), 11)),
        *((f"223.{m}-5{n - 2}", f"Seitenstreifen {w}, {n} Streifen", f"Hard Shoulder {e}, {n} Lanes", lambda n=n, m=m: lanes(n, m))
          for m, w, e in ((1, "befahren", "Open"), (2, "nicht befahren", "Closed"), (3, "räumen", "Clear It")) for n in (2, 3)),
        ("224", "Haltestelle", "Bus or Tram Stop", lambda: sign("round", GREEN, (YELLOW, D(8, 8, 6.6)), (GREEN, TEXT("H", 8, 8, 7.4, pen=.2)))),
        ("229", "Taxistand", "Taxi Rank", lambda: sign("round", WHITE, (RED, D(8, 8, 7.5)), (BLUE, D(8, 8, 6.1)), (RED, L(1.5, (3.4, 3.4), (12.6, 12.6))), (RED, L(1.5, (12.6, 3.4), (3.4, 12.6))), (WHITE, RR(8, 8, 5.4, 2, .3)), (BLACK, TEXT("TAXI", 8, 8, 2.6, 9)))),
        ("230", "Ladebereich", "Loading Bay", lambda: board(WHITE, inset(halt(False), 8, 5, 8), (BLACK, U(AT(LORRY, 6, 12.2, 5.4), R(10.4, 11, 13, 13.4), L(.5, (10, 14), (13.6, 14)))), rim=BLACK)),
        ("237", "Radweg", "Cycle Track", lambda: order(bicycle, 11)),
        ("238", "Reitweg", "Bridleway", lambda: order(RIDER)),
        ("239", "Gehweg", "Footpath", lambda: order(CHILDREN, 11)),
        ("240", "Gemeinsamer Geh- und Radweg", "Shared Foot and Cycle Path", lambda: sign("round", WHITE, (BLUE, D(8, 8, 7.4)), (WHITE, AT(CHILDREN, 8, 4.9, 6.2)), (WHITE, R(1.2, 8, 14.8, 8.5)), (WHITE, AT(bicycle, 8, 11.4, 6)))),
        ("241-30", "Getrennter Rad- und Gehweg, Rad links", "Split Path, Cycles Left", lambda: sign("round", WHITE, (BLUE, D(8, 8, 7.4)), (WHITE, AT(bicycle, 4.5, 8, 5.8)), (WHITE, R(7.75, 1.2, 8.25, 14.8)), (WHITE, AT(CHILDREN, 11.4, 8, 6)))),
        ("241-31", "Getrennter Rad- und Gehweg, Rad rechts", "Split Path, Cycles Right", lambda: sign("round", WHITE, (BLUE, D(8, 8, 7.4)), (WHITE, AT(bicycle, 11.5, 8, 5.8)), (WHITE, R(7.75, 1.2, 8.25, 14.8)), (WHITE, AT(CHILDREN, 4.6, 8, 6)))),
        ("242.1", "Fußgängerzone", "Pedestrian Zone", lambda: zone(order(CHILDREN, 11))),
        ("242.2", "Ende der Fußgängerzone", "End of Pedestrian Zone", lambda: zone(order(CHILDREN, 11), True)),
        ("244.1", "Fahrradstraße", "Cycle Street", lambda: zone(order(bicycle, 11), word="Fahrradstraße")),
        ("244.2", "Ende der Fahrradstraße", "End of Cycle Street", lambda: zone(order(bicycle, 11), True, "Fahrradstraße")),
        ("244.3", "Fahrradzone", "Cycle Zone", lambda: zone(order(bicycle, 11))),
        ("244.4", "Ende der Fahrradzone", "End of Cycle Zone", lambda: zone(order(bicycle, 11), True)),
        ("245", "Bussonderfahrstreifen", "Bus Lane", lambda: order(BUS)),
        ("275-30", "Mindestgeschwindigkeit 30", "Minimum Speed 30", lambda: sign("round", WHITE, (BLUE, D(8, 8, 7.4)), (WHITE, TEXT("30", 8, 8, 6.4, 10, .18)))),
        ("279-30", "Ende der Mindestgeschwindigkeit 30", "End of Minimum Speed 30", lambda: sign("round", WHITE, (BLUE, D(8, 8, 7.4)), (WHITE, TEXT("30", 8, 8, 6.4, 10, .18)), (RED, L(1.4, (3.4, 12.6), (12.6, 3.4))))),
        ("268", "Schneeketten vorgeschrieben", "Snow Chains Required", lambda: order(CHAINS)),
    ],
    "ban|Verbot|Bans": [
        ("250", "Verbot für Fahrzeuge aller Art", "No Vehicles", lambda: ban()),
        ("251", "Verbot für Kraftwagen", "No Motor Cars", lambda: ban(CAR_REAR, size=8)),
        ("253", "Verbot für Lkw über 3,5 t", "No Lorries over 3.5 t", lambda: ban(F(LORRY))),
        ("254", "Verbot für Radverkehr", "No Cycling", lambda: ban(bicycle)),
        ("255", "Verbot für Krafträder", "No Motorcycles", lambda: ban(MOTORBIKE)),
        ("257-50", "Verbot für Mofas", "No Mopeds", lambda: ban(MOPED)),
        ("257-51", "Verbot für Reiter", "No Horse Riders", lambda: ban(RIDER)),
        ("257-52", "Verbot für Gespannfuhrwerke", "No Horse-drawn Carts", lambda: ban(CART)),
        ("257-53", "Verbot für Viehtrieb", "No Cattle", lambda: ban(COW)),
        ("257-54", "Verbot für Kraftomnibusse", "No Buses", lambda: ban(BUS)),
        ("257-55", "Verbot für Personenkraftwagen", "No Passenger Cars", lambda: ban(CAR_SIDE)),
        ("257-56", "Verbot für Pkw mit Anhänger", "No Cars with Trailers", lambda: ban(CAR_TRAILER, size=10)),
        ("257-57", "Verbot für Lkw mit Anhänger", "No Lorries with Trailers", lambda: ban(LORRY_TRAILER, size=10)),
        ("257-58", "Verbot für Fahrzeuge bis 25 km/h", "No Slow Vehicles", lambda: ban(TRACTOR)),
        ("257-59", "Verbot für Elektrokleinstfahrzeuge", "No E-Scooters", lambda: ban(SCOOTER)),
        ("259", "Verbot für Fußgänger", "No Pedestrians", lambda: ban(pedestrian)),
        ("260", "Verbot für Kraftfahrzeuge", "No Motor Vehicles", lambda: ban((BLACK, AT(MOTORBIKE, 8, 5.4, 5.6)), (BLACK, AT(CAR_REAR, 8, 10.7, 5)))),
        ("261", "Verbot für Gefahrgut", "No Dangerous Goods", lambda: ban(HAZARD_LOAD)),
        ("262-5.5", "Tatsächliche Masse 5,5 t", "Weight Limit 5.5 t", lambda: ban((BLACK, TEXT("5,5t", 8, 8, 4.4, 10)))),
        ("263-8", "Tatsächliche Achslast 8 t", "Axle Load Limit 8 t", lambda: ban((BLACK, TEXT("8t", 8, 6, 3.8, 9)), (BLACK, U(R(4, 11, 12, 11.8), R(4, 9.8, 5.2, 13), R(10.8, 9.8, 12, 13))))),
        ("264-2", "Tatsächliche Breite 2 m", "Width Limit 2 m", lambda: ban((BLACK, TEXT("2m", 8, 8, 3.8, 5.4)), (BLACK, P((4.9, 8), (2.6, 6.6), (2.6, 9.4))), (BLACK, P((11.1, 8), (13.4, 6.6), (13.4, 9.4))))),
        ("265-3.8", "Tatsächliche Höhe 3,8 m", "Height Limit 3.8 m", lambda: ban((BLACK, TEXT("3,8m", 8, 8, 3.6, 10)), (BLACK, P((8, 5.2), (6.6, 2.7), (9.4, 2.7))), (BLACK, P((8, 10.9), (6.6, 13.3), (9.4, 13.3))))),
        ("266-10", "Tatsächliche Länge 10 m", "Length Limit 10 m", lambda: ban((BLACK, AT(LORRY, 8, 6, 6)), (BLACK, TEXT("10m", 8, 10.9, 2.8, 5)), (BLACK, P((3.4, 10.8), (5, 9.8), (5, 11.8))), (BLACK, P((12.6, 10.8), (11, 9.8), (11, 11.8))))),
        ("267", "Verbot der Einfahrt", "No Entry", lambda: sign("round", WHITE, (RED, D(8, 8, 7.4)), (WHITE, R(2.6, 6.6, 13.4, 9.4)))),
        ("269", "Verbot für wassergefährdende Ladung", "No Water-polluting Loads", lambda: ban(*WATER_LOAD)),
        ("270.1", "Umweltzone", "Low Emission Zone", lambda: zone(ban((BLACK, TEXT("Umwelt", 8, 8, 3, 10.4))))),
        ("270.2", "Ende der Umweltzone", "End of Low Emission Zone", lambda: zone(ban((BLACK, TEXT("Umwelt", 8, 8, 3, 10.4))), True)),
        ("272", "Verbot des Wendens", "No U-turn", lambda: ban(UTURN, bar=[(RED, L(1.4, (3.6, 3.6), (12.4, 12.4)))])),
        ("273-70", "Mindestabstand 70 m", "Minimum Distance 70 m", lambda: ban((BLACK, AT(LORRY_REAR, 5, 9.6, 4.6)), (BLACK, AT(CAR_REAR, 11, 9.8, 4.4)), (BLACK, TEXT("70m", 8, 5, 2.7, 7)))),
        ("276", "Überholverbot", "No Overtaking", lambda: ban((RED, AT(CAR_REAR, 5.5, 8.2, 5.2)), (BLACK, AT(CAR_REAR, 10.6, 8.2, 5.2)))),
        ("277", "Überholverbot für Lkw über 3,5 t", "No Overtaking for Lorries", lambda: ban((RED, AT(LORRY_REAR, 5.4, 7.8, 5.8)), (BLACK, AT(CAR_REAR, 10.7, 8.4, 5)))),
        ("277.1", "Überholverbot von Zweirädern", "No Overtaking of Two-wheelers", lambda: ban((RED, AT(CAR_REAR, 5.2, 8.2, 5)), (BLACK, AT(MOTORBIKE, 10.6, 5.9, 4.6)), (BLACK, AT(bicycle, 10.6, 10.4, 4.6)))),
        ("280", "Ende des Überholverbots", "End of No Overtaking", lambda: ending(U(AT(CAR_REAR, 9, 16, 15), AT(CAR_REAR, 23, 16, 15)), 11)),
        ("281", "Ende des Überholverbots für Lkw", "End of No Overtaking for Lorries", lambda: ending(U(AT(LORRY_REAR, 9, 15, 16), AT(CAR_REAR, 23, 16.6, 14)), 11)),
        ("281.1", "Ende des Überholverbots von Zweirädern", "End of No Overtaking of Two-wheelers", lambda: ending(U(AT(CAR_REAR, 8.6, 16, 14), AT(MOTORBIKE, 23, 10, 13), AT(bicycle, 23, 22, 13)), 11)),
        ("282", "Ende aller Streckenverbote", "End of All Restrictions", lambda: ending()),
        ("283", "Absolutes Haltverbot", "No Stopping", lambda: halt(True)),
        ("283-10", "Absolutes Haltverbot, Anfang", "No Stopping, Start", lambda: halt(True, "start")),
        ("283-20", "Absolutes Haltverbot, Ende", "No Stopping, End", lambda: halt(True, "end")),
        ("283-30", "Absolutes Haltverbot, Mitte", "No Stopping, Middle", lambda: halt(True, "mid")),
        ("286", "Eingeschränktes Haltverbot", "No Waiting", lambda: halt(False)),
        ("286-10", "Eingeschränktes Haltverbot, Anfang", "No Waiting, Start", lambda: halt(False, "start")),
        ("286-20", "Eingeschränktes Haltverbot, Ende", "No Waiting, End", lambda: halt(False, "end")),
        ("286-30", "Eingeschränktes Haltverbot, Mitte", "No Waiting, Middle", lambda: halt(False, "mid")),
        ("290.1", "Haltverbotszone", "No Waiting Zone", lambda: zone(halt(False))),
        ("290.2", "Ende der Haltverbotszone", "End of No Waiting Zone", lambda: zone(halt(False), True)),
    ],
    "speed|Tempo|Speed": [
        *((f"274-{n}", f"Höchstgeschwindigkeit {n}", f"Speed Limit {n}", lambda n=n: ban((BLACK, TEXT(str(n), 8, 8, 6.4 if n < 100 else 5.4, 9.4, .17)))) for n in (5, 10, 20, 30, 40, 50, 60, 70, 80, 90, 100, 110, 120, 130)),
        *((f"278-{n}", f"Ende Höchstgeschwindigkeit {n}", f"End of Speed Limit {n}", lambda n=n: ending(TEXT(str(n), 8, 8, 6.4 if n < 100 else 5.4, 10, .17), None)) for n in (5, 10, 20, 30, 40, 50, 60, 70, 80, 90, 100, 110, 120, 130)),
        *((f"274.{e}" + ("-20" if n == 20 else ""), ("Ende " if e == 2 else "") + f"Tempo-{n}-Zone", ("End of " if e == 2 else "") + f"{n} km/h Zone",
           lambda n=n, e=e: zone(ban((BLACK, TEXT(str(n), 8, 8, 6.4, 9.4, .17))), e == 2)) for n in (30, 20) for e in (1, 2)),
        ("380-80", "Richtgeschwindigkeit 80", "Advisory Speed 80", lambda: board(BLUE, (WHITE, TEXT("80", 8, 8, 7, 12, .18)))),
        ("380-100", "Richtgeschwindigkeit 100", "Advisory Speed 100", lambda: board(BLUE, (WHITE, TEXT("100", 8, 8, 6.4, 13, .18)))),
        ("380-130", "Richtgeschwindigkeit 130", "Advisory Speed 130", lambda: board(BLUE, (WHITE, TEXT("130", 8, 8, 6.4, 13, .18)))),
        ("381-130", "Ende Richtgeschwindigkeit 130", "End of Advisory Speed 130", lambda: over(BLUE, (WHITE, TEXT("130", 8, 8, 6.4, 13, .18)))),
    ],
    "parking|Parken|Parking": [
        ("314", "Parken", "Parking", lambda: parking()),
        ("314-10", "Parken, Anfang", "Parking, Start", lambda: parking((WHITE, AT(F(SIDE_ARROW), 8, 13.6, 4.4)), letter=(8, 6.6, 8.4))),
        ("314-20", "Parken, Ende", "Parking, End", lambda: parking((WHITE, AT(SIDE_ARROW, 8, 13.6, 4.4)), letter=(8, 6.6, 8.4))),
        ("314-30", "Parken, Mitte", "Parking, Middle", lambda: parking((WHITE, AT(BOTH_WAYS, 8, 13.6, 5)), letter=(8, 6.6, 8.4))),
        ("314-50", "Parkhaus", "Multi-storey Car Park", lambda: parking((WHITE, L(1, (2.4, 5.6), (8, 2.2), (13.6, 5.6))), letter=(8, 9.8, 8))),
        ("314.1", "Parkraumbewirtschaftungszone", "Controlled Parking Zone", lambda: zone(parking())),
        ("314.2", "Ende der Parkraumbewirtschaftungszone", "End of Controlled Parking Zone", lambda: zone(parking(), True)),
        *((f"315-{50 + 20 * a + 10 * w + 5 * r}", f"Gehwegparken {'ganz' if w else 'halb'} {'quer ' if a else ''}{'rechts' if r else 'links'}", f"Pavement Parking, {'Full' if w else 'Half'}{', Across' if a else ''} {'Right' if r else 'Left'}",
           lambda a=a, w=w, r=r: pavement(a, w, r)) for a in (0, 1) for w in (0, 1) for r in (0, 1)),
        ("316", "Parken und Reisen", "Park and Ride", lambda: parking((WHITE, TEXT("+R", 11, 8, 5, 5.6, .18)), letter=(4.6, 8, 7))),
        ("316-50", "Parken und Mitfahren", "Park and Share", lambda: parking((WHITE, TEXT("+M", 11, 8, 5, 6, .18)), letter=(4.4, 8, 7))),
        ("317", "Wandererparkplatz", "Hikers' Car Park", lambda: parking((WHITE, AT(HIKERS, 10.6, 9.4, 8)), letter=(4.4, 5.4, 6))),
        ("318", "Parkscheibe", "Parking Disc", lambda: parking((WHITE, D(10.4, 10.2, 4.2)), (BLUE, D(10.4, 10.2, 3.5)), (WHITE, L(.8, (10.4, 7.6), (10.4, 10.2), (12.2, 11.4))), letter=(4.4, 5, 5.6))),
        ("325.1", "Verkehrsberuhigter Bereich", "Home Zone", lambda: board(BLUE, *HOME_ZONE)),
        ("325.2", "Ende verkehrsberuhigter Bereich", "End of Home Zone", lambda: over(BLUE, *HOME_ZONE)),
        ("224-51", "Schulbushaltestelle", "School Bus Stop", lambda: board(YELLOW, inset(sign("round", GREEN, (YELLOW, D(8, 8, 6.6)), (GREEN, TEXT("H", 8, 8, 7.4, pen=.2))), 8, 6, 9.4), (BLACK, TEXT("Schulbus", 8, 13, 2, 12.4)), rim=GREEN)),
    ],
    "info|Hinweis|Info": [
        ("310", "Ortstafel", "Town Entrance", lambda: board(YELLOW, *TOWN_SIGN, outline="panel", rim=BLACK)),
        ("311", "Ortstafel, Ende", "Town Exit", lambda: over(YELLOW, *TOWN_SIGN, outline="panel")),
        ("327", "Tunnel", "Tunnel", lambda: board(BLUE, (WHITE, M(U(D(8, 7.4, 5.6), R(2.4, 7.4, 13.6, 14)), U(D(8, 8.2, 3.6), R(4.4, 8.2, 11.6, 14)))), (WHITE, P((7.4, 9), (8.6, 9), (9.8, 14), (6.2, 14))))),
        ("328", "Nothalte- und Pannenbucht", "Emergency Lay-by", lambda: board(BLUE, (WHITE, R(3.4, 2, 4.4, 14)), (WHITE, L(1, (12.4, 2), (12.4, 4), (9, 6), (9, 10.4), (12.4, 12.4), (12.4, 14))), (WHITE, TEXT("SOS", 6.8, 8.2, 1.7, 3.4)))),
        ("350", "Fußgängerüberweg", "Pedestrian Crossing", lambda: board(BLUE, (WHITE, P((8, 1.6), (15, 13.8), (1, 13.8))), (BLACK, AT(ZEBRA_WALK, 8, 9.6, 7.6)))),
        ("350.1", "Radschnellweg", "Cycle Superhighway", lambda: board(GREEN, (WHITE, AT(bicycle, 8, 5.4, 8)), (WHITE, AT(MOTORWAY, 8, 12, 5)))),
        ("350.2", "Ende des Radschnellwegs", "End of Cycle Superhighway", lambda: over(GREEN, (WHITE, AT(bicycle, 8, 5.4, 8)), (WHITE, AT(MOTORWAY, 8, 12, 5)))),
        ("354", "Wasserschutzgebiet", "Water Protection Area", lambda: board(BLUE, (WHITE, AT(TANKER, 8, 5.8, 9)), (WHITE, AT(WATER, 8, 8.6, 10)), outline="square")),
        ("356", "Verkehrshelfer", "Crossing Guard", lambda: board(BLUE, (WHITE, AT(HELPER, 8, 8, 12)))),
        ("357", "Sackgasse", "Dead End", lambda: board(BLUE, *DEAD_END)),
        ("357-50", "Sackgasse, durchlässig für Rad und Fuß", "Dead End, Open to Cycles and Pedestrians", lambda: board(BLUE, *DEAD_END, (WHITE, AT(bicycle, 3.8, 10.4, 4.6)), (WHITE, AT(pedestrian, 12.4, 10.4, 5)))),
        ("357-51", "Sackgasse, durchlässig für Fußgänger", "Dead End, Open to Pedestrians", lambda: board(BLUE, *DEAD_END, (WHITE, AT(pedestrian, 12.4, 10.4, 5)))),
        ("357-52", "Sackgasse, durchlässig für Radverkehr", "Dead End, Open to Cycles", lambda: board(BLUE, *DEAD_END, (WHITE, AT(bicycle, 12.4, 10.4, 4.8)))),
        ("358", "Erste Hilfe", "First Aid", lambda: board(BLUE, (WHITE, RR(8, 8, 5.4, 5.4, .3)), (RED, AT(AID, 8, 8, 9)))),
        ("363", "Polizei", "Police", lambda: board(BLUE, (WHITE, TEXT("Polizei", 8, 8, 4.4, 13.4)))),
        ("365-50", "Fernsprecher", "Telephone", lambda: info(PHONE)),
        ("365-51", "Notrufsäule", "Emergency Phone", lambda: info(SOS)),
        ("365-52", "Tankstelle", "Petrol Station", lambda: info(PUMP)),
        ("365-53", "Tankstelle mit Autogas", "Petrol Station, LPG", lambda: info(PUMP, "LPG")),
        ("365-54", "Tankstelle mit Erdgas", "Petrol Station, CNG", lambda: info(PUMP, "CNG")),
        ("365-55", "Autobahnhotel", "Motorway Hotel", lambda: info(BED)),
        ("365-56", "Autobahngasthaus", "Motorway Restaurant", lambda: info(CUTLERY)),
        ("365-57", "Autobahnkiosk", "Motorway Kiosk", lambda: info(CUP)),
        ("365-58", "Toilette", "Toilet", lambda: info(WC)),
        ("365-59", "Autobahnkapelle", "Motorway Chapel", lambda: info(CHAPEL)),
        ("365-60", "Zelt- und Wohnwagenplatz", "Camping Site", lambda: info(U(AT(TENT, 10, 16, 19), AT(CARAVAN, 24, 17, 15)))),
        ("365-61", "Informationsstelle", "Tourist Information", lambda: info(INFO)),
        ("365-62", "Pannenhilfe", "Breakdown Service", lambda: info(SPANNER)),
        ("365-63", "Fußgängerunterführung", "Pedestrian Subway", lambda: board(BLUE, (WHITE, AT(STAIRS_DOWN, 8, 8, 12)))),
        ("365-64", "Fußgängerüberführung", "Footbridge", lambda: board(BLUE, (WHITE, AT(STAIRS_UP, 8, 8, 12)))),
        ("365-65", "Ladestation für Elektrofahrzeuge", "EV Charging Station", lambda: info(U(AT(PUMP, 11, 16, 24), AT(PLUG, 26, 24, 12)))),
        ("365-66", "Wasserstofftankstelle", "Hydrogen Station", lambda: info(PUMP, "H2")),
        ("365-67", "Wohnmobilplatz", "Motorhome Site", lambda: info(CAMPER)),
        ("365-68", "Wohnmobil- und Wohnwagenplatz", "Motorhome and Caravan Site", lambda: info(U(AT(CAMPER, 16, 9, 17), AT(CARAVAN, 16, 24, 15)))),
        ("365-69", "Tankstelle mit Flüssigerdgas", "Petrol Station, LNG", lambda: info(PUMP, "LNG")),
        ("385", "Ortshinweistafel", "Village Name", lambda: board(GREEN, (YELLOW, RR(8, 8, 7, 4.3, .4)), (GREEN, RR(8, 8, 6.6, 3.9, .3)), (YELLOW, TEXT("Musterdorf", 8, 8, 2.7, 12.4)), outline="panel", rim=GREEN)),
        ("386.1", "Touristischer Hinweis", "Tourist Attraction", lambda: board(BROWN, (WHITE, AT(CHAPEL, 4.2, 8, 5.4)), (WHITE, TEXT("Schloss", 10.6, 8, 2.2, 8)), outline="panel")),
        ("386.2", "Touristische Route", "Tourist Route", lambda: board(BROWN, (WHITE, LINES(["Deutsche", "Weinstraße"], 8, 8, 2.2, 13)), outline="panel")),
        ("386.3", "Touristische Unterrichtungstafel", "Tourist Board", lambda: board(BROWN, (WHITE, AT(TOWN, 8, 6, 9)), (WHITE, TEXT("Altstadt", 8, 13, 2.2, 13)))),
        ("390", "Mautpflicht", "Toll Road for Lorries", lambda: board(WHITE, (BLACK, AT(LORRY, 8, 5.4, 7)), (BLACK, TEXT("Maut", 8, 12.4, 3, 12)), rim=BLACK)),
        ("390.2", "Ende der Mautpflicht", "End of Lorry Toll", lambda: over(WHITE, (BLACK, AT(LORRY, 8, 5.4, 7)), (BLACK, TEXT("Maut", 8, 12.4, 3, 12)))),
        ("391", "Mautpflichtige Strecke", "Toll Road", lambda: sign("round", WHITE, (RED, D(8, 8, 7.5)), (WHITE, D(8, 8, 5.9)), (BLACK, R(2.2, 7.7, 13.8, 8.3)), (BLACK, TEXT("Maut", 8, 5.6, 2.6, 8)), (BLACK, TEXT("Toll", 8, 10.6, 2.6, 7)))),
        ("392", "Zollstelle", "Customs", lambda: sign("round", WHITE, (RED, D(8, 8, 7.5)), (WHITE, D(8, 8, 5.9)), (BLACK, R(2.2, 7.7, 13.8, 8.3)), (BLACK, TEXT("ZOLL", 8, 5.6, 2.4, 8)), (BLACK, TEXT("DOUANE", 8, 10.4, 2, 8.6)))),
        ("394", "Laternenring", "Lamp Switches off at Night", lambda: sign("disc", RED, (WHITE, R(0, 6, 16, 10)))),
        ("437", "Straßennamensschild", "Street Name", lambda: board(BLUE, (WHITE, TEXT("Avorastraße", 8, 8, 2.4, 13.6)), outline="flat")),
    ],
    "route|Wege|Routes": [
        ("330.1", "Autobahn", "Motorway", lambda: board(BLUE, (WHITE, AT(MOTORWAY, 8, 8, 12)))),
        ("330.2", "Ende der Autobahn", "End of Motorway", lambda: over(BLUE, (WHITE, AT(MOTORWAY, 8, 8, 12)))),
        ("331.1", "Kraftfahrstraße", "Expressway", lambda: board(BLUE, (WHITE, AT(CAR_REAR, 8, 8, 11)))),
        ("331.2", "Ende der Kraftfahrstraße", "End of Expressway", lambda: over(BLUE, (WHITE, AT(CAR_REAR, 8, 8, 11)))),
        ("332", "Ausfahrttafel Autobahn", "Motorway Exit Board", lambda: board(BLUE, (WHITE, TEXT("Musterstadt", 7, 5.4, 2.2, 11)), (WHITE, AT(EXIT_ARROW, 12.4, 10.6, 5.4)), (WHITE, TEXT("Avora", 5, 10.2, 2.2, 7)))),
        ("332.1", "Ausfahrttafel, gelb", "Exit Board, Yellow", lambda: board(YELLOW, (BLACK, TEXT("Musterstadt", 7, 5.4, 2.2, 11)), (BLACK, AT(EXIT_ARROW, 12.4, 10.6, 5.4)), (BLACK, TEXT("Avora", 5, 10.2, 2.2, 7)), rim=BLACK)),
        ("333", "Ausfahrt von der Autobahn", "Motorway Exit", lambda: sign("right", WHITE, (BLUE, lambda x, y: OUTLINES["right"](8 + (x - 8) * 1.06, 8 + (y - 8) * 1.13)), (WHITE, TEXT("Ausfahrt", 6.6, 8, 2.8, 11)))),
        ("333.1", "Ausfahrt, gelb", "Exit, Yellow", lambda: pointer(False, YELLOW, BLACK, BLACK, "Ausfahrt")),
        ("401", "Bundesstraße", "Federal Road", lambda: road_number("35", YELLOW, BLACK)),
        ("405", "Autobahnnummer", "Motorway Number", lambda: board(BLUE, (WHITE, TEXT("A 48", 8, 8, 4.6, 12)), outline="panel")),
        ("406-50", "Autobahnkreuz", "Motorway Junction", lambda: board(BLUE, (WHITE, U(AT(CROSSING, 8, 5, 6.6))), (WHITE, TEXT("26", 8, 12, 4.4, 10)))),
        ("410", "Europastraße", "European Route", lambda: board(GREEN, (WHITE, TEXT("E 36", 8, 8, 4.6, 12)), outline="panel")),
        *((f"{n}-{s}0", f"{t} {'links' if s == 1 else 'rechts'}", f"{e} {'Left' if s == 1 else 'Right'}", f) for s in (1, 2) for n, t, e, f in (
            (415, "Wegweiser Bundesstraße", "Federal Road Pointer", lambda s=s: pointer(s == 1, YELLOW, BLACK, BLACK, "Musterstadt", tag=("35", BLACK, YELLOW))),
            (418, "Wegweiser", "Direction Pointer", lambda s=s: pointer(s == 1, YELLOW, BLACK, BLACK, "Musterstadt")),
            (419, "Wegweiser, einfach", "Minor Road Pointer", lambda s=s: pointer(s == 1, YELLOW, BLACK, YELLOW, "Musterdorf")),
            (430, "Wegweiser zur Autobahn", "Motorway Pointer", lambda s=s: pointer(s == 1, BLUE, WHITE, WHITE, "Autobahn", tag=("A48", WHITE, BLUE))),
            (432, "Innerörtlicher Wegweiser", "Local Pointer", lambda s=s: pointer(s == 1, WHITE, BLACK, BLACK, "Bahnhof")))),
        *((f"422-{n}", f"Wegweiser {t}{d}", f"{e} Route{de}", lambda y=y, a=a: pick(y, a)) for y, t, e, codes in ((LORRY, "Lkw", "Lorry", (10, 20, 30)), (bicycle, "Radverkehr", "Cycle", (16, 26, 36)))
          for n, d, de, a in zip(codes, (" links", " rechts", " geradeaus"), (" Left", " Right", " Ahead"), (LEFT_90, RIGHT_90, STRAIGHT))),
        ("434", "Tabellenwegweiser", "Direction Table", lambda: board(YELLOW, *((BLACK, p) for p in (TEXT("Avora", 9.6, 4, 2.2, 9), TEXT("Musterstadt", 9.6, 8, 2.2, 9.6), TEXT("Musterdorf", 9.6, 12, 2.2, 9.6), AT(STRAIGHT, 2.8, 4, 3), AT(LEFT_90, 2.8, 8, 3), AT(RIGHT_90, 2.8, 12, 3), R(.6, 5.9, 15.4, 6.1), R(.6, 9.9, 15.4, 10.1))), rim=BLACK)),
        ("438", "Vorwegweiser", "Advance Direction Sign", lambda: board(YELLOW, (BLACK, U(AT(U(STRAIGHT, L(5, (16, 19), (30, 19)), L(5, (16, 19), (2, 19))), 8, 9.6, 8))), (BLACK, TEXT("Avora", 8, 3.4, 2.2, 10)), rim=BLACK)),
        ("440", "Vorwegweiser zur Autobahn", "Advance Motorway Sign", lambda: board(YELLOW, (BLUE, RR(11, 5, 4, 3, .3)), (WHITE, AT(MOTORWAY, 11, 5, 4.6)), (BLACK, AT(STRAIGHT_RIGHT, 5, 10, 9)), rim=BLACK)),
        ("448", "Ankündigungstafel", "Motorway Exit Ahead", lambda: board(BLUE, (WHITE, LINES(["Musterstadt", "1000 m"], 8, 8, 2.8, 13.4)))),
        ("449", "Vorwegweiser auf Autobahnen", "Motorway Advance Sign", lambda: board(BLUE, (WHITE, U(AT(STRAIGHT_RIGHT, 5, 9.6, 9), TEXT("Avora", 6, 3.2, 2, 8), TEXT("Stadt", 12, 13, 1.8, 5.4))))),
        *((f"450-5{k}", f"Ankündigungsbake {n} m", f"Exit Countdown {n} m", lambda n=n: sign("strip", WHITE, (BLUE, RR(8, 8, 2.6, 7.6, .2)), (WHITE, TEXT(str(n), 8, 2.6, 1.8, 4.4)), *((WHITE, (lambda q: lambda x, y: abs(y - q + (x - 8) * .6) < .75)(13 - 2.9 * i)) for i in range(n // 100)))) for k, n in enumerate((100, 200, 300))),
        ("453", "Entfernungstafel", "Distance Board", lambda: board(BLUE, *((WHITE, p) for y, a, b in ((4, "Avora", "12"), (8, "Musterstadt", "48"), (12, "Seehafen", "97")) for p in (TEXT(a, 5.8, y, 2, 8.6), TEXT(b, 13, y, 2, 3.4))))),
        ("454-10", "Umleitung links", "Diversion Left", lambda: pointer(True, YELLOW, BLACK, BLACK, "Umleitung")),
        ("454-20", "Umleitung rechts", "Diversion Right", lambda: pointer(False, YELLOW, BLACK, BLACK, "Umleitung")),
        ("455.1-10", "Umleitung, Vorankündigung links", "Diversion Ahead, Left", lambda: detour(AHEAD_LEFT)),
        ("455.1-11", "Umleitung, hier links", "Diversion, Left Here", lambda: detour(LEFT_90)),
        ("455.1-12", "Umleitung, links einordnen", "Diversion, Keep Left", lambda: detour(SLANT_LEFT)),
        ("455.1-20", "Umleitung, Vorankündigung rechts", "Diversion Ahead, Right", lambda: detour(AHEAD_RIGHT)),
        ("455.1-21", "Umleitung, hier rechts", "Diversion, Right Here", lambda: detour(RIGHT_90)),
        ("455.1-22", "Umleitung, rechts einordnen", "Diversion, Keep Right", lambda: detour(SLANT_RIGHT)),
        ("455.1-30", "Umleitung geradeaus", "Diversion Ahead", lambda: detour(STRAIGHT)),
        ("455.1-50", "Umleitung ohne Pfeil", "Diversion", lambda: detour()),
        ("457.1", "Umleitungsankündigung", "Diversion Announcement", lambda: detour(word="Umleitung")),
        ("457.2", "Ende der Umleitung", "End of Diversion", lambda: over(YELLOW, (BLACK, TEXT("Umleitung", 8, 8, 2.6, 13.6)), outline="panel")),
        *((f"460-{n}", f"Bedarfsumleitung {t}", f"Motorway Diversion {e}", lambda y=y: board(BLUE, (WHITE, TEXT("U", 4.6, 6.4, 5, pen=.17)), (WHITE, TEXT("22", 4.6, 12.4, 3, 6)), (WHITE, AT(y, 11.4, 8, 7)))) for n, t, e, y in (
            (10, "links voraus", "Ahead Left", AHEAD_LEFT), (11, "hier links", "Left Here", LEFT_90), (20, "rechts voraus", "Ahead Right", AHEAD_RIGHT), (21, "hier rechts", "Right Here", RIGHT_90), (30, "geradeaus", "Ahead", STRAIGHT))),
        *((f"467.1-{n}", f"Umlenkungspfeil {t}", f"Route Advice {e}", lambda y=y: board(WHITE, (ORANGE, AT(y, 8, 8, 11)), rim=BLACK)) for n, t, e, y in ((10, "links", "Left", LEFT_90), (20, "rechts", "Right", RIGHT_90), (30, "geradeaus", "Ahead", STRAIGHT))),
        ("467.2", "Umlenkungspfeil Ende", "Route Advice, End", lambda: over(WHITE, (ORANGE, AT(STRAIGHT, 8, 8, 11)), bar=BLACK)),
    ],
    "works|Bau|Works": [
        ("600-30", "Absperrschranke", "Barrier Board", lambda: sign("flat", WHITE, (RED, lambda x, y: x % 5.34 < 2.67))),
        ("605-10", "Leitbake rechts", "Marker Panel Right", lambda: marker()),
        ("605-20", "Leitbake links", "Marker Panel Left", lambda: marker(True)),
        ("605-11", "Pfeilbake rechts", "Arrow Panel Right", lambda: sign("strip", WHITE, *((RED, (lambda q: lambda x, y: abs(y - q) + (x - 8) < 1.6 and abs(y - q) + (x - 8) > -1)(c)) for c in (2.8, 8, 13.2)))),
        ("605-21", "Pfeilbake links", "Arrow Panel Left", lambda: sign("strip", WHITE, *((RED, (lambda q: lambda x, y: abs(y - q) - (x - 8) < 1.6 and abs(y - q) - (x - 8) > -1)(c)) for c in (2.8, 8, 13.2)))),
        ("610", "Leitkegel", "Traffic Cone", lambda: sign("cone", RED, (WHITE, U(R(0, 3.6, 16, 6), R(0, 8.6, 16, 11))))),
        ("615", "Fahrbare Absperrtafel", "Mobile Barrier", lambda: board(WHITE, (RED, lambda x, y: (y > 11.4 or y < 1.6) and (x + y) % 3.6 < 1.8), inset(order(F(SLANT_DOWN_RIGHT), 11), 8, 6.4, 9))),
        ("616", "Absperrtafel mit Blinkpfeil", "Mobile Barrier, Arrow Light", lambda: board(BLACK, *((YELLOW, D(x, y, .75)) for x, y in ((3, 13), (5, 11), (7, 9), (9, 7), (11, 5), (13, 3), (10.4, 3), (7.8, 3), (13, 5.6), (13, 8.2))), rim=RED)),
        *((f"625-1{k}", f"Richtungstafel rechts, {n}", f"Curve Board Right, {n}", lambda k=k: curve_board(k + 1)) for k, n in enumerate(("einfach", "mehrfach"))),
        *((f"625-2{k}", f"Richtungstafel links, {n}", f"Curve Board Left, {n}", lambda k=k: curve_board(k + 1, True)) for k, n in enumerate(("einfach", "mehrfach"))),
        ("626-10", "Leitplatte rechts", "Obstacle Panel Right", lambda: stripes("tall", left=False)),
        ("626-20", "Leitplatte links", "Obstacle Panel Left", lambda: stripes("tall", left=True)),
        ("626-30", "Leitplatte", "Obstacle Panel", lambda: sign("tall", WHITE, (RED, lambda x, y: (abs(x - 8) + y) % 3.8 < 1.9))),
        ("627-30", "Leitmal waagerecht", "Obstacle Marking", lambda: sign("flat", YELLOW, (BLACK, lambda x, y: (abs(x - 8) - y) % 3.8 < 1.9))),
        ("630-10", "Parkwarntafel, links vorbei", "Parked Vehicle Panel, Pass Left", lambda: stripes("square", left=True, width=2.8)),
        ("630-20", "Parkwarntafel, rechts vorbei", "Parked Vehicle Panel, Pass Right", lambda: stripes("square", width=2.8)),
        *((f"501-{n}", f"Überleitungstafel, {a} von {b} Streifen", f"Lane Transfer, {a} of {b} Lanes", lambda a=a, b=b: transfer(b, a)) for n, a, b in ((10, 1, 1), (11, 2, 2), (12, 3, 3), (13, 1, 2), (14, 1, 3), (15, 2, 3))),
    ],
    "extra|Zusatz|Extra": [
        ("1000-10", "Richtung links", "Direction Left", lambda: extra_sym(LEFT_90)),
        ("1000-20", "Richtung rechts", "Direction Right", lambda: extra_sym(RIGHT_90)),
        ("1000-11", "Vorankündigung links", "Ahead on the Left", lambda: extra_sym(AHEAD_LEFT)),
        ("1000-21", "Vorankündigung rechts", "Ahead on the Right", lambda: extra_sym(AHEAD_RIGHT)),
        ("1000-12", "Gehweg gegenüber benutzen, links", "Use Opposite Footpath, Left", lambda: extra_sym(U(AT(F(pedestrian), 23, 16, 24), AT(LEFT_90, 8, 16, 15)), size=7.4)),
        ("1000-22", "Gehweg gegenüber benutzen, rechts", "Use Opposite Footpath, Right", lambda: extra_sym(U(AT(pedestrian, 9, 16, 24), AT(RIGHT_90, 24, 16, 15)), size=7.4)),
        ("1000-30", "Beide Richtungen, waagerecht", "Both Directions, Horizontal", lambda: extra_sym(BOTH_WAYS, size=7.4)),
        ("1000-31", "Beide Richtungen, senkrecht", "Both Directions, Vertical", lambda: extra_sym(TWO_WAY)),
        ("1000-32", "Radverkehr kreuzt von beiden Seiten", "Cyclists from Both Sides", lambda: board(WHITE, (BLACK, AT(bicycle, 8, 3.4, 5)), (BLACK, AT(BOTH_WAYS, 8, 7, 5)), outline="extra", rim=BLACK)),
        *((f"1001-{n}", t, None, (lambda t=t: extra(t))) for n, t in ((30, "auf 800 m"), (31, "auf 3 km"), (32, "noch 800 m"), (33, "noch 3 km"))),
        *((f"1002-{n}", f"Vorfahrtstraße {t}", f"Priority Road {e}", lambda a=a: priority(a)) for n, t, e, a in (
            (10, "nach links, Kreuzung", "Left, Crossroads", ("sw", "ne")), (20, "nach rechts, Kreuzung", "Right, Crossroads", ("se", "nw")), (11, "von oben nach links, Kreuzung", "from Ahead to Left", ("nw", "se")), (21, "von oben nach rechts, Kreuzung", "from Ahead to Right", ("ne", "sw")),
            (12, "nach links, Straße rechts", "Left, Side Road Right", ("sw", "e")), (13, "nach links, Straße voraus", "Left, Side Road Ahead", ("sw", "n")), (22, "nach rechts, Straße links", "Right, Side Road Left", ("se", "w")), (23, "nach rechts, Straße voraus", "Right, Side Road Ahead", ("se", "n")),
            (14, "von oben nach links", "from Ahead to Left, Side Road", ("nw", "s")), (24, "von oben nach rechts", "from Ahead to Right, Side Road", ("ne", "s")))),
        *((n, " ".join(t), None, (lambda t=t: extra(*t))) for n, t in (
            ("1004-30", ("100 m",)), ("1004-31", ("nach 3 km",)), ("1004-32", ("STOP", "100 m")), ("1005-30", ("Reißverschluss", "erst in 200 m")), ("1006-31", ("Unfallgefahr",)),
            ("1007-30", ("Ölspur",)), ("1007-31", ("Rauch",)), ("1007-32", ("Rollsplitt",)), ("1007-33", ("Baustellen-", "ausfahrt")), ("1007-34", ("Straßen-", "schäden")), ("1007-35", ("Verschmutzte", "Fahrbahn")),
            ("1007-36", ("Spreng-", "arbeiten")), ("1007-37", ("Ausfahrt",)), ("1007-38", ("Baustellen-", "verkehr")), ("1007-39", ("Fahrbahnmar-", "kierung fehlt")), ("1007-50", ("Unfall",)), ("1007-51", ("Hochwasser",)),
            ("1007-52", ("Neuer Fahr-", "bahnbelag")), ("1007-53", ("Spurrinnen",)), ("1007-54", ("Linksabbieger",)), ("1007-55", ("Skiabfahrt", "kreuzt")), ("1007-56", ("Skiwander-", "weg kreuzt")), ("1007-57", ("Kuppe",)),
            ("1007-58", ("Polizei-", "kontrolle")), ("1007-59", ("Seitenstreifen", "endet in 200 m")), ("1007-60", ("Seitenstreifen", "nicht befahrbar")), ("1007-61", ("Nebel",)), ("1007-62", ("Zufahrt",)),
            ("1008-30", ("Vorfahrt", "geändert")), ("1008-31", ("Verkehrsführung", "geändert")), ("1008-32", ("Industriegebiet", "Schienenfahrzeuge", "haben Vorrang")), ("1008-33", ("Hafengebiet", "Schienenfahrzeuge", "haben Vorrang")), ("1008-34", ("keine Wende-", "möglichkeit")))),
        ("1006-30", "Schleudergefahr für Wohnwagengespanne", "Skidding Risk for Caravans", lambda: extra_sym(U(AT(CAR_SIDE, 23, 16, 18), AT(CARAVAN, 7, 15, 17)), size=9)),
        ("1012-31", "Ende", None, lambda: extra("Ende")),
        ("1012-30", "Anfang", None, lambda: extra("Anfang")),
        *((n, " ".join(t), None, (lambda t=t: extra(*t))) for n, t in (
            ("1012-32", ("Radfahrer", "absteigen")), ("1012-33", ("keine Mofas",)), ("1012-34", ("Grüne Welle", "bei 60 km/h")), ("1012-35", ("bei Rot", "hier halten")), ("1012-36", ("Lärmschutz",)), ("1012-37", ("Zuflussregelung",)),
            ("1012-38", ("Nebenstrecke",)), ("1012-50", ("Schule",)), ("1012-51", ("Kindergarten",)), ("1012-52", ("Altenheim",)), ("1012-53", ("Krankenhaus",)), ("1012-54", ("Seniorenheim",)),
            ("1013-50", ("Seitenstreifen", "befahren")), ("1013-51", ("Seitenstreifen", "räumen")), ("1013-52", ("Ende", "in 200 m")))),
        *((f"1014-{n}", f"Tunnelkategorie {c}", f"Tunnel Category {c}", lambda c=c: extra(c, h=5)) for n, c in ((50, "B"), (51, "C"), (52, "D"), (53, "E"))),
    ],
    "free|Frei|Exempt": [
        *((f"1010-{n}", t, e, lambda y=y: extra_sym(y, size=7.6)) for n, t, e, y in (
            (10, "Kinder dürfen hier spielen", "Children May Play Here", U(AT(pedestrian, 12, 15, 28), D(24, 26, 3))), (11, "Wintersport erlaubt", "Winter Sports Allowed", SLEDGE), (50, "Kraftwagen", "Motor Vehicles", CAR_REAR), (51, "Lkw über 3,5 t", "Lorries over 3.5 t", LORRY), (52, "Radverkehr", "Cycles", bicycle),
            (53, "Fußgänger", "Pedestrians", pedestrian), (54, "Reiter", "Horse Riders", RIDER), (55, "Viehtrieb", "Cattle", COW), (56, "Straßenbahn", "Trams", TRAM), (57, "Kraftomnibus", "Buses", BUS), (58, "Personenkraftwagen", "Passenger Cars", CAR_SIDE),
            (59, "Pkw mit Anhänger", "Cars with Trailers", CAR_TRAILER), (60, "Lkw mit Anhänger", "Lorries with Trailers", LORRY_TRAILER), (61, "Fahrzeuge bis 25 km/h", "Slow Vehicles", TRACTOR), (62, "Krafträder", "Motorcycles", MOTORBIKE), (63, "Mofas", "Mopeds", MOPED),
            (64, "Gespannfuhrwerke", "Horse-drawn Carts", CART), (65, "E-Bikes", "E-Bikes", U(AT(bicycle, 16, 20, 23), AT(PLUG, 16, 5, 9))), (66, "Elektrofahrzeuge", "Electric Vehicles", ECAR), (67, "Wohnmobile", "Motorhomes", CAMPER))),
        *((n, " ".join(t), None, (lambda t=t: extra(*t))) for n, t in (
            ("1020-30", ("Anlieger", "frei")), ("1020-31", ("Anlieger oder", "Parken frei")), ("1020-32", ("Bewohner mit", "Parkausweis Nr. 1", "frei")), ("1026-30", ("Taxi", "frei")), ("1026-31", ("Gelegenheits-", "verkehr frei")), ("1026-32", ("Linienverkehr", "frei")),
            ("1026-33", ("Einsatz-", "fahrzeuge frei")), ("1026-34", ("Kranken-", "fahrzeuge frei")), ("1026-35", ("Lieferverkehr", "frei")), ("1026-36", ("Landwirt-", "schaftlicher", "Verkehr frei")), ("1026-37", ("Forstwirt-", "schaftlicher", "Verkehr frei")),
            ("1026-38", ("Land- und", "forstwirtschaftl.", "Verkehr frei")), ("1026-39", ("Betriebs- und", "Versorgungs-", "dienst frei")), ("1026-60", ("Elektrofahrzeuge", "während des Lade-", "vorgangs frei")), ("1026-61", ("Elektrofahrzeuge", "frei")), ("1026-62", ("Gülletransport", "frei")), ("1026-63", ("E-Bikes", "frei")),
            ("1028-30", ("Baustellen-", "fahrzeuge frei")), ("1028-31", ("bis Baustelle", "frei")), ("1028-32", ("Anlieger bis", "Baustelle frei")), ("1028-33", ("Zufahrt bis", "Hafen frei")), ("1028-34", ("Fährbenutzer", "frei")))),
        ("1020-12", "Radverkehr und Anlieger frei", "Cycles and Residents Exempt", lambda: board(WHITE, (BLACK, AT(bicycle, 3.4, 3.2, 4.8)),
            (BLACK, TEXT("Anlieger", 10.5, 3.2, 2.2, 8.4)), (BLACK, TEXT("frei", 8, 7.2, 1.9)), outline="extra", rim=BLACK)),
        *((n, f"{t} frei", f"{e} Exempt", lambda y=y, n=n: extra_sym(y, "frei", wide=2 if n == "1022-14" else 1)) for n, t, e, y in (
            ("1020-11", "Schwerbehinderte mit Parkausweis", "Disabled Permit Holders", disabled), ("1020-13", "Inlineskaten", "Inline Skating", SKATER), ("1020-14", "Wintersport", "Winter Sports", SLEDGE),
            ("1022-10", "Radverkehr", "Cycles", bicycle), ("1022-11", "Mofas", "Mopeds", MOPED), ("1022-12", "Krafträder", "Motorcycles", MOTORBIKE), ("1022-13", "E-Bikes", "E-Bikes", U(AT(bicycle, 16, 20, 23), AT(PLUG, 16, 5, 9))), ("1022-14", "Radverkehr und Mofas", "Cycles and Mopeds", U(AT(bicycle, 8, 16, 28, .5), AT(MOPED, 24, 16, 28, .5))),
            ("1024-10", "Pkw", "Passenger Cars", CAR_SIDE), ("1024-11", "Pkw mit Anhänger", "Cars with Trailers", CAR_TRAILER), ("1024-12", "Lkw", "Lorries", LORRY), ("1024-13", "Lkw mit Anhänger", "Lorries with Trailers", LORRY_TRAILER), ("1024-14", "Kraftomnibus", "Buses", BUS), ("1024-15", "Schienenbahn", "Trains", TRAIN),
            ("1024-16", "Straßenbahn", "Trams", TRAM), ("1024-17", "Fahrzeuge bis 25 km/h", "Slow Vehicles", TRACTOR), ("1024-18", "Gespannfuhrwerke", "Horse-drawn Carts", CART), ("1024-19", "Wohnmobile", "Motorhomes", CAMPER), ("1024-20", "Elektrofahrzeuge", "Electric Vehicles", ECAR))),
        *((f"1031-5{k}", f"Freie Fahrt mit Plakette {t}", f"Badge {e} Exempt", lambda c=c: board(WHITE, *((q, D(8 + (i - (len(c) - 1) / 2) * 4.4, 3.4, 1.8)) for i, (q, _) in enumerate(c)), *((BLACK, TEXT(str(d), 8 + (i - (len(c) - 1) / 2) * 4.4, 3.4, 1.8)) for i, (_, d) in enumerate(c)), (BLACK, TEXT("frei", 8, 7.2, 1.9)), outline="extra", rim=BLACK))
          for k, t, e, c in ((0, "rot, gelb, grün", "Red, Yellow, Green", ((RED, 2), (YELLOW, 3), (GREEN, 4))), (1, "gelb, grün", "Yellow, Green", ((YELLOW, 3), (GREEN, 4))), (2, "grün", "Green", ((GREEN, 4),)))),
    ],
    "time|Zeit|Time": [
        *((n, " ".join(t), None, (lambda t=t: extra(*t))) for n, t in (
            ("1040-30", ("16-18 h",)), ("1040-31", ("8-11 h", "16-18 h")), ("1040-34", ("ab 1.3., 7 h",)), ("1040-35", ("Lärmschutz", "22-6 h")), ("1040-36", ("Schulweg", "7-16 h")),
            ("1042-30", ("werktags",)), ("1042-31", ("werktags", "18-19 h")), ("1042-33", ("Mo-Fr", "16-18 h")), ("1042-34", ("Di, Do, Fr", "16-18 h")), ("1042-36", ("Schulbus", "Mo-Fr 7-16 h")), ("1042-37", ("Parken Sa und", "So erlaubt")), ("1042-38", ("werktags außer", "samstags")),
            ("1042-50", ("Straßen-", "reinigung", "Mo 8-10 h")), ("1042-51", ("Sa und So",)), ("1042-52", ("Sa, So und", "an Feiertagen")), ("1042-53", ("Schulweg", "Mo-Fr 7-16 h")), ("1044-30", ("Bewohner mit", "Parkausweis Nr. 1")))),
        ("1040-32", "Parkscheibe 2 Stunden", "Parking Disc 2 Hours", lambda: board(WHITE, (BLUE, RR(4.2, 4.7, 2.7, 2.9, .3)), (WHITE, D(4.2, 5, 1.9)), (BLUE, L(.5, (4.2, 3.7), (4.2, 5), (5.2, 5.6))), (BLACK, LINES(["2 Std."], 11, 4.7, 2.4, 7)), outline="extra", rim=BLACK)),
        ("1042-35", "an Sonn- und Feiertagen", None, lambda: extra("Sonn- und", "Feiertage")),
        ("1044-10", "Nur Schwerbehinderte", "Disabled Drivers Only", lambda: extra_sym(disabled, size=7.6)),
        ("1044-11", "Schwerbehinderte mit Parkausweis", "Disabled Permit Holders Only", lambda: extra_sym(disabled, "mit Parkaus-", "weis Nr. 1")),
        ("1048-14", "Nur Sattelkraftfahrzeuge", "Articulated Lorries Only", lambda: extra_sym(ARTICULATED, size=8)),
        ("1048-18", "Nur Schienenbahn", "Trains Only", lambda: extra_sym(TRAIN, size=7.6)),
        ("1049-13", "Nur Lkw, Bus und Pkw mit Anhänger", "Lorries, Buses, Cars with Trailers", lambda: board(WHITE, *((BLACK, AT(s, x, y, 4)) for s, x, y in ((LORRY, 4.6, 2.9), (BUS, 11.4, 2.9), (CAR_TRAILER, 8, 6.6))), outline="extra", rim=BLACK)),
        *((n, " ".join(t), None, (lambda t=t: extra(*t))) for n, t in (
            ("1050-30", ("Taxi",)), ("1050-31", ("5 Taxen",)), ("1050-32", ("Elektrofahrzeuge", "während des", "Ladevorgangs")), ("1050-33", ("Elektro-", "fahrzeuge")), ("1053-30", ("Parken in", "gekennzeichneten", "Flächen erlaubt")), ("1053-31", ("mit", "Parkschein")), ("1053-32", ("gebühren-", "pflichtig")),
            ("1053-33", ("7,5 t",)), ("1053-37", ("12 t",)), ("1053-34", ("auf dem", "Seitenstreifen")), ("1053-36", ("Durchgangs-", "verkehr")), ("1060-31", ("Haltverbot auch auf", "dem Seitenstreifen")), ("1060-33", ("2,8 t",)))),
        ("1052-30", "Streckenverbot für Gefahrgut", "Dangerous Goods Route", lambda: board(WHITE, (ORANGE, AT(LORRY, 8, 4.7, 7.4)), outline="extra", rim=BLACK)),
        ("1052-31", "Streckenverbot für wassergefährdende Ladung", "Water-polluting Loads Route", lambda: board(WHITE, (ORANGE, AT(LORRY, 8, 3.8, 6)), (BLUE, AT(WATER, 8, 5.6, 6.4)), outline="extra", rim=BLACK)),
        ("1053-35", "bei Nässe", "When Wet", lambda: board(WHITE, (BLACK, AT(CAR_REAR, 8, 3.6, 5.2)), (BLACK, L(.4, (4, 1.4), (3.2, 3.6))), (BLACK, L(.4, (12.6, 1.4), (11.8, 3.6))), (BLACK, L(.4, (2.6, 2.6), (2, 4.2))), (BLACK, AT(WATER, 8, 5.2, 8)), outline="extra", rim=BLACK)),
        ("1053-38", "Querparken", "Perpendicular Parking", lambda: extra_sym(U(*(AT(TURN(CAR_SIDE, 90), x, 16, 15) for x in (5, 16, 27))), size=8)),
        ("1053-39", "Schrägparken", "Angled Parking", lambda: extra_sym(U(*(AT(TURN(CAR_SIDE, 50), x, 16, 14) for x in (5, 16, 27))), size=8)),
        ("1060-32", "Auch Bus und Pkw mit Anhänger", "Also Buses and Cars with Trailers", lambda: extra_sym(U(AT(BUS, 16, 8, 15), AT(CAR_TRAILER, 16, 24, 15)), size=8)),
    ],
}


def sign_id(number):
    return "z" + number.replace(".", "_").replace("-", "_")


SIGNS = [(sign_id(n), c.split("|")[0], n, de, en, make) for c, rows in CATALOG.items() for n, de, en, make in rows]
assert len({s[0] for s in SIGNS}) == len(SIGNS), [s[0] for s in SIGNS if [t[0] for t in SIGNS].count(s[0]) > 1]


def write_sign(index):
    """Runs in a worker process: the texture of one sign; gives its outline."""
    name, *_, make = SIGNS[index]
    outline, at = make()
    write_png(OUT / "sign" / f"{name}.png", paint(at, grain=3, size=128, mottle=2))
    return outline


def write_models(outlines):
    """One template per outline, hanging free and on a pole; each sign only swaps the face texture."""
    (MODELS / "sign").mkdir(exist_ok=True)
    for o in sorted(set(outlines)):
        m = panel("sign/z101", f"sign/back_{o}", OUTLINES[o])
        m.write(f"road_sign_{o}")
        m.on_pole().write(f"road_sign_{o}_pole")
    for (name, *_), o in zip(SIGNS, outlines):
        for end in ("", "_pole"):
            (MODELS / "sign" / f"{name}{end}.json").write_text(json.dumps({"parent": f"avoraroads:block/custom/road_sign_{o}{end}", "textures": {
                "sign_z101": f"avoraroads:block/sign/{name}"}}, indent=1) + "\n", encoding="utf-8", newline="\n")


def write_enum():
    cats = [c.split("|") for c in CATALOG]
    rows = ",\n".join(f'    {i.upper()}(Category.{c.upper()}, "{n}", "{en or de}", "{de}")' for i, c, n, de, en, _ in SIGNS)
    (ROOT / "src/main/java/io/github/avoracore/avoraroads/traffic/RoadSign.java").write_text(f'''// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.traffic;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/** German road signs. Generated by tools/gen_signs.py: change the catalogue there, not this file. */
public enum RoadSign implements StringRepresentable {{
{rows};

    /** Tab of the sign menu. */
    public enum Category {{
{(","+chr(10)).join(f'        {c.upper()}("{en}", "{de}")' for c, de, en in cats)};

        public final String id = name().toLowerCase(Locale.ROOT);
        public final String nameEn;
        public final String nameDe;

        Category(String nameEn, String nameDe) {{
            this.nameEn = nameEn;
            this.nameDe = nameDe;
        }}
    }}

    public final Category category;
    /** Official number, e.g. 274-30. */
    public final String number;
    public final String nameEn;
    public final String nameDe;
    private final String id = name().toLowerCase(Locale.ROOT);

    RoadSign(Category category, String number, String nameEn, String nameDe) {{
        this.category = category;
        this.number = number;
        this.nameEn = nameEn;
        this.nameDe = nameDe;
    }}

    @Override
    public String getSerializedName() {{
        return id;
    }}
}}
''', encoding="utf-8", newline="\n")


def write_test_stand():
    """A street to the north of the player with every sign on its walls and the other blocks at its end."""
    slots, left = [], {-1: 0, 1: 0}
    titles = []
    for cat in CATALOG:
        signs = [s for s in SIGNS if s[1] == cat.split("|")[0]]
        side = min(left, key=lambda s: left[s])  # each group goes to the shorter wall
        titles.append((side, left[side], cat.split("|")[1]))
        for i, s in enumerate(signs):
            slots.append((side, left[side] + 1 + i // 5, 4 - i % 5, s[0]))
        left[side] += 2 + (len(signs) + 4) // 5
    end = max(left.values()) + 3
    out = ["# Generated by tools/gen_signs.py. Clears the area north of the player: 13 wide, %d long." % (end + 10)]
    far = end + 10
    for y in range(0, 7):  # strict: otherwise the wall signs of an older stand drop as items
        out.append(f"fill ~-6 ~{y} ~-{far} ~6 ~{y} ~-1 air strict")
    out += [f"fill ~-6 ~-1 ~-{far} ~6 ~-1 ~-1 avoraroads:concrete_slab", f"fill ~-3 ~-1 ~-{far} ~3 ~-1 ~-1 avoraroads:asphalt",
            f'fill ~0 ~-1 ~-{end} ~0 ~-1 ~-1 avoraroads:asphalt[marked=true]{{marking:{{pattern:"dashed_line",color:"white",rotation:0}}}}']
    for side in (-1, 1):
        out.append(f"fill ~{side * 6} ~0 ~-{end} ~{side * 6} ~5 ~-1 light_gray_concrete")
        for z in range(3, end, 6):
            out.append(f"setblock ~{side * 6} ~6 ~-{z} avoraroads:street_lamp")
    for side, k, title in titles:
        out.append(f"setblock ~{side * 5} ~2 ~-{k + 2} oak_wall_sign[facing={'east' if side < 0 else 'west'}]" + f'{{front_text:{{messages:["","{title}","",""]}}}}')
    for side, k, y, name in slots:
        out.append(f"setblock ~{side * 5} ~{y} ~-{k + 2} avoraroads:road_sign[facing={'east' if side < 0 else 'west'},sign={name}]")
    # the other blocks
    z = end + 3
    for x, block in zip((-5, -3, -1, 1), ("tar_still", "road_factory", "compactor", "decor_workbench")):
        out.append(f"setblock ~{x} ~0 ~-{z + 5} avoraroads:{block}[facing=south]")
    for x, block in ((3, "bollard"), (4, "delineator_post[facing=south]"), (5, "signal_controller[facing=south]")):
        out.append(f"setblock ~{x} ~0 ~-{z + 5} avoraroads:{block}")
    out += [f"fill ~-5 ~0 ~-{z + 7} ~-1 ~0 ~-{z + 7} avoraroads:guard_rail[east=true,west=true]", f"fill ~1 ~0 ~-{z + 7} ~5 ~0 ~-{z + 7} avoraroads:road_fence[east=true,west=true]"]
    for x, y, part in ((-4, 3, "traffic_signal[facing=south]"), (-4, 1, "crossing_signal[facing=south]"), (4, 3, "road_sign[facing=south,sign=z306]"), (4, 2, "road_sign[facing=south,sign=z1002_10]")):
        out.append(f"setblock ~{x} ~{y} ~-{z} avoraroads:{part}")
    for x in (-4, 4):
        for y in range(4):
            out.append(f"setblock ~{x} ~{y} ~-{z + 1} avoraroads:pole")
    path = ROOT / "src/main/resources/data/avoraroads/function/teststand.mcfunction"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text("\n".join(out) + "\n", encoding="utf-8", newline="\n")


def main():
    with ProcessPoolExecutor() as pool:
        outlines = list(pool.map(write_sign, range(len(SIGNS)), chunksize=4))
    for name in sorted(set(outlines)):
        shape = OUTLINES[name]
        write_png(OUT / "sign" / f"back_{name}.png", paint(back_of(lambda x, y, s=shape: s(x, y) or None), size=128))
    write_models(outlines)
    write_enum()
    write_test_stand()
    print(f"wrote {len(SIGNS)} signs in {len(CATALOG)} groups")


if __name__ == "__main__":
    main()

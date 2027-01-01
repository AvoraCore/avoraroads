# Copyright (c) 2026 AvoraCore. All Rights Reserved.
"""Writes the block models of machines, decoration and traffic parts with their textures and the item icons.

Deterministic, standard library only. Units are Minecraft pixels, 16 per block. Machines and decoration
face north, traffic parts face south (the blockstates turn them, see ModModels).

Usage: python tools/gen_models.py
"""
import json
import math
from pathlib import Path

from gen_textures import GLYPHS, OUT, ROAD, bow, disc, pedestrian, shade, soft_noise, stroke, write_png

MODELS = Path(__file__).resolve().parent.parent / "src/main/resources/assets/avoraroads/models/block/custom"
AXES = {"x": 0, "y": 1, "z": 2}


# --- model kit
class Model:
    def __init__(self, particle, display=None):
        self.textures = {"particle": ref(particle)}
        self.elements = []
        self.display = display

    def box(self, a, b, tex, faces="north south east west up down", fit=False, rot=None, glow=0):
        """tex: one texture, or {face: texture} with "*" for the others; fit stretches it over each face."""
        assert all(-16 <= p <= q <= 32 for p, q in zip(a, b)), (a, b)
        out = {}
        for f in faces.split():
            t = tex.get(f, tex.get("*")) if isinstance(tex, dict) else tex
            if t is None:
                continue
            self.textures[t.replace(":", "_").replace("/", "_")] = ref(t)
            uv = [0, 0, 16, 16] if fit else auto_uv(f, a, b)
            out[f] = {"uv": [round(v, 3) for v in uv], "texture": "#" + t.replace(":", "_").replace("/", "_")}
        e = {"from": [round(v, 3) for v in a], "to": [round(v, 3) for v in b], "faces": out}
        if rot:
            e["rotation"] = {"origin": rot[0], "axis": rot[1], "angle": rot[2]}
        if glow:
            e["light_emission"] = glow
        self.elements.append(e)
        return self

    def tube(self, axis, centre, width, lo, hi, tex, glow=0):
        """Octagonal pipe: two opposite faces per box, four boxes turned by 0 or 45 degrees."""
        k, (u, v) = AXES[axis], [i for i in range(3) if i != AXES[axis]]
        side = width * (math.sqrt(2) - 1) / 2
        names = [("west", "east"), ("down", "up"), ("north", "south")]
        origin = [0, 0, 0]
        origin[u], origin[v], origin[k] = centre[0], centre[1], 8
        for i, (long, short, angle) in enumerate(((u, v, 0), (v, u, 0), (u, v, 45), (v, u, 45))):
            a, b = [0, 0, 0], [0, 0, 0]
            a[long], b[long] = origin[long] - width / 2, origin[long] + width / 2
            a[short], b[short] = origin[short] - side, origin[short] + side
            # end caps overlap, so each lies a hair deeper than the last
            a[k], b[k] = lo + i * 0.01, hi - i * 0.01
            self.box(a, b, tex, " ".join(names[long] + names[k]), rot=(origin, axis, angle) if angle else None, glow=glow)
        return self

    def on_pole(self):
        """Copy moved from the block edge to the pole (2 px thick) in the middle of the block behind.

        One bracket around the middle: the only spot every pole has, upright, level or ending there."""
        m = Model("signal_housing", self.display)
        m.textures, m.elements = dict(self.textures), json.loads(json.dumps(self.elements))
        for e in m.elements:
            for p in (e["from"], e["to"], e.get("rotation", {}).get("origin", [0, 0, 0])):
                p[2] = round(p[2] - 7, 3)
        return m.box((6.6, 6.6, -9.4), (9.4, 9.4, -6.9), "steel_dark")

    def write(self, name):
        data = {"parent": "minecraft:block/block", "textures": self.textures, "elements": self.elements}
        if self.display:
            data["display"] = self.display
        MODELS.mkdir(parents=True, exist_ok=True)
        (MODELS / f"{name}.json").write_text(json.dumps(data, indent=1) + "\n", encoding="utf-8", newline="\n")


def ref(tex):
    return tex if ":" in tex else f"avoraroads:block/{tex}"


def auto_uv(face, a, b):
    """Vanilla's position-based UV, moved (or squeezed) into 0..16 for parts that leave the block."""
    (x1, y1, z1), (x2, y2, z2) = a, b
    u1, v1, u2, v2 = {"down": (x1, 16 - z2, x2, 16 - z1), "up": (x1, z1, x2, z2),
                      "north": (16 - x2, 16 - y2, 16 - x1, 16 - y1), "south": (x1, 16 - y2, x2, 16 - y1),
                      "west": (z1, 16 - y2, z2, 16 - y1), "east": (16 - z2, 16 - y2, 16 - z1, 16 - y1)}[face]

    def into(p, q):
        if q - p >= 16:
            return 0, 16
        move = -p if p < 0 else 16 - q if q > 16 else 0
        return p + move, q + move

    (u1, u2), (v1, v2) = into(u1, u2), into(v1, v2)
    return u1, v1, u2, v2


# --- models
def gui(rx, ry, scale=0.625, up=0):
    return {"gui": {"rotation": [rx, ry, 0], "translation": [0, up, 0], "scale": [scale] * 3}}


def tar_still():
    m = Model("machine_side")
    m.box((0.5, 0, 0.5), (15.5, 6, 15.5), {"up": "machine_top", "*": "machine_side"})
    m.box((2.5, 0.8, 0.1), (13.5, 5.6, 0.5), {"north": "tar_still_front", "*": "steel_dark"}, fit=True)
    for i in range(3):
        m.box((4.5, 1.7 + i * 1.1, 0.04), (11.5, 2.2 + i * 1.1, 0.1), "fire", "north", glow=15)
    m.tube("y", (8, 8), 13, 6, 12, "copper")
    m.tube("y", (8, 8), 13.6, 6.6, 7.4, "steel_dark").tube("y", (8, 8), 13.6, 10.6, 11.4, "steel_dark")
    m.tube("y", (8, 8), 10.5, 12, 13.2, "copper").tube("y", (8, 8), 6, 13.2, 14.2, "copper")
    m.tube("y", (8, 8), 2.4, 14.2, 15.9, "galvanized_metal")
    m.tube("x", (14.9, 8), 1.6, 8, 15.7, "galvanized_metal").tube("y", (14.9, 8), 1.6, 6, 15.6, "galvanized_metal")
    m.tube("y", (2.2, 13.8), 2.6, 6, 15.4, "steel_dark").tube("y", (2.2, 13.8), 3.4, 15.2, 16, "steel_dark")
    m.box((6.3, 7.5, 0.9), (9.7, 10.9, 1.7), {"north": "gauge", "*": "steel_dark"}, fit=True)
    return m


def road_factory():
    m = Model("machine_side")
    m.box((0, 0, 1), (16, 2, 16), "steel_dark")
    m.box((1, 2, 3), (15, 9, 15.5), {"up": "machine_top", "*": "machine_side"})
    m.box((8.6, 3.2, 2.5), (14.2, 8, 3), {"north": "road_factory_front", "*": "steel_dark"}, fit=True)
    # output belt
    m.box((2, 2, 0), (2.7, 4.4, 3), "hazard").box((7.3, 2, 0), (8, 4.4, 3), "hazard")
    m.box((2.7, 2, 0.4), (7.3, 3.8, 3), "rubber")
    m.box((2.4, 4.2, 2.9), (7.6, 7.6, 3), "rubber", "north")
    m.box((2, 7.4, 1.8), (8, 8, 3), "steel_dark")
    for side in (0.6, 15):
        m.box((side, 3.5, 5), (side + 0.4, 7.5, 13.5), {"west": "vent", "east": "vent", "*": "steel_dark"}, fit=True)
    # hopper, filled with chippings
    for y0, y1, d in ((9, 11, 4), (11, 13.2, 2.5), (13.2, 15.2, 1.2), (15.2, 16, 0.6)):
        t, e = "hazard" if d < 1 else "machine_side", 16 - d
        m.box((d, y0, d), (e, y1, d + 1.2), t).box((d, y0, e - 1.2), (e, y1, e), t)
        m.box((d, y0, d + 1.2), (d + 1.2, y1, e - 1.2), t).box((e - 1.2, y0, d + 1.2), (e, y1, e - 1.2), t)
    m.box((2.2, 13.6, 2.2), (13.8, 14.4, 13.8), "chippings", "up")
    m.box((4.5, 14.4, 5), (11, 15, 11.5), "chippings", "up north south east west")
    return m


def compactor():
    m = Model("machine_side")
    m.box((0.2, 0, 0.2), (15.8, 3, 15.8), {"up": "machine_top", "*": "machine_side"})
    m.box((1, 0.8, 0), (15, 2.2, 0.2), "hazard").box((1, 0.8, 15.8), (15, 2.2, 16), "hazard")
    m.box((2.6, 3, 2.6), (13.4, 3.8, 13.4), "steel_dark")
    m.box((3.6, 3.8, 3.6), (12.4, 5.2, 12.4), "dark_asphalt")
    for x in (2, 14):
        for z in (2, 14):
            m.tube("y", (x, z), 2, 3, 12, "galvanized_metal").tube("y", (x, z), 3, 3, 3.8, "steel_dark")
    m.box((3, 6.6, 3), (13, 8, 13), {"up": "machine_top", "down": "steel_dark", "*": "hazard"})
    m.tube("y", (8, 8), 6, 8, 9, "steel_dark").tube("y", (8, 8), 4, 9, 12, "galvanized_metal")
    m.box((0.4, 12, 0.4), (15.6, 16, 15.6), {"up": "machine_top", "*": "machine_side"})
    m.box((3.5, 12.5, 0), (12.5, 15.5, 0.4), {"north": "compactor_front", "*": "steel_dark"}, fit=True)
    return m


def decor_workbench():
    m = Model("machine_side")
    m.box((1, 0.6, 2), (7.6, 11, 15), {"*": "machine_side"})
    m.box((1.3, 0.9, 1.6), (7.3, 10.7, 2), {"north": "decor_workbench_front", "*": "steel_dark"}, fit=True)
    for x, z in ((1.2, 2.4), (6, 2.4), (1.2, 13.2), (6, 13.2)):
        m.box((x, 0, z), (x + 1.4, 0.6, z + 1.4), "rubber")
    for z in (2, 13.4):
        m.box((13.4, 0, z), (15, 11, z + 1.6), "steel_dark")
    m.box((7.6, 3, 2.6), (13.6, 3.8, 14.6), "machine_top")
    m.box((8.6, 3.8, 5), (12.6, 6.4, 11), "wood")
    m.box((0, 11, 0.5), (16, 12.6, 16), "wood").box((0, 11.2, 0.1), (16, 12.4, 0.5), "steel_dark")
    # vice, tool rail and a small bollard as work piece
    m.box((10.4, 12.6, 1.6), (13.6, 13.4, 5), "steel_dark").box((10.2, 13.4, 1.4), (13.8, 15.2, 2.4), "vice")
    m.box((10.2, 13.4, 3.4), (13.8, 15.2, 5), "vice").tube("z", (12, 14), 0.8, 0.2, 3.4, "galvanized_metal")
    m.box((11, 13.8, 0.2), (13, 14.2, 0.5), "galvanized_metal")
    m.box((0.6, 12.6, 15), (15.4, 16, 15.6), "steel_dark")
    m.box((2, 13, 14.6), (2.6, 15, 15), "wood").box((1.4, 15, 14.4), (3.2, 15.7, 15), "galvanized_metal")
    m.box((4.6, 13, 14.6), (5.1, 15.8, 15), "galvanized_metal").box((7, 13.6, 14.6), (7.5, 15.8, 15), "wood")
    m.box((7.1, 12.8, 14.7), (7.4, 13.6, 14.9), "galvanized_metal")
    m.tube("y", (4.6, 7), 2, 12.6, 13, "steel_dark").tube("y", (4.6, 7), 1.5, 13, 15.6, "bollard")
    return m


def bollard():
    m = Model("bollard").tube("y", (8, 8), 7, 0, 0.8, "steel_dark").tube("y", (8, 8), 5.4, 0.8, 12.6, "bollard")
    return m.tube("y", (8, 8), 6, 12.6, 13.4, "steel_dark").tube("y", (8, 8), 4.2, 13.4, 14, "steel_dark")


def delineator():
    m = Model("delineator").box((6.2, 0, 6.8), (9.8, 15, 9.2), "delineator", "north south east west")
    m.box((6, 0, 6.6), (10, 0.6, 9.4), "steel_dark")
    m.box((6.2, 15, 6.8), (9.8, 15.4, 9.2), "delineator_cap").box((6.7, 15.4, 7.2), (9.3, 16, 8.8), "delineator_cap")
    m.box((7.2, 11.4, 6.6), (8.8, 13.8, 6.8), "reflector", "north east west up down", glow=4)
    return m.box((7.4, 12.9, 9.2), (8.6, 14.1, 9.35), "reflector_white").box((7.4, 11.2, 9.2), (8.6, 12.4, 9.35), "reflector_white")


def guard_post(m):
    m.box((7, 0, 7), (9, 12, 7.5), "galvanized_metal").box((7, 0, 8.5), (9, 12, 9), "galvanized_metal")
    m.box((7.7, 0, 7.5), (8.3, 11.9, 8.5), "galvanized_metal")
    return m.box((6.6, 6, 7.2), (9.4, 9, 8.8), "steel_dark")


def guard_beam(m, z1):
    """W-profile on both sides."""
    for a, b, c in ((5.2, 6, 6.6), (10, 10.8, 9.4)):
        for y0, y1 in ((5, 6.8), (8.2, 10)):
            m.box((a, y0 + 0.3, 0), (b, y1 - 0.3, z1), "galvanized_metal")
            m.box((min(a, c) + (0.4 if c < 8 else 0), y0, 0), (max(b, c) - (0 if c < 8 else 0.4), y1, z1), "galvanized_metal")
        m.box((min(b, c), 6.8, 0), (max(a, c), 8.2, z1), "galvanized_metal")
    return m


def fence_post(m):
    return m.tube("y", (8, 8), 2, 0, 15.4, "galvanized_metal").tube("y", (8, 8), 2.6, 15.4, 16, "steel_dark")


def fence_panel(m, z1):
    m.tube("z", (8, 15), 1, 0, z1, "galvanized_metal").tube("z", (8, 1.2), 1, 0, z1, "galvanized_metal")
    return m.box((8, 1.2, 0), (8, 15, z1), "fence_mesh", "east west")


def street_lamp():
    m = Model("galvanized_metal").tube("y", (8, 8), 2, 0, 9.6, "galvanized_metal").tube("y", (8, 8), 3.4, 9, 10, "steel_dark")
    m.tube("y", (8, 8), 7, 10, 10.6, "steel_dark").tube("y", (8, 8), 6, 10.6, 13, "lamp_light", glow=15)
    for x, z in ((5, 5), (10.4, 5), (5, 10.4), (10.4, 10.4)):
        m.box((x, 10.6, z), (x + 0.6, 13, z + 0.6), "steel_dark", "north south east west")
    m.tube("y", (8, 8), 8.4, 13, 13.6, "steel_dark").tube("y", (8, 8), 5.4, 13.6, 14.3, "steel_dark")
    return m.tube("y", (8, 8), 1.6, 14.3, 15.2, "galvanized_metal")


def limb(m, a, b, width, tex, x=8):
    """Straight square bar between two (z, y) points in the plane at x."""
    (z1, y1), (z2, y2) = a, b
    length, w = math.hypot(z2 - z1, y2 - y1), width / 2
    return m.box((x - w, y1, z1 - w), (x + w, y1 + length, z1 + w), tex, rot=((x, y1, z1), "x", round(math.degrees(math.atan2(z2 - z1, y2 - y1)), 2)))


def mast_base():
    m = Model("galvanized_metal").tube("y", (8, 8), 6, 0, 0.8, "steel_dark").tube("y", (8, 8), 4.4, 0.8, 11, "galvanized_metal")
    m.tube("y", (8, 8), 3.2, 11, 12.2, "steel_dark").tube("y", (8, 8), 2, 12.2, 16, "galvanized_metal")
    return m.box((7.1, 3, 5.6), (8.9, 8, 5.9), "steel_dark")


def mast_lamp(sides):
    """Bent arm with a flat LED head, reaching out to the north (and south)."""
    m = Model("galvanized_metal", gui(20, 60, 0.42, -3)).tube("y", (8, 8), 2, 0, 6, "galvanized_metal").tube("y", (8, 8), 2.8, 5, 6.4, "steel_dark")
    bend = [(8, 6), (7.2, 11), (4.4, 15), (0.4, 17.2), (-4, 18.2)]
    for s in sides:
        def at(z):
            return 8 + (z - 8) * s
        for (za, ya), (zb, yb) in zip(bend, bend[1:]):
            limb(m, (at(za), ya), (at(zb), yb), 1.7, "galvanized_metal")

        def part(x0, y0, z0, x1, y1, z1, tex, faces="north south east west up down", glow=0):
            m.box((x0, y0, min(at(z0), at(z1))), (x1, y1, max(at(z0), at(z1))), tex, faces, glow=glow)
        part(6.6, 17.2, -5.6, 9.4, 19.2, -3.2, "steel_dark")
        part(5.2, 17.8, -14.6, 10.8, 18.8, -5.2, "steel_dark")
        part(6, 18.8, -13, 10, 19.4, -6, "galvanized_metal")
        part(5.8, 17.7, -14, 10.2, 17.7, -6, "lamp_light", "down", 15)
    return m


# --- road parts (RoadPart.java), own shapes after everyday street furniture
def steel_bollard():
    m = Model("galvanized_metal").tube("y", (8, 8), 5, 0, 0.6, "steel_dark").tube("y", (8, 8), 3.8, 0.6, 13.2, "galvanized_metal")
    return m.tube("y", (8, 8), 3.9, 10.2, 11.6, "reflector_white").tube("y", (8, 8), 3, 13.2, 14, "galvanized_metal")


def safety_bollard():
    return Model("hazard").tube("y", (8, 8), 6, 0, 0.6, "steel_dark").tube("y", (8, 8), 5, 0.6, 15.2, "hazard").tube("y", (8, 8), 4, 15.2, 16, "plain_yellow")


def stone_bollard():
    m = Model("rough_concrete").box((4, 0, 4), (12, 1.5, 12), "rough_concrete").tube("y", (8, 8), 6.6, 1.5, 8, "rough_concrete")
    return m.tube("y", (8, 8), 7.4, 8, 9.4, "rough_concrete").tube("y", (8, 8), 6, 9.4, 10.4, "rough_concrete").tube("y", (8, 8), 3.6, 10.4, 11, "rough_concrete")


def cast_iron_bollard():
    m = Model("cast_iron").tube("y", (8, 8), 6, 0, 1.6, "cast_iron").tube("y", (8, 8), 4.6, 1.6, 2.8, "cast_iron").tube("y", (8, 8), 3.2, 2.8, 11, "cast_iron")
    m.tube("y", (8, 8), 4.2, 6.4, 7.2, "cast_iron").tube("y", (8, 8), 4.4, 11, 12, "cast_iron").tube("y", (8, 8), 2.4, 12, 12.8, "cast_iron")
    return m.tube("y", (8, 8), 3.6, 12.8, 14.8, "cast_iron").tube("y", (8, 8), 2, 14.8, 15.5, "cast_iron")


def lane_post():
    m = Model("plain_orange").tube("y", (8, 8), 6, 0, 0.8, "steel_dark").tube("y", (8, 8), 3.4, 0.8, 12.6, "plain_orange").tube("y", (8, 8), 2.4, 12.6, 13, "plain_orange")
    return m.tube("y", (8, 8), 3.6, 6, 7.6, "reflector_white").tube("y", (8, 8), 3.6, 9.2, 10.8, "reflector_white")


def island_beacon():
    m = Model("plain_yellow").box((4.6, 0, 5.4), (11.4, 0.8, 10.6), "steel_dark").box((5, 0.8, 5.8), (11, 15.2, 10.2), "plain_yellow")
    m.box((5.6, 15.2, 6.2), (10.4, 16, 9.8), "plain_yellow")
    m.box((5.2, 8.6, 5.7), (10.8, 14.2, 5.7), "keep_right", "north", fit=True, glow=12)
    for y in (2, 4.4):
        m.box((5.4, y, 5.7), (10.6, y + 1.2, 5.75), "reflector_white", "north up down", glow=6)
    return m


def traffic_cone():
    m = Model("plain_orange").box((3.6, 0, 3.6), (12.4, 0.8, 12.4), "rubber")
    for i, width in enumerate((6, 5.2, 4.4, 3.6, 2.8, 2)):
        m.tube("y", (8, 8), width, 0.8 + i * 1.8, 2.6 + i * 1.8, "reflector_white" if i in (2, 4) else "plain_orange")
    return m


def barricade():
    m = Model("barrier_stripes")
    for x in (2, 13):
        m.box((x, 0, 5.2), (x + 1, 0.9, 10.8), "rubber").box((x, 0.9, 7.5), (x + 1, 15, 8.5), "galvanized_metal")
    m.box((0, 10.4, 6.9), (16, 13.6, 7.5), {"north": "barrier_stripes", "south": "barrier_stripes", "*": "plain_white"})
    m.box((0, 4.4, 6.9), (16, 6.8, 7.5), {"north": "barrier_stripes", "south": "barrier_stripes", "*": "plain_white"})
    return m.tube("y", (2.5, 8), 1.6, 15, 16, "lens_yellow_on", glow=10).tube("y", (13.5, 8), 1.6, 15, 16, "lens_yellow_on", glow=10)


def concrete_barrier(tex):
    """Stepped profile; the feet leave a gap for rain water."""
    m = Model(tex)
    m.box((0, 0, 3), (5.4, 1, 13), tex).box((10.6, 0, 3), (16, 1, 13), tex).box((0, 1, 3), (16, 2.8, 13), tex)
    m.box((0, 2.8, 4.2), (16, 5, 11.8), tex, "north south east west up").box((0, 5, 5.6), (16, 14.4, 10.4), tex, "north south east west up")
    return m.box((0, 14.4, 6), (16, 15, 10), tex, "north south east west up")


def water_barrier(tex):
    m = Model(tex).box((0, 0, 3.6), (4.6, 1.2, 12.4), tex).box((11.4, 0, 3.6), (16, 1.2, 12.4), tex).box((0.3, 1.2, 3.6), (15.7, 5, 12.4), tex)
    m.box((0.3, 5, 5), (15.7, 12.4, 11), tex).box((0.3, 12.4, 5.8), (15.7, 13, 10.2), tex)
    for x in (4, 9):
        m.box((x, 6.6, 4.8), (x + 3, 10.4, 5), "reflector_white", "north east west up down").box((x, 6.6, 11), (x + 3, 10.4, 11.2), "reflector_white", "south east west up down")
    return m.tube("y", (8, 8), 1.8, 13, 13.5, "steel_dark").box((0, 6.5, 7.4), (0.3, 11, 8.6), "steel_dark").box((15.7, 6.5, 7.4), (16, 11, 8.6), "steel_dark")


def speed_bump():
    m = Model("rubber")
    for i in range(4):
        tex = "plain_yellow" if i % 2 else "rubber"
        m.box((i * 4, 0, 3), (i * 4 + 4, 0.6, 13), tex).box((i * 4, 0.6, 4.4), (i * 4 + 4, 1.1, 11.6), tex, "north south east west up")
        m.box((i * 4, 1.1, 6), (i * 4 + 4, 1.6, 10), tex, "north south east west up")
    return m


def concrete_bump():
    m = Model("rough_concrete").box((0, 0, 1), (16, 0.6, 15), "rough_concrete").box((0, 0.6, 2.6), (16, 1.3, 13.4), "rough_concrete", "north south east west up")
    m.box((0, 1.3, 4.4), (16, 2, 11.6), "rough_concrete", "north south east west up")
    for x in (1.5, 6.5, 11.5):
        m.box((x, 0.62, 1.3), (x + 3, 0.62, 2.5), "plain_white", "up").box((x, 0.62, 13.5), (x + 3, 0.62, 14.7), "plain_white", "up")
    return m


def lane_divider(tex):
    m = Model(tex).box((0, 0, 5.5), (16, 1, 10.5), tex).box((0, 1, 6.4), (16, 2, 9.6), tex, "north south east west up").box((0, 2, 7.2), (16, 2.6, 8.8), tex, "north south east west up")
    for x in (1.5, 12.5):
        m.box((x, 1.1, 6.2), (x + 2, 1.8, 6.4), "reflector_white", "north east west up").box((x, 1.1, 9.6), (x + 2, 1.8, 9.8), "reflector_white", "south east west up")
    return m


def road_stud(lens):
    m = Model("steel_dark", gui(30, 45, 1.3, 4)).box((5.6, 0, 6.4), (10.4, 0.5, 9.6), "steel_dark").box((6, 0.5, 6.8), (10, 1, 9.2), "steel_dark")
    m.box((6.4, 0.25, 6.2), (9.6, 0.9, 6.8), lens, "north east west up", glow=9)
    return m.box((6.4, 0.25, 9.2), (9.6, 0.9, 9.8), lens, "south east west up", glow=9)


def manhole():
    """Lid with raised studs and two lifting holes in an iron ring, set in a concrete collar."""
    m = Model("rough_concrete", gui(40, 45, 0.7, 3)).box((1, 0, 1), (15, 0.6, 15), "rough_concrete")
    m.tube("y", (8, 8), 12.8, 0.6, 1.2, "iron_worn").tube("y", (8, 8), 11.4, 1, 1.25, "cast_iron")
    for i in range(-2, 3):
        for k in range(-2, 3):
            x, z = 8 + i * 2, 8 + k * 2
            if abs(i) == 2 and k == 0:
                m.box((x - 0.7, 1.2, z - 0.4), (x + 0.7, 1.28, z + 0.4), "plain_black", "up")
            elif abs(i) + abs(k) < 4:
                m.box((x - 0.6, 1.2, z - 0.6), (x + 0.6, 1.5, z + 0.6), "iron_worn", "north south east west up")
    return m


def frame(m, x0, z0, x1, z1, width, height, tex):
    """Four bars around an opening."""
    m.box((x0, 0, z0), (x1, height, z0 + width), tex).box((x0, 0, z1 - width), (x1, height, z1), tex)
    return m.box((x0, 0, z0 + width), (x0 + width, height, z1 - width), tex).box((x1 - width, 0, z0 + width), (x1, height, z1 - width), tex)


def storm_drain():
    """Bars over an open shaft, set in a concrete collar."""
    m = Model("rough_concrete", gui(40, 45, 0.7, 3)).box((3, 0.05, 3), (13, 0.05, 13), "plain_black", "up")
    frame(frame(m, 1, 1, 15, 15, 2, 1, "rough_concrete"), 3, 3, 13, 13, 0.7, 1.3, "iron_worn")
    for i in range(5):
        m.box((4.6 + i * 1.5, 0.5, 3.7), (5.4 + i * 1.5, 1.3, 12.3), "iron_worn")
    return m.box((3.7, 0.4, 7.6), (12.3, 1.2, 8.4), "iron_worn")


def channel_drain():
    """Gutter between two concrete edges; pieces in a row join up."""
    m = Model("rough_concrete", gui(40, 45, 0.7, 3)).box((0, 0.05, 5.4), (16, 0.05, 10.6), "plain_black", "up")
    for z0, z1, height, tex in ((4, 5.4, 1, "rough_concrete"), (10.6, 12, 1, "rough_concrete"), (5.4, 6, 1.3, "iron_worn"), (10, 10.6, 1.3, "iron_worn")):
        m.box((0, 0, z0), (16, height, z1), tex)
    for i in range(8):
        m.box((i * 2 + 0.6, 0.5, 6), (i * 2 + 1.4, 1.3, 10), "iron_worn")
    return m


def walkway_grating():
    m = Model("grating").box((0, 0.9, 0), (16, 0.9, 16), "grating", "up down")
    for lo, hi in (((0, 0, 0), (16, 1, 0.8)), ((0, 0, 15.2), (16, 1, 16)), ((0, 0, 0.8), (0.8, 1, 15.2)), ((15.2, 0, 0.8), (16, 1, 15.2))):
        m.box(lo, hi, "plain_yellow")
    return m


def railing_post(m):
    return m.tube("y", (8, 8), 1.6, 0, 14.6, "galvanized_metal").tube("y", (8, 8), 3, 0, 0.6, "steel_dark").tube("y", (8, 8), 2, 14.6, 15.2, "steel_dark")


def railing_side(m, z1):
    m.tube("z", (8, 14), 1.2, 0, z1, "galvanized_metal").tube("z", (8, 3), 0.8, 0, z1, "galvanized_metal")
    for i in range(int(z1 / 2)):
        m.box((7.7, 3, i * 2 + 0.7), (8.3, 14, i * 2 + 1.3), "galvanized_metal", "north south east west")
    return m


def noise_post(m):
    """Square, so it fits walls in both directions; a hair lower than the wall running over it."""
    return m.box((6.4, 0, 6.4), (9.6, 15.98, 9.6), "steel_dark")


def noise_side(m, z1):
    return m.box((7, 2, 0), (9, 16, z1), "noise_panel").box((7, 0, 0), (9, 2, z1), "rough_concrete")


def glass_side(m, z1):
    """One clear pane between two rails, no edges at the block borders."""
    m.box((7.8, 2.6, 0), (8.2, 15.2, z1), "clear_glass", "east west").box((7, 0, 0), (9, 2, z1), "rough_concrete")
    return m.box((7.4, 2, 0), (8.6, 2.6, z1), "steel_dark").box((7.4, 15.2, 0), (8.6, 16, z1), "steel_dark")


DIRECTIONS = {"down": ("y", -1), "up": ("y", 1), "north": ("z", -1), "south": ("z", 1), "west": ("x", -1), "east": ("x", 1)}


def pole_arm(m, direction, solid):
    axis, sign = DIRECTIONS[direction]

    def along(lo, hi):  # distances from the block edge
        return (lo, hi) if sign < 0 else (16 - hi, 16 - lo)
    m.tube(axis, (8, 8), 2, *along(0, 8.41), "galvanized_metal")
    if solid:
        m.tube(axis, (8, 8), 5, *along(0, 0.8), "steel_dark").tube(axis, (8, 8), 3, *along(0.8, 1.6), "galvanized_metal")
        for u in (6.6, 9.4):
            for v in (6.6, 9.4):
                k, (i, j) = AXES[axis], [n for n in range(3) if n != AXES[axis]]
                a, b = [0, 0, 0], [0, 0, 0]
                a[i], a[j], b[i], b[j] = u - 0.3, v - 0.3, u + 0.3, v + 0.3
                a[k], b[k] = along(0.8, 1.2)
                m.box(a, b, "galvanized_metal")
    return m


def lamp(m, y, size, z, tex, on, visor):
    s = size / 2
    m.box((8 - s, y - s, z), (8 + s, y + s, z), f"{tex}_{'on' if on else 'off'}", "south", fit=True, glow=15 if on else 0)
    m.box((8 - s - 0.2, y + s - 0.1, z - 0.1), (8 + s + 0.2, y + s + 0.2, z + visor), "signal_housing")
    for x in (8 - s - 0.2, 8 + s - 0.1):
        m.box((x, y - 0.4, z - 0.1), (x + 0.3, y + s - 0.1, z + visor * 0.7), "signal_housing")


def traffic_signal(light):
    m = Model("signal_housing", gui(10, 30, 0.95))
    m.tube("z", (8, 8), 2, 0, 1.2, "galvanized_metal").box((7, 2.4, .7), (9, 13.6, 1.2), "galvanized_metal")
    m.box((5.2, 0.1, 1.2), (10.8, 15.9, 3.4), "signal_housing")
    for i, colour in enumerate(("green", "yellow", "red")):
        y = 2.8 + 5.2 * i
        m.box((5.4, y - 2.4, 3.4), (10.6, y + 2.4, 3.6), "signal_housing")
        lamp(m, y, 4.2, 3.62, f"lens_{colour}", colour == {"go": "green", "caution": "yellow"}.get(light, "red"), 2.3)
    return m


def crossing_signal(light):
    m = Model("signal_housing", gui(10, 30, 1.4))
    m.tube("z", (8, 8), 2, 0, 0.6, "galvanized_metal").box((6, 4, 0.6), (10, 12, 1.9), "signal_housing")
    lamp(m, 6, 3.2, 1.92, "lens_walk", light == "go", 1)
    lamp(m, 9.9, 3.2, 1.92, "lens_wait", light != "go", 1)
    return m


def signal_controller():
    m = Model("cabinet", gui(30, 45, 0.45, -2))
    m.box((1, 0, 0), (15, 2, 7.8), "concrete_slab").box((1.6, 2, 0.4), (14.4, 20, 6.8), {"east": "cabinet_side", "west": "cabinet_side", "*": "cabinet"})
    m.box((2.2, 3, 6.8), (13.8, 19.2, 7.3), {"south": "cabinet_door", "*": "cabinet"}, fit=True)
    m.box((11.7, 10, 7.3), (12.3, 13, 7.9), "steel_dark")
    for y in (4.6, 16.4):
        m.box((1.9, y, 6.8), (2.3, y + 1.4, 7.5), "steel_dark")
    return m.box((0.9, 20, 0), (15.1, 20.9, 7.9), "cabinet").box((1.8, 20.9, 0.6), (14.2, 21.6, 7), "cabinet")


def outline(shape, tolerance=0.15):
    """Corner points of a flat shape (star-shaped around its middle), as few as the tolerance allows."""
    dots = [(x / 4, y / 4) for x in range(65) for y in range(65) if shape(x / 4, y / 4)]
    cx, cy = ((min(d[i] for d in dots) + max(d[i] for d in dots)) / 2 for i in (0, 1))
    ring = []
    for i in range(360):
        c, s = math.cos(math.radians(i)), math.sin(math.radians(i))
        r = 12.0
        while not (0 <= cx + r * c <= 16 and 0 <= cy + r * s <= 16 and shape(cx + r * c, cy + r * s)):
            r -= 0.02
        ring.append((cx + r * c, cy + r * s))

    def simplify(pts):
        (x1, y1), (x2, y2) = pts[0], pts[-1]
        far, k = max((abs((x2 - x1) * (y - y1) - (y2 - y1) * (x - x1)) / math.hypot(x2 - x1, y2 - y1), i) for i, (x, y) in enumerate(pts))
        return simplify(pts[:k + 1])[:-1] + simplify(pts[k:]) if far > tolerance else [pts[0], pts[-1]]
    start = max(range(360), key=lambda i: math.hypot(ring[i][0] - cx, ring[i][1] - cy))
    ring = ring[start:] + ring[:start + 1]
    return simplify(ring[:181])[:-1] + simplify(ring[180:])[:-1]


SIGN_BACK, SIGN_FRONT = 0.4, 1.4
SIGN_GLOW = 10  # stands in for reflective sheeting: readable at night, lights nothing up


def sign(face, back, shape):
    """Panel 1 px thick: front, back and one strip per edge of its outline."""
    flat = {"gui": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.95] * 3}}
    m = Model(back, flat)
    m.box((0, 0, SIGN_FRONT), (16, 16, SIGN_FRONT), face, "south", glow=SIGN_GLOW).box((0, 0, SIGN_BACK), (16, 16, SIGN_BACK), back, "north")
    m.box((6, 7.2, 0), (10, 8.8, SIGN_BACK), "steel_dark", "south east west up down")
    pts = outline(shape)
    for (x1, y1), (x2, y2) in zip(pts, pts[1:] + pts[:1]):
        x, y, half = (x1 + x2) / 2, 16 - (y1 + y2) / 2, math.hypot(x2 - x1, y2 - y1) / 2
        # the ring runs clockwise as seen on the texture, so the outside lies to its left
        angle = -math.degrees(math.atan2(y2 - y1, x2 - x1))
        m.box((x - half, y, SIGN_BACK), (x + half, y, SIGN_FRONT), "galvanized_metal", "up", rot=((x, y, 0), "z", round(angle, 2)))
    return m


# --- textures
def paint(colour_at, grain=5, size=64, mottle=4):
    """colour_at(x, y) in 0..16 units gives a colour (with alpha for glass) or None (transparent); some grain keeps it from looking flat."""
    step = ROAD // size
    n8, n64 = soft_noise("model", 8), soft_noise("model", 64)
    rows, clear = [], False
    for y in range(size):
        row = []
        for x in range(size):
            c = colour_at((x + 0.5) * 16 / size, (y + 0.5) * 16 / size)
            clear |= c is None or len(c) > 3
            row.append(c and (*shade(c[:3], n8[y * step][x * step] * mottle + n64[y * step][x * step] * grain), c[3] if len(c) > 3 else 255))
        rows.append(row)
    return [[(0, 0, 0, 0) if c is None else c for c in row] if clear else [c[:3] for c in row] for row in rows]


def plate(x, y, x0, y0, x1, y1, colour, edge=0.35, depth=26):
    """Raised plate lit from the top left, None outside."""
    if not (x0 <= x < x1 and y0 <= y < y1):
        return None
    if x - x0 < edge or y - y0 < edge:
        return shade(colour, depth)
    return shade(colour, -depth) if x1 - x < edge or y1 - y < edge else colour


def rivet(x, y, points, colour):
    for px, py in points:
        d = math.hypot(x - px, y - py)
        if d < 0.42:
            return shade(colour, 30 - 45 * ((x - px) + (y - py) + 0.4))
        if d < 0.62:
            return shade(colour, -30)
    return None


def label(word, x0, y0, x1, y1, pen, gap):
    """Lettering with an even pen width."""
    w = (x1 - x0 - gap * (len(word) - 1)) / len(word)
    lines = [[(x0 + i * (w + gap) + px * w, y0 + py * (y1 - y0)) for px, py in pts] for i, c in enumerate(word) for pts in GLYPHS[c]]
    return lambda x, y: x0 - pen <= x <= x1 + pen and y0 - pen <= y <= y1 + pen and any(stroke(x, y, pts, pen) for pts in lines)


STEEL, DARK, PANEL = (163, 168, 173), (58, 61, 67), (92, 112, 122)
WHITE, RED, BLACK, YELLOW = (236, 236, 232), (188, 28, 30), (24, 24, 26), (240, 190, 32)
CORNERS = [(1.5, 1.5), (14.5, 1.5), (1.5, 14.5), (14.5, 14.5)]


def galvanized(x, y):
    """Zinc spangle: angular patches of slightly different brightness."""
    i, j = int(x * 0.9 + math.sin(y * 1.3)), int(y * 0.7 + math.sin(x * 1.7))
    return shade(STEEL, (i * 7919 + j * 104729) % 17 - 8)


def machine_side(x, y):
    return rivet(x, y, CORNERS + [(8, 1.5), (8, 14.5)], PANEL) or plate(x, y, 0, 0, 16, 16, PANEL, 0.3, 20)


def machine_top(x, y):
    """Tread plate."""
    u, v = x % 2, y % 2
    a, b = ((u - 0.5) + (v - 0.5), (u - 0.5) - (v - 0.5)) if (int(x / 2) + int(y / 2)) % 2 else ((u - 1.2) - (v - 1), (u - 1.2) + (v - 1))
    return shade((108, 113, 119), 28 if abs(a) < 0.9 and abs(b) < 0.28 else -14 if abs(a) < 1.1 and abs(b - 0.35) < 0.25 else 0)


def hazard(x, y):
    return YELLOW if (x + y) % 4 < 2 else BLACK


def vent(x, y):
    p = plate(x, y, 0, 0, 16, 16, PANEL, 0.6, 20)
    return shade(PANEL, -60 + int(y % 2.6 * 45)) if 1.5 < x < 14.5 and 1.6 < y < 14.6 else p


def still_front(x, y):
    return rivet(x, y, CORNERS, DARK) or (BLACK if 2.6 < x < 13.4 and 2.6 < y < 13.6 else plate(x, y, 0, 0, 16, 16, shade(DARK, 16), 0.5))


def fire(x, y):
    return (255, int(130 + 60 * math.sin(x * 1.9) + 30 * math.sin(x * 4.1)), 36)


def gauge(x, y):
    d = math.hypot(x - 8, y - 8)
    if d > 7.6:
        return DARK
    if d > 6.2:
        return shade(STEEL, 20 - (x + y - 16) * 5)
    if stroke(x, y, [(8, 8), (11, 4.6)], 1) or d < 1:
        return RED
    a = math.degrees(math.atan2(y - 8, x - 8)) % 45
    return BLACK if d > 4.6 and (a < 7 or a > 38) and y < 11 else WHITE


def panel_factory(x, y):
    for px, c in ((3.5, (60, 190, 80)), (6.5, YELLOW), (9.5, RED)):
        if disc(x, y, px, 12.4, 1.1):
            return shade(c, 40 if disc(x, y, px - 0.3, 12.1, 0.4) else 0)
    if 2 < x < 14 and 2 < y < 9:
        on = y > 8.2 - (2 + 2.4 * abs(math.sin(int(x / 1.5) * 1.7))) and x % 1.5 > 0.35 and 2.6 < x < 13.4 and y < 8.2
        return (90, 220, 130) if on else (18, 38, 32)
    return (YELLOW if disc(x, y, 12.6, 12.4, 0.9) else None) or plate(x, y, 0, 0, 16, 16, shade(DARK, 22), 0.5)


def panel_compactor(x, y):
    """Three times as wide as high."""
    if 1 < x < 8.4 and 3 < y < 13:
        lines = label("16", 3.6, 5, 6, 11, 0.7, 0.9)
        return (255, 170, 60) if lines(x, y) else (40, 24, 14)
    for px, c in ((10.4, (60, 190, 80)), (13.2, RED)):
        if abs(x - px) < 0.8 and abs(y - 8) < 2.4:
            return shade(c, 30 if y < 7 else 0)
    return plate(x, y, 0, 0, 16, 16, shade(DARK, 22), 0.3)


def drawers(x, y):
    i = int(y / 4)
    if i > 3 or not 0.5 < y % 4 < 3.7 or not 0.6 < x < 15.4:
        return shade(DARK, -10)
    if 5 < x < 11 and 1.2 < y % 4 < 1.9:
        return shade(STEEL, 20)
    return plate(x, y % 4, 0.6, 0.5, 15.4, 3.7, (176, 62, 44), 0.3)


def wood(x, y):
    board = int(y / 4)
    if y % 4 < 0.25 or abs(x - (board * 7 + 3) % 16) < 0.12:
        return (92, 64, 38)
    return shade((166, 124, 78), 12 * math.sin(y * 7 + 1.5 * math.sin(x * 0.7 + board * 2)) + board * 5 - 8)


def bollard_skin(x, y):
    """White reflective bands on red, with a worn foot."""
    if 2.6 < y % 6.2 < 5:
        return shade(WHITE, -10 if (x * 2 + y * 2) % 1 < 0.2 or (x * 2 - y * 2) % 1 < 0.2 else 4)
    return shade((186, 34, 32), -16 if y > 14 else 0)


def delineator_skin(x, y):
    """White post with the slanted black band."""
    return BLACK if 1.6 < y + (x - 8) * 0.25 < 5.4 else WHITE


def weathered(x, y):
    """Concrete with rain streaks, moss at the foot and a crack."""
    if stroke(x, y, [(4, 0), (5, 3), (4.2, 6), (6, 9), (5.6, 12)], 0.2):
        return (74, 72, 68)
    if y > 13 + 1.6 * math.sin(x * 1.1) + 0.8 * math.sin(x * 3.7):
        return shade((92, 104, 66), 10 * math.sin(x * 9 + y * 7))
    return shade((146, 142, 134), -20 * max(0, math.sin(x * 2.3) * math.sin(x * 0.9 + 1)) - y * 0.8)


def keep_right(x, y):
    """White arrow down to the right on a blue disc."""
    d = math.hypot(x - 8, y - 8)
    if d > 7.8:
        return None
    if d > 7.2 or stroke(x, y, [(4.6, 4.6), (10.6, 10.6)], 1.9) or stroke(x, y, [(11.4, 5.8), (11.4, 11.4), (5.8, 11.4)], 1.9):
        return WHITE
    return (22, 78, 168)


def reflector(colour):
    return lambda x, y: shade(colour, 34 if (x + y) % 1 < 0.35 or (x - y) % 1 < 0.35 else 0)


def lamp_glass(x, y):
    return shade((255, 240, 204), -18 if x % 2 < 0.3 else 0)


def mesh(x, y):
    """Diamond wire mesh, cutout."""
    a, b = (x + y) % 2, (x - y) % 2
    return shade(STEEL, 14 if a < 0.3 else -14) if a < 0.3 or b < 0.3 else None


def tar(name, sheen):
    def at(x, y):
        n = soft_noise(name, 8)[int(y * 8)][int(x * 8)] + soft_noise(name, 16)[int(y * 8)][int(x * 8)] * 0.5
        return shade((24, 21, 19), max(0, 1 - abs(n) * 5) * sheen)
    return at


def lens(colour, on):
    def at(x, y):
        d = math.hypot(x - 8, y - 8)
        if d > 7.7:
            return shade(BLACK, 6)
        if d > 7:
            return shade(DARK, 10)
        grid = 14 if x % 1.6 < 0.4 or y % 1.6 < 0.4 else 0
        if on:
            return shade(colour, 90 * max(0, 1 - d / 5) + grid)
        return shade(tuple(c * 0.24 + 10 for c in colour), grid * 0.6 + (30 if disc(x, y, 5.4, 5, 1.3) else 0))
    return at


def standing(x, y):
    return (disc(x, y, 16, 5, 2.9) or stroke(x, y, [(16, 11), (16, 18)], 6) or stroke(x, y, [(12, 10.5), (10.5, 18)], 2.4)
            or stroke(x, y, [(20, 10.5), (21.5, 18)], 2.4) or stroke(x, y, [(14.2, 18), (14.2, 28)], 3) or stroke(x, y, [(17.8, 18), (17.8, 28)], 3))


def person(shape, colour, on):
    def at(x, y):
        if shape(x * 2, y * 2):
            return shade(colour, 26) if on else tuple(c * 0.25 + 12 for c in colour)
        return shade(BLACK, 8 if min(x, y, 16 - x, 16 - y) < 0.6 else -8)
    return at


def cabinet(x, y):
    return (166, 170, 164)


def cabinet_side(x, y):
    grille = 3 < x < 13 and (1.6 < y < 4.4 or 11.6 < y < 14.4)
    return shade((166, 170, 164), -70 if y % 0.9 < 0.4 else 12) if grille else (166, 170, 164)


def cabinet_door(x, y):
    """Warning triangle and maintenance label."""
    base = (174, 178, 172)
    if 5 < x < 11 and 3 < y < 7.2:
        k = (y - 3) / 4.2
        if abs(x - 8) < 3 * k:
            bolt = stroke(x, y, [(8.4, 4.4), (7.6, 5.7), (8.5, 5.7), (7.8, 6.8)], 0.42)
            return BLACK if bolt or abs(x - 8) > 3 * k - 0.45 or y > 6.85 else YELLOW
    if 4 < x < 9 and 11.4 < y < 13.6:
        return (70, 74, 78) if 0.5 < (y - 11.4) % 0.7 and 4.4 < x < 8.4 else WHITE
    return plate(x, y, 0, 0, 16, 16, base, 0.28, 34)


def octagon(x, y, r):
    u, v = abs(x - 8), abs(y - 8)
    return u <= r and v <= r and u + v <= r * math.sqrt(2)


STOP = label("STOP", 2.6, 5.4, 13.4, 10.6, 1.05, 1.5)


def sign_stop(x, y):
    if not octagon(x, y, 7.9):
        return None
    return WHITE if not octagon(x, y, 7.2) or STOP(x, y) else RED


def sign_donotenter(x, y):
    d = math.hypot(x - 8, y - 8)
    return None if d > 7.8 else WHITE if d > 7.2 or (abs(x - 8) < 5.4 and abs(y - 8) < 1.5) else RED


def sign_speedlimit(x, y, word=None):
    d = math.hypot(x - 8, y - 8)
    return None if d > 7.8 else WHITE if d > 7.4 else RED if d > 5.9 else BLACK if word and word(x, y) else WHITE


def rounded(x, y, w, h, r=1):
    return math.hypot(max(0, abs(x - 8) - w + r), max(0, abs(y - 8) - h + r)) <= r


def sign_route(x, y, word=None):
    if not rounded(x, y, 7.4, 4.6):
        return None
    return BLACK if (rounded(x, y, 6.9, 4.1, 0.7) and not rounded(x, y, 6.4, 3.6, 0.5)) or (word and word(x, y)) else YELLOW


def back_of(shape):
    return lambda x, y: shape(16 - x, y) and galvanized(x, y)


TEXTURES = {
    "galvanized_metal": galvanized,
    "steel_dark": lambda x, y: DARK,
    "machine_side": machine_side,
    "machine_top": machine_top,
    "copper": lambda x, y: shade((178, 104, 66), 10 * math.sin(y * 3) - (26 if x % 5.33 < 0.25 else 0)),
    "rubber": lambda x, y: shade((34, 34, 36), 12 if y % 2 < 0.4 else 0),
    "vice": lambda x, y: (52, 92, 140),
    "hazard": hazard,
    "vent": vent,
    "fire": fire,
    "gauge": gauge,
    "wood": wood,
    "tar_still_front": still_front,
    "road_factory_front": panel_factory,
    "compactor_front": panel_compactor,
    "decor_workbench_front": drawers,
    "bollard": bollard_skin,
    "delineator": delineator_skin,
    "delineator_cap": lambda x, y: WHITE,
    "reflector": reflector((236, 120, 24)),
    "reflector_white": reflector((206, 212, 220)),
    "lamp_light": lamp_glass,
    "fence_mesh": mesh,
    "tar_still": tar("tar_still", 34),
    "tar_flowing": tar("tar_flowing", 48),
    "plain_yellow": lambda x, y: YELLOW,
    "plain_orange": lambda x, y: (232, 98, 22),
    "plain_white": lambda x, y: WHITE,
    "plain_red": lambda x, y: (196, 38, 34),
    "plain_black": lambda x, y: (12, 12, 13),
    "cast_iron": lambda x, y: shade((44, 46, 50), 6 * math.sin(x * 5) * math.sin(y * 4)),
    "reflector_yellow": reflector((236, 184, 24)),
    "reflector_red": reflector((206, 30, 28)),
    "reflector_green": reflector((34, 168, 74)),
    "reflector_blue": reflector((36, 92, 206)),
    "barrier_stripes": lambda x, y: (196, 38, 34) if (x + y) % 8 < 4 else WHITE,
    "weathered_concrete": weathered,
    "keep_right": keep_right,
    "grating": lambda x, y: YELLOW if x % 2 < 0.45 or y % 4 < 0.45 else None,
    "iron_worn": lambda x, y: shade((104, 101, 96), 7 * math.sin(x * 4) * math.sin(y * 5)),
    "clear_glass": lambda x, y: (196, 222, 226, 64),
    "noise_panel": lambda x, y: shade((74, 112, 88), -46 if math.hypot(x % 1 - 0.5, y % 1 - 0.5) < 0.25 and 0.6 < y % 8 < 7.4 else -26 if y % 8 < 0.3 else 0),
    "signal_housing": lambda x, y: (40, 44, 44),
    "cabinet": cabinet,
    "cabinet_side": cabinet_side,
    "cabinet_door": cabinet_door,
    "sign_stop": sign_stop,
    "sign_donotenter": sign_donotenter,
    "sign_speedlimit": sign_speedlimit,
    "sign_speedlimit_icon": lambda x, y: sign_speedlimit(x, y, label("50", 4.7, 5.2, 11.3, 10.8, 1.3, 1.9)),
    "sign_route": sign_route,
    "sign_route_icon": lambda x, y: sign_route(x, y, label("1", 7, 5.4, 9, 10.6, 1.3, 0)),
    "sign_back_stop": back_of(sign_stop),
    "sign_back_round": back_of(sign_speedlimit),
    "sign_back_route": back_of(sign_route),
}
for _on in (True, False):
    _s = "on" if _on else "off"
    for _n, _c in (("red", (232, 34, 28)), ("yellow", (250, 180, 24)), ("green", (24, 200, 96))):
        TEXTURES[f"lens_{_n}_{_s}"] = lens(_c, _on)
    TEXTURES[f"lens_wait_{_s}"] = person(standing, (228, 40, 32), _on)
    TEXTURES[f"lens_walk_{_s}"] = person(pedestrian, (30, 200, 98), _on)


# --- item icons
def rod(x, y, a, b, width, colour):
    """Shaded round bar from a to b."""
    if not stroke(x, y, [a, b], width):
        return None
    side = ((x - a[0]) * (b[1] - a[1]) - (y - a[1]) * (b[0] - a[0])) / math.hypot(b[0] - a[0], b[1] - a[1])
    return shade(colour, side / width * 70)


def icon_paint_roller(x, y):
    return (rod(x, y, (5.2, 4.8), (10.8, 1.9 + 1.2), 4, WHITE) or rod(x, y, (1.6, 14.4), (5.4, 10.6), 2.2, (176, 54, 40))
            or rod(x, y, (5.6, 10.4), (8.2, 8.4), 0.9, STEEL) or rod(x, y, (8.2, 8.4), (13.6, 6.2), 0.9, STEEL)
            or rod(x, y, (13.6, 6.2), (13.2, 2.4), 0.9, STEEL) or rod(x, y, (13.2, 2.4), (11, 3), 0.9, STEEL))


def icon_tar_bucket(x, y):
    if ((x - 8) / 5.2) ** 2 + ((y - 5) / 1.7) ** 2 <= 1:
        return shade(BLACK, 46) if ((x - 6.4) / 1.8) ** 2 + ((y - 4.6) / 0.5) ** 2 < 1 else (26, 23, 21)
    if ((x - 8) / 6) ** 2 + ((y - 5) / 2.3) ** 2 <= 1:
        return shade(STEEL, 30)
    if stroke(x, y, [(10.6, 5), (10.6, 9.4)], 1.5):
        return (26, 23, 21)
    half = 6 - (y - 5) * 0.17
    if 5 <= y and abs(x - 8) <= half and y <= 13.4 + 1.6 * math.sqrt(max(0, 1 - ((x - 8) / half) ** 2)):
        return shade(STEEL, -(x - 6) * 9 - (24 if 8.8 < y - 0.12 * abs(x - 8) < 9.4 else 0))
    return shade(STEEL, -20) if stroke(x, y, bow(8, 5, 6, 4.4, 180, 360), 0.7) else None


def icon_road_fragment(x, y):
    """Three broken asphalt lumps."""
    for cx, cy, r, turn in ((6, 10.6, 4.4, 0.4), (11.4, 11.6, 3.2, 1.3), (9.6, 5.8, 3.4, 2.2)):
        a, d = math.atan2(y - cy, x - cx) + turn, math.hypot(x - cx, y - cy)
        edge = r / math.cos((a % (math.pi / 3)) - math.pi / 6) * 0.93
        if d <= edge:
            top = (y - cy) < -r * 0.12 + 0.35 * (x - cx) * math.sin(turn)
            stone = soft_noise("fragment", 64)[int(y * 8)][int(x * 8)] > 0.55
            return shade((74, 74, 77) if top else (46, 46, 49), 44 if stone else 14 if d > edge - 0.35 and top else 0)
    return None


def icon_diagonal_road(x, y):
    """Block split along its diagonal, seen from above."""
    if not (1 <= x < 15 and 1 <= y < 15):
        return None
    if abs(x - y) < 0.5:
        return WHITE
    base = (54, 54, 57) if x < y else (160, 158, 152)
    return shade(base, soft_noise("diagonal", 64)[int(y * 8)][int(x * 8)] * 16 + (24 if min(x, y) < 1.5 else -24 if max(x, y) > 14.5 else 0))


def icon_road_planner(x, y):
    """Plan sheet with a curved road between two points."""
    for cx, cy in ((4.2, 12), (11.8, 4)):
        if math.hypot(x - cx, y - cy) < 1.3:
            return (76, 175, 80)
    road = [(4.2, 12), (4.6, 9.4), (6.4, 8.2), (9.6, 7.8), (11.4, 6.6), (11.8, 4)]
    if stroke(x, y, road, 0.5):
        return WHITE
    if stroke(x, y, road, 3):
        return (54, 54, 57)
    if not (1.5 <= x < 14.5 and 1.5 <= y < 14.5):
        return None
    edge = min(x - 1.5, y - 1.5, 14.5 - x, 14.5 - y) < 0.5
    return (30, 66, 122) if edge else (92, 138, 198) if x % 2 < 0.25 or y % 2 < 0.25 else (52, 98, 164)


ICONS = {"paint_roller": icon_paint_roller, "tar_bucket": icon_tar_bucket,
         "road_planner": icon_road_planner,
         "road_fragment": icon_road_fragment, "diagonal_road": icon_diagonal_road}


def main():
    metal = "galvanized_metal"
    models = {
        "tar_still": tar_still(), "road_factory": road_factory(), "compactor": compactor(), "decor_workbench": decor_workbench(),
        "bollard": bollard(), "delineator_post": delineator(), "street_lamp": street_lamp(),
        "lamp_post": Model(metal).tube("y", (8, 8), 2, 0, 16, metal),
        "guard_rail_post": guard_post(Model(metal)), "guard_rail_side": guard_beam(Model(metal), 8),
        "guard_rail_inventory": guard_beam(guard_post(Model(metal)), 16),
        "road_fence_post": fence_post(Model(metal)), "road_fence_side": fence_panel(Model(metal), 8),
        "road_fence_inventory": fence_panel(fence_post(Model(metal)), 16),
        "pole_none": Model(metal).box((7.3, 7.3, 7.3), (8.7, 8.7, 8.7), metal),
        "pole_inventory": pole_arm(pole_arm(Model(metal), "down", True), "up", False),
        "signal_controller": signal_controller(),
        "sign_stop": sign("sign_stop", "sign_back_stop", sign_stop),
        "sign_donotenter": sign("sign_donotenter", "sign_back_round", sign_donotenter),
        "sign_speedlimit": sign("sign_speedlimit", "sign_back_round", sign_speedlimit),
        "sign_speedlimit_inventory": sign("sign_speedlimit_icon", "sign_back_round", sign_speedlimit),
        "sign_route": sign("sign_route", "sign_back_route", sign_route),
        "sign_route_inventory": sign("sign_route_icon", "sign_back_route", sign_route),
    }
    models |= {
        "mast_base": mast_base(), "mast_lamp": mast_lamp((1,)), "double_mast_lamp": mast_lamp((1, -1)),
        "steel_bollard": steel_bollard(), "safety_bollard": safety_bollard(), "stone_bollard": stone_bollard(),
        "cast_iron_bollard": cast_iron_bollard(), "lane_post": lane_post(), "island_beacon": island_beacon(),
        "traffic_cone": traffic_cone(), "barricade": barricade(),
        "concrete_barrier": concrete_barrier("rough_concrete"), "weathered_barrier": concrete_barrier("weathered_concrete"),
        "red_water_barrier": water_barrier("plain_red"), "white_water_barrier": water_barrier("plain_white"),
        "speed_bump": speed_bump(), "concrete_bump": concrete_bump(),
        "yellow_lane_divider": lane_divider("plain_yellow"), "white_lane_divider": lane_divider("plain_white"),
        "manhole_cover": manhole(), "storm_drain": storm_drain(), "channel_drain": channel_drain(),
        "walkway_grating": walkway_grating(),
        "railing_post": railing_post(Model(metal)), "railing_side": railing_side(Model(metal), 8),
        "railing_inventory": railing_side(railing_post(Model(metal)), 16),
    }
    for colour in ("white", "yellow", "red", "green", "blue"):
        models[f"{colour}_road_stud"] = road_stud(f"reflector_{colour}")
    for name, side in (("noise_barrier", noise_side), ("glass_noise_barrier", glass_side)):
        models |= {f"{name}_post": noise_post(Model("steel_dark")), f"{name}_side": side(Model("steel_dark"), 8),
                   f"{name}_inventory": side(noise_post(Model("steel_dark")), 16)}
    for d in DIRECTIONS:
        models[f"pole_{d}"] = pole_arm(Model(metal), d, False)
        models[f"pole_{d}_solid"] = pole_arm(Model(metal), d, True)
    for light in ("unlinked", "go", "caution", "stop"):
        models[f"traffic_signal_{light}"] = traffic_signal(light)
        models[f"crossing_signal_{light}"] = crossing_signal(light)
    for name, m in list(models.items()):
        if name.startswith(("traffic_signal", "crossing_", "signal_", "sign_")) and not name.endswith("_inventory"):
            models[f"{name}_pole"] = m.on_pole()
    for name, m in models.items():
        m.write(name)
    for name, at in TEXTURES.items():
        write_png(OUT / f"{name}.png", paint(at, size=128 if name.startswith(("sign_s", "sign_d", "sign_r")) else 64))
    for name, at in ICONS.items():
        write_png(OUT.parent / "item" / f"{name}.png", paint(at))
    print(f"wrote {len(models)} models, {len(TEXTURES)} textures and {len(ICONS)} icons")


if __name__ == "__main__":
    main()

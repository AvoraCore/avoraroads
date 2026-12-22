# Copyright (c) 2026 AvoraCore. All Rights Reserved.
"""Rewrites the generated data of the main branch (Minecraft 26.3) for an older version, in place.

Usage: python tools/port_data.py <minecraft version>
"""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
GEN = ROOT / "src/generated/resources"
VERSION = tuple(int(n) for n in sys.argv[1].split("."))


def edit(folder, change):
    for path in sorted((GEN / folder).rglob("*.json")):
        path.write_text(json.dumps(change(json.loads(path.read_text(encoding="utf-8"))), indent=2, ensure_ascii=False) + "\n",
                        encoding="utf-8", newline="\n")


def as_list(value):
    return value if isinstance(value, list) else [value]


def old_condition(c):
    kind = c["type"]
    if kind == "minecraft:match_block":
        return {"condition": "minecraft:block_state_property", "block": c["blocks"], "properties": c["state"]}
    if kind == "minecraft:survives_explosion":
        return {"condition": kind}
    raise ValueError(kind)


def old_function(f):
    out = {"function": f.pop("type")}
    condition = f.pop("condition", None)
    out.update(f)
    if condition:
        out["conditions"] = [old_condition(c) for c in as_list(condition)]
    return out


def old_loot(table):
    for pool in table["pools"]:
        if "condition" in pool:
            pool["conditions"] = [old_condition(c) for c in as_list(pool.pop("condition"))]
        for entry in pool["entries"]:
            if "modifier" in entry:
                entry["functions"] = [old_function(f) for f in as_list(entry.pop("modifier"))]
    return table


def old_unlock(advancement):
    for criterion in advancement["criteria"].values():
        if criterion["trigger"] == "minecraft:recipe_unlocked":
            criterion["conditions"] = {"recipe": criterion["conditions"]["recipes"]}
    return advancement


def texture_kind(name, cache={}):
    """solid, cutout or translucent, read from the alpha channel of our own textures."""
    if name not in cache:
        cache[name] = "solid"
        if name.startswith("avoraroads:"):
            from PIL import Image
            path = ROOT / "src/main/resources/assets/avoraroads/textures" / (name.split(":")[1] + ".png")
            alpha = {value for _, value in Image.open(path).convert("RGBA").getchannel("A").getcolors()}
            cache[name] = "solid" if alpha == {255} else "cutout" if alpha <= {0, 255} else "translucent"
    return cache[name]


def add_render_types():
    """Before 26.1 the game does not look at the texture itself, the model has to name its layer."""
    for base in (GEN, ROOT / "src/main/resources"):
        for path in sorted((base / "assets/avoraroads/models/block").rglob("*.json")):
            model = json.loads(path.read_text(encoding="utf-8"))
            kinds = {texture_kind(t) for t in model.get("textures", {}).values() if isinstance(t, str) and not t.startswith("#")}
            layer = "translucent" if "translucent" in kinds else "cutout" if "cutout" in kinds else None
            if layer:
                model = {"render_type": "minecraft:" + layer, **model}
                path.write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8", newline="\n")


if VERSION < (26, 1):
    add_render_types()
if VERSION < (26, 3):
    edit("data/avoraroads/advancement", old_unlock)
    edit("data/avoraroads/loot_table", old_loot)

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


if VERSION < (26, 3):
    edit("data/avoraroads/advancement", old_unlock)
    edit("data/avoraroads/loot_table", old_loot)

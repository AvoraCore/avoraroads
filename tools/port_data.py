# Copyright (c) 2026 AvoraCore. All Rights Reserved.
"""Rewrites the generated data of the main branch (Minecraft 26.3) for an older version, in place.

Usage: python tools/port_data.py <minecraft version> [fabric]
"""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
GEN = ROOT / "src/generated/resources"
VERSION = tuple(int(n) for n in sys.argv[1].split("."))
FABRIC = "fabric" in sys.argv


def edit(folder, change, base=GEN):
    for path in sorted((base / folder).rglob("*.json")):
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


def plain_variant(v):
    """The surroundings-aware models are put on in code before 1.21.5 and on Fabric, the files name only the plain one."""
    if isinstance(v, list):
        return [plain_variant(x) for x in v]
    if v.get("type") == "avoraroads:diagonal_road":
        return {"model": "avoraroads:block/diagonal_road"}
    return v["base"] if "base" in v else v


def plain_blockstate(state):
    if "variants" in state:
        state["variants"] = {k: plain_variant(v) for k, v in state["variants"].items()}
    return state


if VERSION < (1, 21, 5) or FABRIC:
    edit("assets/avoraroads/blockstates", plain_blockstate)
    (GEN / "assets/avoraroads/models/block/diagonal_road.json").write_text(json.dumps(
        {"parent": "minecraft:block/block", "textures": {"particle": "avoraroads:block/asphalt"}}, indent=2) + "\n", encoding="utf-8", newline="\n")
def old_items():
    """Before 1.21.4 an item is its model file; variants are overrides on a number the game code supplies."""
    signs = [s.lower() for s in re.findall(r"^    (Z\w+)\(", (ROOT / "src/main/java/io/github/avoracore/avoraroads/traffic/RoadSign.java").read_text(encoding="utf-8"), re.M)]
    for base in ("src/generated/resources", "src/main/resources"):
        items = ROOT / base / "assets/avoraroads/items"
        if not items.is_dir():
            continue
        for file in sorted(items.glob("*.json")):
            model = json.loads(file.read_text(encoding="utf-8"))["model"]
            file.unlink()
            name = "avoraroads:item/" + file.stem
            if model["type"] == "minecraft:model":
                if model["model"] == name:
                    continue
                out = {"parent": model["model"]}
            else:
                sign = "block_state_property" in model
                rows = []
                for c in model["cases"]:
                    value = signs.index(c["when"]) / 1024 if sign else int(c["when"]) / 16
                    rows.append((value, c["model"]["model"]))
                if not sign:
                    rows.append((1.0, model["fallback"]["model"]))
                key = "avoraroads:sign" if sign else "avoraroads:height"
                out = {"parent": model["fallback"]["model"], "overrides": [{"predicate": {key: v}, "model": m} for v, m in sorted(rows)]}
            target = ROOT / base / "assets/avoraroads/models/item" / file.name
            assert not target.exists(), target
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_text(json.dumps(out, indent=2) + "\n", encoding="utf-8", newline="\n")
        items.rmdir()


def old_ingredient(i):
    if isinstance(i, list):
        return [old_ingredient(x) for x in i]
    return i if isinstance(i, dict) else {"tag": i[1:]} if i.startswith("#") else {"item": i}


def old_recipe(recipe):
    if "key" in recipe:
        recipe["key"] = {k: old_ingredient(v) for k, v in recipe["key"].items()}
    if "ingredients" in recipe:
        recipe["ingredients"] = [old_ingredient(i) for i in recipe["ingredients"]]
    if "ingredient" in recipe:
        recipe["ingredient"] = old_ingredient(recipe["ingredient"])
    return recipe


def old_light(model):
    """light_emission is an extra of the loader before 1.21.2."""
    for e in model.get("elements", []):
        light = e.pop("light_emission", 0)
        if light:
            e["forge_data" if VERSION < (1, 20, 5) else "neoforge_data"] = {"block_light": light, "sky_light": light}
    return model


if VERSION < (1, 21, 5):
    for path in (ROOT / "src/main/resources/data").rglob("*.mcfunction"):
        path.write_text(re.sub(r" strict$", "", path.read_text(encoding="utf-8"), flags=re.M), encoding="utf-8", newline="\n")
if VERSION < (1, 21, 2):
    edit("data/avoraroads/recipe", old_recipe)
    for part in ("block", "item") if not FABRIC else ():
        edit("assets/avoraroads/models/" + part, old_light)
        edit("assets/avoraroads/models/" + part, old_light, ROOT / "src/main/resources")
def height_property(item):
    """1.21.4 cannot select by component, the mod registers a number for it."""
    m = item["model"]
    if m.get("component") == "avoraroads:height":
        item["model"] = {"type": "minecraft:range_dispatch", "property": "avoraroads:height", "fallback": m["fallback"],
                         "entries": [{"threshold": c["when"], "model": c["model"]} for c in m["cases"]] + [{"threshold": 16, "model": m["fallback"]}]}
    return item


if VERSION == (1, 21, 4):
    edit("assets/avoraroads/items", height_property)
if VERSION < (1, 21, 4):
    old_items()
if VERSION < (26, 1):
    add_render_types()
if VERSION < (26, 3):
    edit("data/avoraroads/advancement", old_unlock)
    edit("data/avoraroads/loot_table", old_loot)


def nbt_recipe(recipe):
    recipe["result"]["item"] = recipe["result"].pop("id")
    return recipe


def nbt_unlock(advancement):
    for criterion in advancement["criteria"].values():
        for item in criterion["conditions"].get("items", []):
            name = item.pop("items")
            item.update({"tag": name[1:]} if isinstance(name, str) and name.startswith("#") else {"items": as_list(name)})
    return advancement


def nbt_loot(table):
    for pool in table["pools"]:
        for entry in pool["entries"]:
            for f in entry.get("functions", []):
                if f["function"] == "minecraft:set_components":
                    f["function"] = "minecraft:set_nbt"
                    f["tag"] = "{" + ",".join(f"{k.split(':')[1]}:{json.dumps(v)}" for k, v in f.pop("components").items()) + "}"
    return table


if VERSION < (1, 20, 5):
    edit("data/avoraroads/recipe", nbt_recipe)
    edit("data/avoraroads/advancement", nbt_unlock)
    edit("data/avoraroads/loot_table", nbt_loot)
    for base in (GEN, ROOT / "src/main/resources"):
        for space in sorted((base / "data").iterdir()):
            for old, new in (("advancement", "advancements"), ("recipe", "recipes"), ("loot_table", "loot_tables"), ("function", "functions"),
                             ("structure", "structures"), ("tags/block", "tags/blocks"), ("tags/item", "tags/items")):
                if (space / old).is_dir():
                    (space / old).rename(space / new)

# AvoraRoads

Copyright (c) 2026 AvoraCore. All Rights Reserved.

Road building mod for Minecraft 26.3 on NeoForge: road surfaces in 16 heights,
road markings, sidewalks and curbs, diagonal roads, decoration and machines.

- Owner: [AvoraCore](https://github.com/AvoraCore)
- License: All Rights Reserved, see [LICENSE](LICENSE). You may play the mod, run it on servers and include it in modpacks
  that link to the official download page. You may not redistribute, modify or reuse the code or assets.

| | |
|---|---|
| Minecraft | 26.3 |
| Loader | NeoForge 26.3.0.119 or newer |
| Side | Client and server (required on both) |

## Versions

Every version has the same content. This branch is NeoForge 26.3, each other version has a branch of its own:

| Loader | Minecraft |
|---|---|
| NeoForge | 26.3, [26.2](../../tree/neoforge/26.2), [26.1.2](../../tree/neoforge/26.1), [1.21.11](../../tree/neoforge/1.21.11), [1.21.10](../../tree/neoforge/1.21.10), [1.21.9](../../tree/neoforge/1.21.9), [1.21.8](../../tree/neoforge/1.21.8), [1.21.7](../../tree/neoforge/1.21.7), [1.21.6](../../tree/neoforge/1.21.6), [1.21.5](../../tree/neoforge/1.21.5), [1.21.4](../../tree/neoforge/1.21.4), [1.21.3](../../tree/neoforge/1.21.3), [1.21.1](../../tree/neoforge/1.21.1) |
| Fabric (needs [Fabric API](https://modrinth.com/mod/fabric-api)) | [26.3](../../tree/fabric/26.3), [1.21.11](../../tree/fabric/1.21.11), [1.21.5](../../tree/fabric/1.21.5), [1.21.4](../../tree/fabric/1.21.4), [1.21.1](../../tree/fabric/1.21.1), [1.20.1](../../tree/fabric/1.20.1) |
| Forge | [1.20.1](../../tree/forge/1.20.1) |

## Features

- **17 road surfaces** (asphalt variants, concrete, paving, plus stone/gravel/dirt/sand/grass
  surfaces), each in 16 heights. Placing a layer on a layer of the same surface adds the heights.
- **Markings**: 171 patterns, 5 of them lines that connect to their neighbours by themselves (lines, areas, symbols, words, letters) in white, yellow and red, painted with the paint roller.
  Right-click in the air opens the pattern menu, sneak + right-click changes the colour; painting the same marking
  again rotates it, sneak + right-click on a road erases it.
- **Sidewalks** (2) in all heights, joining each other and curbs; **curbs** (2) with inner and outer
  corners; **diagonal road** that takes look and height from its left and right neighbours
  (road surfaces, but also grass, stone, slabs and other solid blocks).
- **Decoration**: bollard, delineator post, guard rail, road fence, lamp post, street lamp (light 15),
  tall mast lamps that light the ground below them, and 28 road parts: bollards, cones, barriers, speed bumps, lane dividers,
  road studs, covers and drains, railings, noise barriers.
- **Tar** fluid with bucket, and four machines:

| Machine | What it does |
|---|---|
| Tar Still | coal or charcoal into tar; fills empty buckets (1000 mB) |
| Road Factory | tar bucket + gravel into asphalt fragments; any surface into one fragment per pixel |
| Compactor | fragments into a layer of the chosen height (1 fragment = 1 px, set with -/+) |
| Decor Workbench | 1 iron ingot into 2 decoration blocks of your choice |

- **Traffic**: pole, traffic
  signal, crossing signal, signal controller (right-click: main direction, timed or on-demand mode, green/yellow/all-red times, scan radius, link signals), stop, do-not-enter,
  speed limit and route signs (right-click changes the number, sneak lowers it).
- **Road signs**: 518 German signs in one block. Right-click in the air opens the sign menu (11 groups as tabs), right-click on a
  pole or wall places the chosen sign. Extra panels hang directly under the sign above them.
- **Test stand**: `/function avoraroads:teststand` (needs cheats) builds a street north of you with every sign and samples of
  the other blocks. It overwrites an area 13 blocks wide, 7 high and about 85 long, so use an open spot.
  `/function avoraroads:teststand_parts` does the same for road parts, connecting lines and mast lamps (31 wide, 7 high, 27 long).

Everything is craftable in survival (see the recipe book) and has English and German names.
Six creative tabs: Surfaces, Markings, Decoration, Machines, Traffic, Signs.

## Bugs and ideas

Report bugs and suggest new parts in the [issue tracker](../../issues/new/choose).

## Build

Requires nothing but a JDK to start Gradle; Gradle downloads Java 25 itself.

```
./gradlew build
./gradlew runData
./gradlew runGameTestServer
```

The jar ends up in `build/libs/`.

See [DESIGN.md](DESIGN.md) for the architecture and [PROVENANCE.md](PROVENANCE.md)
for the origin of every asset.

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.

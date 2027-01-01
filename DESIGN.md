# AvoraRoads – Design

Copyright (c) 2026 AvoraCore. All Rights Reserved.

## Platform (checked 2026-12-13 against the 26.3 sources)

- Minecraft 26.3, NeoForge 26.3.0.119 (latest stable), ModDevGradle 2.0.150, Java 25 (MDK toolchain).
- Package `io.github.avoracore.avoraroads`, mod id `avoraroads`.
- APIs verified in `neoforge-26.3.0.119-sources.jar` / `minecraft-patched-26.3.0.119-sources.jar`:
  - Registration: `DeferredRegister.Blocks/Items`, `DeferredRegister.DataComponents#registerComponentType`.
  - `ResourceLocation` is now `net.minecraft.resources.Identifier`.
  - BlockEntity persistence: `loadAdditional(ValueInput)` / `saveAdditional(ValueOutput)`.
  - Datagen: `GatherDataEvent.Client` / `.Server` with `createProvider(...)`, `createBlockAndItemTags(...)`.
  - Client models: `RegisterBlockStateModels#registerModel(Identifier, MapCodec<CustomUnbakedBlockStateModel>)`,
    `DynamicBlockStateModel#collectParts(BlockAndTintGetter, BlockPos, BlockState, RandomSource, List)`,
    `IBlockEntityExtension#getModelData()` / `requestModelDataUpdate()`.
  - BlockEntityRenderer: render-state API (`createRenderState`, `extractRenderState`, `submit`).
  - GameTests: `RegisterGameTestsEvent#registerEnvironment` / `registerTest`.

## Code layout

```
io.github.avoracore.avoraroads
  AvoraRoads            mod entry, wires registries
  ModRegistry           all DeferredRegisters (one class until it gets too long)
  block/                surface, marking, sidewalk, curb, diagonal, deco, machines
  blockentity/          marking data, diagonal data, machines
  menu/ + client/screen machine GUIs (Menu + ContainerData sync)
  client/model          dynamic block-state models (markings, diagonals)
  datagen/              models, blockstates, loot, recipes, tags, lang (de_de, en_us)
  gametest/             GameTests per phase
tools/gen_textures.py   creates the road, paving and marking textures (128x128)
tools/gen_models.py     creates the machine, decoration and traffic models with their textures, and the item icons
tools/gen_signs.py      creates the road signs: textures, models, the RoadSign enum and the test stand function
```

## Road surfaces

One block per surface material with `IntegerProperty HEIGHT` (1..16 pixels) instead of
16 blocks. The item carries its height in the data component `avoraroads:height` (missing = 16);
breaking a block drops an item with that block's height. Placing a surface on the top face of the
same surface merges the heights while the sum is <= 16; otherwise the item places a new block above,
so no height is ever lost. Different surfaces never merge.
Collision/outline shape is cached per height (16 `VoxelShape`s, shared by all surfaces).

Own surfaces (12): fresh asphalt, worn asphalt, dark asphalt, red asphalt, patched asphalt,
concrete slab, rough concrete, cobble paving, clinker paving, interlock paving, chippings, resin surface.
Vanilla-material variants (5): stone, gravel, dirt, sand, grass.
= 17 blocks x 16 states. Models: 17 x 16 JSON models from datagen, sharing one parent per height.

## Markings: overlay, not models per combination  (decision)

A full combination model set would be 17 surfaces x 16 heights x ~15 patterns x 3 colours x 4
rotations ≈ 49,000 models. Rejected.

Chosen: **BlockEntity data + dynamic block-state model, baked into the chunk mesh.**

- Surface blocks get a boolean `MARKED` property. Only `MARKED=true` creates a `MarkingBlockEntity`
  (`newBlockEntity` returns null otherwise), so unpainted roads cost no BlockEntity at all.
- The BlockEntity stores pattern, colour and rotation (a few bytes), syncs them via the update
  tag and exposes them as `ModelData`.
- `MarkedSurfaceModel` (a `DynamicBlockStateModel`, registered as `avoraroads:marked_surface`) wraps the
  normal surface model for `marked=true` states and adds one UP quad just above the current height.
  Rotation = which texture corner sits on which vertex. Every pattern has one white texture; the colour is
  multiplied in as a baked quad colour (`BakedColors`), not a tint index, because the grass surface
  already uses tint index 0.
  The geometry key includes the marking, so identical blocks share cached geometry.
- Why not a BlockEntityRenderer: a BER draws every block every frame. Roads have thousands of
  painted blocks; a model in the chunk mesh is drawn once per chunk rebuild and is as cheap as
  any vanilla block.
- The paint roller writes the data server-side; `requestModelDataUpdate()` plus a block update
  rebuilds only that chunk section.
- Paint roller (durability 512): use on a surface = paint (same pattern again = quarter turn),
  sneak + use on a surface = erase, use in the air = picker menu, sneak + use in the air = next colour.
  `PaintRollerMenu`/`PaintRollerScreen` show every pattern as a preview in the chosen colour; choices go
  through `clickMenuButton`, no own packets.
  Pattern and colour live in the item component `avoraroads:roller_settings`.
- Stacking a surface onto a painted block keeps the marking (the merged state keeps `marked`).
- Connecting lines (`connecting_*`): the model looks at its four neighbours while the chunk is meshed and picks one of four
  pieces and a rotation (`Marking.Joint`). Nothing is stored or ticked; the same pattern and colour at the same block level connect.
- Patterns (215, `Marking.Pattern`) in six menu tabs (`Marking.Category`): lines, joints (junctions, curves, ends, changes), areas, symbols, words,
  letters. Saved by id, so the enum order is free. Colours: white, yellow, red.

## Sidewalks, curbs, diagonal roads

`LayeredBlock` holds the shared height/stacking/shape logic; road surfaces and sidewalks extend it.

- Sidewalk (concrete slabs, paving): any height, stacks like surfaces, 4 boolean sides. A side is
  connected when the neighbour is a sidewalk or a curb. Multipart model per height: core, 4 side strips
  and 4 corners; connected sides use the paving texture, open sides a curb-stone rim. No overlapping
  geometry, so no z-fighting.
- Curb (concrete, granite): full height only, `facing` = road side (opposite of the player's view when
  placing), `shape` = straight / inner_left / inner_right / outer_left / outer_right. A curb behind turned
  sideways gives an outer corner, one in front gives an inner corner. 3 models, the rest is rotation.
- Diagonal road: `facing` + `height` (taller half, for the collision box). Its block entity stores
  block state and height of both halves (any solid block that covers its square), copied on placement from the left and right neighbour (missing side:
  copy the other; none: full asphalt). Neighbours changing later do not update it.
  `DiagonalRoadModel` builds two triangular prisms from that data, again inside the chunk mesh;
  `BlockFace` reads the textures and tint from the model of the copied block.

## Decoration

- Bollard, lamp post: `DecoBlock` with a fixed centred shape. Delineator post: `DecoBlock.Directional`,
  reflector faces the player on placement.
- Guard rail and road fence are vanilla `FenceBlock`s in `#minecraft:fences`, so they connect to each
  other and to wooden fences without own code; models come from `BlockModelGenerators.createFence`.
  The fence mesh texture has alpha holes; 26.3 picks the cutout layer from sprite transparency.
- Street lamp: block light 15 via `lightLevel`, glass element with `light_emission` 15 so it glows
  in the dark.

- Road parts: `RoadPart` lists id, names, kind (fixed / facing / fence) and hitbox; registration, loot, tags, names and block
  states follow from it. Recipes: two base items + one accent make four (`ModRecipes`).
- `GroundedModel` + `DecoBlock.drop`: road parts, bollard and delineator sink onto thin roads and slabs (model and hitbox).
  Manhole cover and drains also give their collar the top texture and tint of the block below. Read while meshing, nothing stored.
- Mast lamp: `mast_base`, any number of `lamp_post`, `mast_lamp` or `double_mast_lamp` on top. The arm reaches one block out.
  Below it `MastLampBlock` puts an invisible `light_pool` (light 15) on the ground, up to 12 blocks down, because block light
  fades by one per block. Random ticks move the pool when the ground changes and remove pools without a lamp.

## Machines

One `MachineBlock`, one `MachineBlockEntity` (a vanilla `BaseContainerBlockEntity`), one
`MachineMenu` and one `MachineScreen` serve all four machines; `MachineKind` holds what differs
(slot layout, output slots, buttons). One block entity type covers all four blocks.

- Sync: progress, max progress, tank (mB) and the machine setting are 4 vanilla `ContainerData`
  slots, synced by the menu. GUI buttons use vanilla `clickMenuButton` (`handleInventoryButtonClick`),
  so there is no own network packet. The server checks the button id range.
- Items are a plain vanilla `Container`, so contents drop when the block breaks and hoppers can use
  `canPlaceItem`. No NeoForge transfer handlers (not needed for the scope).
- The GUI is drawn with filled rectangles; no GUI texture exists.
- Tar is a NeoForge `FluidType` + `BaseFlowingFluid` source/flowing pair with `LiquidBlock` and
  `BucketItem`; the client registers a `FluidModel.Unbaked` with own still/flowing textures.
  Inside machines tar is just an int tank, moved between machines as tar buckets.

| Machine | In | Out |
|---|---|---|
| Tar Still | coal/charcoal (`#minecraft:coals`): 250 mB each, 100 ticks; empty bucket | tar bucket (1000 mB) |
| Road Factory | tar bucket (fills tank); gravel + 25 mB tar, or any surface item | 16 asphalt fragments (one block), or one fragment per pixel of the surface item |
| Compactor | fragments of one surface; target height 1..16 via -/+ | surface item of that height (1 fragment = 1 px) |
| Decor Workbench | iron ingot; choose with </> and press ok | two decoration blocks (not the street lamp, which needs glowstone) |

Fragments are one item `road_fragment` with a `avoraroads:surface` component, so they stack per surface.

## Models

`tools/gen_models.py` writes `models/block/custom/*.json` as plain Minecraft cuboid models. Pipes are
octagons made of boxes turned by 45 degrees; lit lamps use `light_emission`. Hitboxes are unchanged and
live in the block classes. Machines no longer fill their cube visually, so they are `noOcclusion`.

## Traffic

- The function follows the parts of the MTS Official Pack; the first versions used its models (with
  permission, 2026-12-19), since 2026-12-21 all models and textures are our own.
- `PoleBlock`: 6 sides, each `none` / `pole` (arm to a pole, signal or sign) / `solid` (mounting plate).
- `PoleMountedBlock`: signals, signs and the controller hang with their back on the block they were
  placed against, front facing away from it.
- `SignalControllerBlockEntity` + `SignalControllerMenu`/`SignalControllerScreen` (right-click):
  main axis (north-south / east-west), mode (timed / on demand), green, yellow and all-red time in
  seconds, scan radius (4-32, 8 up/down) and a scan button that links every signal in range. The links
  are stored as a list; on first placement it scans once by itself. Cycle: main go, caution, all stop,
  cross go, caution, all stop. On demand the main axis stays green until a player or vehicle is within
  6 blocks of a cross-axis car signal. Breaking the controller unlinks its signals. Settings sync as
  ContainerData, buttons use `clickMenuButton`, no own packets.
- Speed limit (10-130, step 10) and route (1-999) signs: right-click raises the number, sneaking lowers
  it; `PoleSignRenderer` draws it with the font.
- `RoadSignBlock`: one block, properties `facing` and `sign` (`RoadSign`, 518 values, 2072 states, no block entity). The item
  carries its choice in the vanilla `block_state` component, `RoadSignMenu`/`RoadSignScreen` change it (button id =
  ordinal). The catalogue in `tools/gen_signs.py` is the single source; the enum order may change, the ids may not.
  `FIT` shrinks symbols so they never touch the border of their sign.
- Signs, signals and the controller have an `on_pole` state: with a pole behind them they use the `_pole` model, moved
  back 7 px so they touch the pole. Its bracket sits in the
  middle of the block, the only spot every pole has. Poles only grow arms towards other poles.
- Signs are 1 px thick: front, back and one strip per edge of the traced outline (`sign` in `tools/gen_models.py`).
- Sign faces have `light_emission` 10 in place of reflective sheeting; they light nothing up.
- `SignSprites` replaces the mipmaps of the sign textures with sharpened ones for reading from far away.
- The controller looks for waiting cross traffic twice a second and its scan skips unloaded chunks.

## Road planner

- `planner/RoadPlan`: points + preset -> block columns, without a level. Client preview and server build use the same class.
  Centripetal Catmull-Rom curve; every column takes its part of the cross-section from the nearest place on the curve.
  Rails run over blocks that share a side, so they never break in curves.
- `planner/RoadPaint` lays line textures along the true curve and cuts them into one `marking/Patch` per block, stored in the
  `MarkingBlockEntity` and meshed with the chunk. Edge lines move inwards on slanted stretches, where the edge consists of whole blocks.
- `planner/RoadPiece` + `RoadJunction`: crossings and circles from one distance function (distance from the edge of the roadway); curb,
  cycle path and sidewalk are rings around it. Curves are ordinary roads through computed points. Junctions are level and carry signs, but no lamps.
- `planner/RoadBands` cuts the tops of blocks where an edge runs through them. The pieces are stored as `marking/Cover` in the
  `MarkingBlockEntity` and replace the top face of the surface model. The ground beside the road keeps its look, `RoadBuilder#ground`
  remembers it. Without ground at the same height (bridges, water) the edge stays stepped.
- `planner/RoadPreset`: the cross-section. Its codec limits every value and accepts only our own decoration, for files and packets.
- `RoadPreset#section()` is the only description of the cross-section, one `Strip` per block; plan, map and editor preview all read it.
  `RoadPreset#catalog()` holds the German road types.
- Following the ground: `planner/RoadHeights` samples the terrain every 8 blocks, on the client for the preview and on the server for the build. It spreads the
  slope evenly with a smoothing spline, limits it and replaces it by few ramps whose steps are equally high and far apart
  (dynamic programming over height and slope). Level stretches prefer whole blocks. Roads from point to point (slope 0) may need steps of 2, 4 or 8 pixels.
- Road, curb and sidewalk are level. Curbs of planned roads are flat layers (`CurbBlock.Type#flat`), so they look the same on slopes.
- `planner/RoadLength`: exact length for the whole road or one section.
- `client/RoadMap`: two dynamic textures, ground (chunks read in turns) and planned road, both 1 pixel per block.
- `planner/RoadBuilder` (server): checks creative mode/operator and length, builds 256 columns per tick, one job at a time.
  A job first loads all its chunks with tickets that expire by themselves (jobs that wait do not hold up others), then measures the ground.
  `build_road` names the points whose height the client only guessed. On shutdown the jobs are finished at once.
  Blocks are set without neighbour reactions or drops, so undo (5 per player, in memory) is exact; blocks changed since stay.
  It respects spawn protection and the world border, but fires no place events: claim mods are not asked.
- `client/RoadPlannerClient`: points and input live on the client, points and edges are vanilla gizmos. Packets: `build_road`, `undo_road`.
- `client/RoadPreview`: meshes the planned blocks with their real models against a view of the world that contains them, only when the
  plan changes, and draws them at half the distance and size, so the ground to be cut away does not hide them. Places nothing.
- `client/RoadPlannerScreen`: editor drawn in code (no GUI texture): presets left, tabs right, live top view and actions below.
- Known limits: curve edges are cut only in looks, the hitbox stays a whole block; a road cannot cross over itself (build the bridge as a second road).

## Not in scope

Vehicles, dependencies on other mods.

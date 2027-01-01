// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.datagen;

import io.github.avoracore.avoraroads.AvoraRoads;
import io.github.avoracore.avoraroads.ModRegistry;
import io.github.avoracore.avoraroads.block.LayeredBlock;
import io.github.avoracore.avoraroads.block.RoadSurfaceBlock;
import io.github.avoracore.avoraroads.block.Surface;
import net.minecraft.client.data.models.BlockModelGenerators;
import io.github.avoracore.avoraroads.block.CurbBlock;
import io.github.avoracore.avoraroads.block.DecoBlock;
import io.github.avoracore.avoraroads.block.RoadPart;
import io.github.avoracore.avoraroads.machine.MachineBlock;
import io.github.avoracore.avoraroads.traffic.PoleBlock;
import io.github.avoracore.avoraroads.traffic.PoleMountedBlock;
import io.github.avoracore.avoraroads.traffic.TrafficSignalBlock;
import io.github.avoracore.avoraroads.block.LayeredBlock;
import io.github.avoracore.avoraroads.block.SidewalkBlock;
import io.github.avoracore.avoraroads.client.DiagonalRoadModel;
import io.github.avoracore.avoraroads.client.GroundedModel;
import io.github.avoracore.avoraroads.client.MarkedSurfaceModel;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.client.data.models.blockstates.MultiPartGenerator;
import net.minecraft.client.renderer.block.dispatch.VariantMutator;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.neoforged.neoforge.client.model.generators.blockstate.CustomBlockStateModelBuilder;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.data.models.model.ItemModelUtils;
import io.github.avoracore.avoraroads.traffic.RoadSign;
import io.github.avoracore.avoraroads.traffic.RoadSignBlock;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.SelectItemModel;
import net.minecraft.client.renderer.item.properties.select.ComponentContents;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FenceBlock;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplate;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

public class ModModels extends net.minecraft.client.data.models.ModelProvider {
    /** One template per height; index = height in pixels. */
    private static final ExtendedModelTemplate[] SURFACE_TEMPLATES = new ExtendedModelTemplate[LayeredBlock.MAX_HEIGHT + 1];

    static {
        for (int h = 1; h <= LayeredBlock.MAX_HEIGHT; h++) {
            final int height = h;
            SURFACE_TEMPLATES[h] = ExtendedModelTemplateBuilder.builder()
                    .parent(Identifier.withDefaultNamespace("block/block"))
                    .suffix("_h" + h)
                    .requiredTextureSlot(TextureSlot.TOP)
                    .requiredTextureSlot(TextureSlot.SIDE)
                    .requiredTextureSlot(TextureSlot.BOTTOM)
                    .requiredTextureSlot(TextureSlot.PARTICLE)
                    .element(e -> e.from(0, 0, 0).to(16, height, 16).allFaces((dir, face) -> {
                        switch (dir) {
                            // Tint index 0 is only answered for the grass surface; others stay white.
                            case UP -> face.texture(TextureSlot.TOP).tintindex(0).cullface(height == 16 ? Direction.UP : null);
                            case DOWN -> face.texture(TextureSlot.BOTTOM).cullface(Direction.DOWN);
                            // Top-anchored UVs keep e.g. the grass edge at the top of low layers.
                            default -> face.texture(TextureSlot.SIDE).uvs(0, 0, 16, height).cullface(dir);
                        }
                    }))
                    .build();
        }
    }

    public ModModels(PackOutput output) {
        super(output, AvoraRoads.MODID);
    }

    @Override
    protected void registerModels(BlockModelGenerators blockModels, ItemModelGenerators itemModels) {
        for (Surface s : Surface.values()) {
            Block block = ModRegistry.SURFACES.get(s).get();
            TextureMapping textures = new TextureMapping()
                    .put(TextureSlot.TOP, material(s.topTexture()))
                    .put(TextureSlot.SIDE, material(s.sideTexture()))
                    .put(TextureSlot.BOTTOM, material(s.bottomTexture()))
                    .put(TextureSlot.PARTICLE, material(s.sideTexture()));
            Identifier[] models = new Identifier[LayeredBlock.MAX_HEIGHT + 1];
            for (int h = 1; h <= LayeredBlock.MAX_HEIGHT; h++) {
                models[h] = SURFACE_TEMPLATES[h].create(block, textures, blockModels.modelOutput);
            }
            // marked=true wraps the same model in the overlay model (see DESIGN.md, Markings).
            blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(
                    PropertyDispatch.initial(LayeredBlock.HEIGHT, RoadSurfaceBlock.MARKED).generate((h, marked) -> marked
                            ? MultiVariant.of(new CustomBlockStateModelBuilder.Simple(
                                    new MarkedSurfaceModel.Unbaked(BlockModelGenerators.plainVariant(models[h]).toUnbaked(), h)))
                            : BlockModelGenerators.plainVariant(models[h]))));
            layeredItem(blockModels, block, models);
        }
        itemModels.generateFlatItem(ModRegistry.PAINT_ROLLER.get(), ModelTemplates.FLAT_HANDHELD_ITEM);
        itemModels.generateFlatItem(ModRegistry.ROAD_PLANNER.get(), ModelTemplates.FLAT_HANDHELD_ITEM);
        ModRegistry.SIDEWALKS.forEach((t, b) -> sidewalk(blockModels, b.get(), t.texture));
        ModRegistry.CURBS.forEach((t, b) -> curb(blockModels, b.get(), t.texture));
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(ModRegistry.DIAGONAL_ROAD.get(),
                MultiVariant.of(new CustomBlockStateModelBuilder.Simple(new DiagonalRoadModel.Unbaked()))));
        itemModels.generateFlatItem(ModRegistry.DIAGONAL_ROAD_ITEM.get(), ModelTemplates.FLAT_ITEM);
        deco(blockModels);
        for (var e : ModRegistry.MACHINES.entrySet()) {
            Block block = e.getValue().get();
            Identifier model = custom(e.getKey().id);
            blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(PropertyDispatch.initial(MachineBlock.FACING)
                    .generate(f -> BlockModelGenerators.plainVariant(model).with(Y_ROT[RoadSurfaceBlock.rotationFor(f)]))));
            blockModels.registerSimpleItemModel(block, model);
        }
        // Fluid block: particle-only model, the fluid itself is drawn by the fluid renderer.
        Block tar = ModRegistry.TAR_BLOCK.get();
        blockModels.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(tar, BlockModelGenerators.plainVariant(
                ModelTemplates.PARTICLE_ONLY.create(tar, TextureMapping.particle(material("avoraroads:block/tar_still")), blockModels.modelOutput))));
        itemModels.generateFlatItem(ModRegistry.TAR_BUCKET.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ModRegistry.ROAD_FRAGMENT.get(), ModelTemplates.FLAT_ITEM);
        traffic(blockModels);
    }

    /** Models under models/block/custom/ are written by tools/gen_models.py; this only wires them up. */
    private static Identifier custom(String name) {
        return Identifier.fromNamespaceAndPath(AvoraRoads.MODID, "block/custom/" + name);
    }

    private static void traffic(BlockModelGenerators gen) {
        MultiPartGenerator pole = MultiPartGenerator.multiPart(ModRegistry.POLE.get())
                .with(BlockModelGenerators.plainVariant(custom("pole_none")));
        for (Direction d : Direction.values()) {
            pole.with(BlockModelGenerators.condition().term(PoleBlock.LINKS.get(d), PoleBlock.Link.POLE), BlockModelGenerators.plainVariant(custom("pole_" + d.getSerializedName())));
            pole.with(BlockModelGenerators.condition().term(PoleBlock.LINKS.get(d), PoleBlock.Link.SOLID),
                    BlockModelGenerators.plainVariant(custom("pole_" + d.getSerializedName() + "_solid")));
        }
        gen.blockStateOutput.accept(pole);
        // Models face south; get2DDataValue (S=0, W=1, N=2, E=3) times 90 degrees turns them to facing.
        for (var e : java.util.Map.of(ModRegistry.TRAFFIC_SIGNAL.get(), "traffic_signal_", ModRegistry.CROSSING_SIGNAL.get(), "crossing_signal_").entrySet()) {
            gen.blockStateOutput.accept(MultiVariantGenerator.dispatch(e.getKey()).with(PropertyDispatch.initial(PoleMountedBlock.FACING, PoleMountedBlock.ON_POLE, TrafficSignalBlock.LIGHT)
                    .generate((f, onPole, light) -> BlockModelGenerators.plainVariant(custom(e.getValue() + light.getSerializedName() + (onPole ? "_pole" : ""))).with(Y_ROT[f.get2DDataValue()]))));
        }
        java.util.Map<Block, String> fixed = new java.util.HashMap<>();
        fixed.put(ModRegistry.SIGNAL_CONTROLLER.get(), "signal_controller");
        ModRegistry.POLE_SIGNS.forEach((k, b) -> fixed.put(b.get(), k.id));
        fixed.forEach((block, model) -> gen.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(PropertyDispatch.initial(PoleMountedBlock.FACING, PoleMountedBlock.ON_POLE)
                .generate((f, onPole) -> BlockModelGenerators.plainVariant(custom(model + (onPole ? "_pole" : ""))).with(Y_ROT[f.get2DDataValue()])))));
        Block sign = ModRegistry.ROAD_SIGN.get();
        gen.blockStateOutput.accept(MultiVariantGenerator.dispatch(sign).with(PropertyDispatch.initial(PoleMountedBlock.FACING, PoleMountedBlock.ON_POLE, RoadSignBlock.SIGN)
                .generate((f, onPole, s) -> BlockModelGenerators.plainVariant(custom("sign/" + s.getSerializedName() + (onPole ? "_pole" : ""))).with(Y_ROT[f.get2DDataValue()]))));
        java.util.Map<RoadSign, ItemModel.Unbaked> icons = new java.util.EnumMap<>(RoadSign.class);
        for (RoadSign s : RoadSign.values()) {
            icons.put(s, ItemModelUtils.plainModel(custom("sign/" + s.getSerializedName())));
        }
        gen.itemModelOutput.accept(sign.asItem(), ItemModelUtils.selectBlockItemProperty(RoadSignBlock.SIGN, icons.get(RoadSign.Z206), icons));
        for (var b : ModRegistry.TRAFFIC) {
            String name = b.getId().getPath();
            // Signals show their unlinked state; the pole and the numbered signs have an item model of their own.
            gen.registerSimpleItemModel(b.get(), custom(name + switch (name) {
                case "traffic_signal", "crossing_signal" -> "_unlinked";
                case "pole", "sign_speedlimit", "sign_route" -> "_inventory";
                default -> "";
            }));
        }
    }

    private static void deco(BlockModelGenerators gen) {
        for (Block b : deco(RoadPart.Kind.FIXED, ModRegistry.BOLLARD.get(), ModRegistry.LAMP_POST.get(), ModRegistry.STREET_LAMP.get(), ModRegistry.MAST_BASE.get())) {
            Identifier model = custom(name(b));
            gen.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(b, grounded(b, new Variant(model))));
            gen.registerSimpleItemModel(b, model);
        }
        for (Block b : deco(RoadPart.Kind.FACING, ModRegistry.DELINEATOR.get(), ModRegistry.MAST_LAMP.get(), ModRegistry.DOUBLE_MAST_LAMP.get())) {
            Identifier model = custom(name(b));
            gen.blockStateOutput.accept(MultiVariantGenerator.dispatch(b).with(PropertyDispatch.initial(DecoBlock.Directional.FACING)
                    .generate(f -> grounded(b, new Variant(model).with(Y_ROT[RoadSurfaceBlock.rotationFor(f)])))));
            gen.registerSimpleItemModel(b, model);
        }
        Block pool = ModRegistry.LIGHT_POOL.get();
        gen.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(pool, BlockModelGenerators.plainVariant(
                ModelTemplates.PARTICLE_ONLY.create(pool, TextureMapping.particle(material("avoraroads:block/lamp_light")), gen.modelOutput))));
        for (Block b : deco(RoadPart.Kind.FENCE, ModRegistry.GUARD_RAIL.get(), ModRegistry.ROAD_FENCE.get())) {
            MultiVariant post = BlockModelGenerators.plainVariant(custom(name(b) + "_post"));
            MultiVariant side = BlockModelGenerators.plainVariant(custom(name(b) + "_side"));
            gen.blockStateOutput.accept(b == ModRegistry.PARTS.get(RoadPart.GLASS_NOISE_BARRIER).get() ? pane(b, post, side) : BlockModelGenerators.createFence(b, standing(post), side));
            gen.registerSimpleItemModel(b, custom(name(b) + "_inventory"));
        }
    }

    /** Posts that other blocks join at their usual height: only the foot reaches down to thin ground. */
    private static MultiVariant standing(MultiVariant plain) {
        return MultiVariant.of(new CustomBlockStateModelBuilder.Simple(new GroundedModel.Unbaked(plain.toUnbaked(), false, true)));
    }

    /** Blocks that sink onto thin ground get the model that follows them there. */
    private static MultiVariant grounded(Block block, Variant variant) {
        MultiVariant plain = BlockModelGenerators.variant(variant);
        boolean collar = List.of(RoadPart.MANHOLE, RoadPart.STORM_DRAIN, RoadPart.CHANNEL_DRAIN).stream().anyMatch(p -> ModRegistry.PARTS.get(p).get() == block);
        return block.hasDynamicShape() ? MultiVariant.of(new CustomBlockStateModelBuilder.Simple(new GroundedModel.Unbaked(plain.toUnbaked(), collar, false)))
                : block instanceof DecoBlock ? standing(plain) : plain;
    }

    /** A fence with posts only at ends, corners and junctions, so a straight wall is one long pane. */
    private static MultiPartGenerator pane(Block block, MultiVariant post, MultiVariant side) {
        List<BooleanProperty> sides = List.of(FenceBlock.NORTH, FenceBlock.EAST, FenceBlock.SOUTH, FenceBlock.WEST);
        MultiPartGenerator mp = MultiPartGenerator.multiPart(block);
        for (int bits = 0; bits < 16; bits++) {
            if (bits != 5 && bits != 10) { // north-south, east-west
                var when = BlockModelGenerators.condition();
                for (int i = 0; i < 4; i++) {
                    when = when.term(sides.get(i), (bits >> i & 1) == 1);
                }
                mp.with(when, post);
            }
        }
        for (int i = 0; i < 4; i++) {
            mp.with(BlockModelGenerators.condition().term(sides.get(i), true), side.with(Y_ROT[i]).with(BlockModelGenerators.UV_LOCK));
        }
        return mp;
    }

    /** The given blocks and all road parts of that kind. */
    private static List<Block> deco(RoadPart.Kind kind, Block... more) {
        List<Block> blocks = new ArrayList<>(List.of(more));
        ModRegistry.PARTS.forEach((part, b) -> {
            if (part.kind == kind) {
                blocks.add(b.get());
            }
        });
        return blocks;
    }

    private static String name(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).getPath();
    }

    private static final VariantMutator[] Y_ROT = {BlockModelGenerators.NOP, BlockModelGenerators.Y_ROT_90,
            BlockModelGenerators.Y_ROT_180, BlockModelGenerators.Y_ROT_270};

    /** A model of axis-aligned boxes {x0, z0, x1, z1, height} (pixels), all faces textured with {@code slot}. */
    private static ExtendedModelTemplate boxes(String suffix, TextureSlot slot, float[]... boxes) {
        ExtendedModelTemplateBuilder b = ExtendedModelTemplateBuilder.builder()
                .parent(Identifier.withDefaultNamespace("block/block"))
                .suffix(suffix)
                .requiredTextureSlot(slot)
                .requiredTextureSlot(TextureSlot.PARTICLE);
        for (float[] box : boxes) {
            b.element(e -> e.from(box[0], 0, box[1]).to(box[2], box[4], box[3]).allFaces((dir, face) -> face.texture(slot).cullface(switch (dir) {
                case UP -> box[4] == 16 ? Direction.UP : null;
                case DOWN -> Direction.DOWN;
                case NORTH -> box[1] == 0 ? dir : null;
                case SOUTH -> box[3] == 16 ? dir : null;
                case WEST -> box[0] == 0 ? dir : null;
                case EAST -> box[2] == 16 ? dir : null;
            })));
        }
        return b.build();
    }

    /** Core + 4 side strips + 4 corners per height; open sides use the rim texture (SIDE slot). */
    private static void sidewalk(BlockModelGenerators gen, Block block, String texture) {
        TextureMapping tex = new TextureMapping().put(TextureSlot.TOP, material(texture)).put(TextureSlot.SIDE, material(SidewalkBlock.RIM_TEXTURE))
                .put(TextureSlot.PARTICLE, material(texture));
        MultiPartGenerator mp = MultiPartGenerator.multiPart(block);
        Direction[] sides = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        for (int h = 1; h <= LayeredBlock.MAX_HEIGHT; h++) {
            MultiVariant core = BlockModelGenerators.plainVariant(boxes("_core_h" + h, TextureSlot.TOP, new float[] {2, 2, 14, 14, h}).create(block, tex, gen.modelOutput));
            MultiVariant fill = BlockModelGenerators.plainVariant(boxes("_side_h" + h, TextureSlot.TOP, new float[] {2, 0, 14, 2, h}).create(block, tex, gen.modelOutput));
            MultiVariant rim = BlockModelGenerators.plainVariant(boxes("_rim_h" + h, TextureSlot.SIDE, new float[] {2, 0, 14, 2, h}).create(block, tex, gen.modelOutput));
            MultiVariant cornerFill = BlockModelGenerators.plainVariant(boxes("_corner_h" + h, TextureSlot.TOP, new float[] {0, 0, 2, 2, h}).create(block, tex, gen.modelOutput));
            MultiVariant cornerRim = BlockModelGenerators.plainVariant(boxes("_corner_rim_h" + h, TextureSlot.SIDE, new float[] {0, 0, 2, 2, h}).create(block, tex, gen.modelOutput));
            mp.with(BlockModelGenerators.condition().term(LayeredBlock.HEIGHT, h), core);
            for (int i = 0; i < 4; i++) {
                // Strip i sits on side i; corner i sits between side i and the side before it (NW, NE, SE, SW).
                BooleanProperty side = SidewalkBlock.SIDES.get(sides[i]);
                BooleanProperty prev = SidewalkBlock.SIDES.get(sides[(i + 3) % 4]);
                mp.with(BlockModelGenerators.condition().term(LayeredBlock.HEIGHT, h).term(side, true), fill.with(Y_ROT[i]).with(BlockModelGenerators.UV_LOCK));
                mp.with(BlockModelGenerators.condition().term(LayeredBlock.HEIGHT, h).term(side, false), rim.with(Y_ROT[i]).with(BlockModelGenerators.UV_LOCK));
                mp.with(BlockModelGenerators.condition().term(LayeredBlock.HEIGHT, h).term(side, true).term(prev, true),
                        cornerFill.with(Y_ROT[i]).with(BlockModelGenerators.UV_LOCK));
                mp.with(BlockModelGenerators.or(BlockModelGenerators.condition().term(LayeredBlock.HEIGHT, h).term(side, false),
                        BlockModelGenerators.condition().term(LayeredBlock.HEIGHT, h).term(prev, false)), cornerRim.with(Y_ROT[i]).with(BlockModelGenerators.UV_LOCK));
            }
        }
        gen.blockStateOutput.accept(mp);
        Identifier[] icons = new Identifier[LayeredBlock.MAX_HEIGHT + 1];
        for (int h = 1; h <= LayeredBlock.MAX_HEIGHT; h++) {
            icons[h] = boxes(h == LayeredBlock.MAX_HEIGHT ? "_inventory" : "_inventory_h" + h, TextureSlot.TOP, new float[] {0, 0, 16, 16, h})
                    .create(block, tex, gen.modelOutput);
        }
        layeredItem(gen, block, icons);
    }

    /** The item looks as high as the block it places. */
    private static void layeredItem(BlockModelGenerators gen, Block block, Identifier[] models) {
        List<SelectItemModel.SwitchCase<Integer>> cases = new ArrayList<>();
        for (int h = 1; h < LayeredBlock.MAX_HEIGHT; h++) {
            cases.add(ItemModelUtils.when(h, ItemModelUtils.plainModel(models[h])));
        }
        gen.itemModelOutput.accept(block.asItem(), ItemModelUtils.select(new ComponentContents<>(ModRegistry.HEIGHT.get()),
                ItemModelUtils.plainModel(models[LayeredBlock.MAX_HEIGHT]), cases));
    }

    /** Built facing north (road side); LEFT corners lie towards west. RIGHT shapes are LEFT turned a quarter. */
    private static void curb(BlockModelGenerators gen, Block block, String texture) {
        TextureMapping tex = new TextureMapping().put(TextureSlot.ALL, material(texture)).put(TextureSlot.PARTICLE, material(texture));
        Identifier straight = boxes("", TextureSlot.ALL, curbBoxes(false, false)).create(block, tex, gen.modelOutput);
        Identifier outer = boxes("_outer", TextureSlot.ALL, curbBoxes(true, false)).create(block, tex, gen.modelOutput);
        Identifier inner = boxes("_inner", TextureSlot.ALL, curbBoxes(true, true)).create(block, tex, gen.modelOutput);
        gen.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(PropertyDispatch.initial(CurbBlock.FACING, CurbBlock.SHAPE)
                .generate((facing, shape) -> {
                    int turn = RoadSurfaceBlock.rotationFor(facing);
                    Identifier model = switch (shape) {
                        case STRAIGHT -> straight;
                        case OUTER_LEFT, OUTER_RIGHT -> outer;
                        case INNER_LEFT, INNER_RIGHT -> inner;
                    };
                    if (shape == CurbBlock.Shape.OUTER_RIGHT || shape == CurbBlock.Shape.INNER_RIGHT) {
                        turn = (turn + 1) & 3;
                    }
                    return BlockModelGenerators.plainVariant(model).with(Y_ROT[turn]).with(BlockModelGenerators.UV_LOCK);
                })));
        gen.registerSimpleItemModel(block, straight);
    }

    /** Edge rounded in three steps; at corners the lower (outer) or higher (inner) side wins. */
    private static float[][] curbBoxes(boolean corner, boolean inner) {
        float[] at = {0, 0.5F, 1.2F, 2.2F, 16};
        float[] height = {14, 15, 15.6F, 16};
        List<float[]> boxes = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            if (!corner) {
                boxes.add(new float[] {0, at[i], 16, at[i + 1], height[i]});
            } else if (inner) { // L towards the corner: everything up to at[i + 1] on both axes that is not lower
                boxes.add(new float[] {at[i], 0, at[i + 1], at[i + 1], height[i]});
                if (i > 0) {
                    boxes.add(new float[] {0, at[i], at[i], at[i + 1], height[i]});
                }
            } else {
                boxes.add(new float[] {at[i], at[i], 16, at[i + 1], height[i]});
                if (i < 3) {
                    boxes.add(new float[] {at[i], at[i + 1], at[i + 1], 16, height[i]});
                }
            }
        }
        return boxes.toArray(float[][]::new);
    }

    private static Material material(String id) {
        return new Material(Identifier.parse(id));
    }
}

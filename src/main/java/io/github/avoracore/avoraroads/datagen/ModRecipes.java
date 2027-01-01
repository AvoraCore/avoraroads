// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.datagen;

import io.github.avoracore.avoraroads.AvoraRoads;
import io.github.avoracore.avoraroads.ModRegistry;
import io.github.avoracore.avoraroads.block.CurbBlock;
import io.github.avoracore.avoraroads.block.SidewalkBlock;
import io.github.avoracore.avoraroads.block.RoadPart;
import io.github.avoracore.avoraroads.block.Surface;
import io.github.avoracore.avoraroads.machine.MachineKind;
import net.minecraft.advancements.Advancement;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.ItemLike;

/** Phase 1 recipes: plain crafting. Machine recipes and balancing follow in phases 5 and 6. */
public class ModRecipes extends RecipeProvider {
    public ModRecipes(BootstrapContext<Recipe<?>> recipes, BootstrapContext<Advancement> advancements) {
        super(recipes, advancements, AvoraRoads.MODID);
    }

    @Override
    protected void buildRecipes() {
        // 8 base + 1 modifier -> 8 surfaces
        shaped(RecipeCategory.BUILDING_BLOCKS, item(Surface.ASPHALT), 8)
                .pattern("XXX").pattern("XMX").pattern("XXX")
                .define('X', Items.GRAVEL).define('M', ItemTags.COALS)
                .unlockedBy("has_gravel", has(Items.GRAVEL)).save(output);
        ring(Surface.WORN_ASPHALT, item(Surface.ASPHALT), Items.BONE_MEAL);
        ring(Surface.DARK_ASPHALT, item(Surface.ASPHALT), Items.DYE.pick(DyeColor.BLACK));
        ring(Surface.RED_ASPHALT, item(Surface.ASPHALT), Items.DYE.pick(DyeColor.RED));
        ring(Surface.PATCHED_ASPHALT, item(Surface.ASPHALT), item(Surface.DARK_ASPHALT));
        ring(Surface.CONCRETE_SLAB, Items.SMOOTH_STONE, Items.SAND);
        ring(Surface.ROUGH_CONCRETE, Items.COBBLESTONE, Items.SAND);
        ring(Surface.COBBLE_PAVING, Items.COBBLESTONE, Items.GRAVEL);
        ring(Surface.CLINKER_PAVING, Items.BRICKS, Items.SAND);
        ring(Surface.INTERLOCK_PAVING, Items.STONE_BRICKS, Items.SAND);
        ring(Surface.CHIPPINGS, Items.GRAVEL, Items.FLINT);
        ring(Surface.RESIN_SURFACE, Items.SAND, Items.HONEYCOMB);
        // Vanilla materials: 2 blocks side by side -> 2 surfaces
        pair(Surface.STONE, Items.STONE);
        pair(Surface.GRAVEL, Items.GRAVEL);
        pair(Surface.DIRT, Items.DIRT);
        pair(Surface.SAND, Items.SAND);
        pair(Surface.GRASS, Items.GRASS_BLOCK);
        pair(Surface.GRANITE, Items.POLISHED_GRANITE);
        pair(Surface.CURB_STONE, ModRegistry.CURBS.get(CurbBlock.Type.CONCRETE).get());
        // Sidewalks from surfaces, curbs from stone, diagonal roads from two asphalt blocks
        pair(ModRegistry.SIDEWALKS.get(SidewalkBlock.Type.CONCRETE).get(), item(Surface.CONCRETE_SLAB));
        pair(ModRegistry.SIDEWALKS.get(SidewalkBlock.Type.PAVED).get(), item(Surface.INTERLOCK_PAVING));
        shaped(RecipeCategory.BUILDING_BLOCKS, ModRegistry.CURBS.get(CurbBlock.Type.CONCRETE).get(), 4)
                .pattern("XX").pattern("XX").define('X', item(Surface.ROUGH_CONCRETE))
                .unlockedBy("has_base", has(item(Surface.ROUGH_CONCRETE))).save(output);
        shaped(RecipeCategory.BUILDING_BLOCKS, ModRegistry.CURBS.get(CurbBlock.Type.GRANITE).get(), 4)
                .pattern("XX").pattern("XX").define('X', Items.POLISHED_GRANITE)
                .unlockedBy("has_base", has(Items.POLISHED_GRANITE)).save(output);
        shaped(RecipeCategory.BUILDING_BLOCKS, ModRegistry.DIAGONAL_ROAD.get(), 2)
                .pattern("X ").pattern(" X").define('X', item(Surface.ASPHALT))
                .unlockedBy("has_base", has(item(Surface.ASPHALT))).save(output);
        // Decoration: iron-based, survival craftable
        shaped(RecipeCategory.DECORATIONS, ModRegistry.BOLLARD.get(), 4)
                .pattern("I").pattern("R").pattern("I").define('I', Items.IRON_INGOT).define('R', Items.DYE.pick(DyeColor.RED))
                .unlockedBy("has_iron", has(Items.IRON_INGOT)).save(output);
        shaped(RecipeCategory.DECORATIONS, ModRegistry.DELINEATOR.get(), 4)
                .pattern("O").pattern("W").pattern("N").define('O', Items.DYE.pick(DyeColor.ORANGE)).define('W', Items.DYE.pick(DyeColor.WHITE)).define('N', Items.IRON_NUGGET)
                .unlockedBy("has_iron", has(Items.IRON_INGOT)).save(output);
        shaped(RecipeCategory.DECORATIONS, ModRegistry.GUARD_RAIL.get(), 6)
                .pattern("III").pattern("N N").define('I', Items.IRON_INGOT).define('N', Items.IRON_NUGGET)
                .unlockedBy("has_iron", has(Items.IRON_INGOT)).save(output);
        shaped(RecipeCategory.DECORATIONS, ModRegistry.ROAD_FENCE.get(), 16)
                .pattern("III").pattern("III").define('I', Items.IRON_BARS)
                .unlockedBy("has_bars", has(Items.IRON_BARS)).save(output);
        shaped(RecipeCategory.DECORATIONS, ModRegistry.LAMP_POST.get(), 4)
                .pattern("I").pattern("I").pattern("I").define('I', Items.IRON_INGOT)
                .unlockedBy("has_iron", has(Items.IRON_INGOT)).save(output);
        shaped(RecipeCategory.DECORATIONS, ModRegistry.STREET_LAMP.get())
                .pattern("III").pattern(" G ").pattern(" P ").define('I', Items.IRON_INGOT).define('G', Items.GLOWSTONE).define('P', ModRegistry.LAMP_POST.get())
                .unlockedBy("has_post", has(ModRegistry.LAMP_POST.get())).save(output);
        shaped(RecipeCategory.DECORATIONS, ModRegistry.MAST_BASE.get(), 2)
                .pattern("P").pattern("S").define('P', ModRegistry.LAMP_POST.get()).define('S', Items.SMOOTH_STONE)
                .unlockedBy("has_post", has(ModRegistry.LAMP_POST.get())).save(output);
        shaped(RecipeCategory.DECORATIONS, ModRegistry.MAST_LAMP.get(), 2)
                .pattern("GI").pattern(" P").define('P', ModRegistry.LAMP_POST.get()).define('G', Items.GLOWSTONE).define('I', Items.IRON_INGOT)
                .unlockedBy("has_post", has(ModRegistry.LAMP_POST.get())).save(output);
        shaped(RecipeCategory.DECORATIONS, ModRegistry.DOUBLE_MAST_LAMP.get(), 2)
                .pattern("GIG").pattern(" P ").define('P', ModRegistry.LAMP_POST.get()).define('G', Items.GLOWSTONE).define('I', Items.IRON_INGOT)
                .unlockedBy("has_post", has(ModRegistry.LAMP_POST.get())).save(output);
        for (RoadPart p : RoadPart.values()) {
            switch (p) {
                case STEEL_BOLLARD -> part(p, Items.IRON_INGOT, Items.IRON_NUGGET);
                case SAFETY_BOLLARD -> part(p, Items.IRON_INGOT, Items.DYE.pick(DyeColor.YELLOW));
                case STONE_BOLLARD -> part(p, Items.SMOOTH_STONE, Items.IRON_NUGGET);
                case CAST_IRON_BOLLARD -> part(p, Items.IRON_INGOT, Items.DYE.pick(DyeColor.BLACK));
                case LANE_POST -> part(p, Items.IRON_NUGGET, Items.DYE.pick(DyeColor.ORANGE));
                case ISLAND_BEACON -> part(p, Items.IRON_INGOT, Items.GLOWSTONE_DUST);
                case TRAFFIC_CONE -> part(p, Items.CLAY_BALL, Items.DYE.pick(DyeColor.ORANGE));
                case BARRICADE -> part(p, Items.STICK, Items.DYE.pick(DyeColor.RED));
                case CONCRETE_BARRIER -> part(p, Items.SMOOTH_STONE, Items.IRON_INGOT);
                case WEATHERED_BARRIER -> part(p, Items.COBBLESTONE, Items.IRON_INGOT);
                case RED_WATER_BARRIER -> part(p, Items.CLAY_BALL, Items.DYE.pick(DyeColor.RED));
                case WHITE_WATER_BARRIER -> part(p, Items.CLAY_BALL, Items.DYE.pick(DyeColor.WHITE));
                case SPEED_BUMP -> part(p, Items.COAL, Items.DYE.pick(DyeColor.YELLOW));
                case CONCRETE_BUMP -> part(p, Items.COBBLESTONE, Items.GRAVEL);
                case YELLOW_LANE_DIVIDER -> part(p, Items.IRON_NUGGET, Items.DYE.pick(DyeColor.YELLOW));
                case WHITE_LANE_DIVIDER -> part(p, Items.IRON_NUGGET, Items.DYE.pick(DyeColor.WHITE));
                case WHITE_STUD -> part(p, Items.GLASS_PANE, Items.DYE.pick(DyeColor.WHITE));
                case YELLOW_STUD -> part(p, Items.GLASS_PANE, Items.DYE.pick(DyeColor.YELLOW));
                case RED_STUD -> part(p, Items.GLASS_PANE, Items.DYE.pick(DyeColor.RED));
                case GREEN_STUD -> part(p, Items.GLASS_PANE, Items.DYE.pick(DyeColor.GREEN));
                case BLUE_STUD -> part(p, Items.GLASS_PANE, Items.DYE.pick(DyeColor.BLUE));
                case MANHOLE -> part(p, Items.IRON_INGOT, Items.COBBLESTONE);
                case STORM_DRAIN -> part(p, Items.IRON_BARS, Items.IRON_NUGGET);
                case CHANNEL_DRAIN -> part(p, Items.IRON_BARS, Items.STONE);
                case WALKWAY_GRATING -> part(p, Items.IRON_BARS, Items.DYE.pick(DyeColor.YELLOW));
                case RAILING -> part(p, Items.IRON_BARS, Items.IRON_INGOT);
                case GLASS_NOISE_BARRIER -> part(p, Items.GLASS, Items.IRON_INGOT);
                case NOISE_BARRIER -> part(p, Items.IRON_INGOT, Items.DYE.pick(DyeColor.GREEN));
            }
        }
        // Machines
        shaped(RecipeCategory.MISC, ModRegistry.MACHINES.get(MachineKind.TAR_STILL).get())
                .pattern("III").pattern("IFI").pattern("IBI").define('I', Items.IRON_INGOT).define('F', Items.FURNACE).define('B', Items.BUCKET)
                .unlockedBy("has_iron", has(Items.IRON_INGOT)).save(output);
        shaped(RecipeCategory.MISC, ModRegistry.MACHINES.get(MachineKind.ROAD_FACTORY).get())
                .pattern("III").pattern("PCP").pattern("III").define('I', Items.IRON_INGOT).define('P', Items.PISTON).define('C', Items.CAULDRON)
                .unlockedBy("has_iron", has(Items.IRON_INGOT)).save(output);
        shaped(RecipeCategory.MISC, ModRegistry.MACHINES.get(MachineKind.COMPACTOR).get())
                .pattern("IPI").pattern("ISI").pattern("III").define('I', Items.IRON_INGOT).define('P', Items.PISTON).define('S', Items.SMOOTH_STONE)
                .unlockedBy("has_iron", has(Items.IRON_INGOT)).save(output);
        shaped(RecipeCategory.MISC, ModRegistry.MACHINES.get(MachineKind.DECOR_WORKBENCH).get())
                .pattern("III").pattern("ICI").define('I', Items.IRON_INGOT).define('C', Items.CRAFTING_TABLE)
                .unlockedBy("has_iron", has(Items.IRON_INGOT)).save(output);
        // Traffic
        shaped(RecipeCategory.DECORATIONS, ModRegistry.POLE.get(), 4)
                .pattern("N").pattern("P").pattern("N").define('N', Items.IRON_NUGGET).define('P', ModRegistry.LAMP_POST.get())
                .unlockedBy("has_post", has(ModRegistry.LAMP_POST.get())).save(output);
        shaped(RecipeCategory.REDSTONE, ModRegistry.TRAFFIC_SIGNAL.get())
                .pattern("IRI").pattern("ILI").pattern("IGI").define('I', Items.IRON_NUGGET).define('R', Items.DYE.pick(DyeColor.RED))
                .define('L', Items.REDSTONE_LAMP).define('G', Items.DYE.pick(DyeColor.GREEN))
                .unlockedBy("has_lamp", has(Items.REDSTONE_LAMP)).save(output);
        shaped(RecipeCategory.REDSTONE, ModRegistry.CROSSING_SIGNAL.get())
                .pattern("R").pattern("L").pattern("G").define('R', Items.DYE.pick(DyeColor.RED)).define('L', Items.REDSTONE_LAMP)
                .define('G', Items.DYE.pick(DyeColor.GREEN))
                .unlockedBy("has_lamp", has(Items.REDSTONE_LAMP)).save(output);
        shaped(RecipeCategory.REDSTONE, ModRegistry.SIGNAL_CONTROLLER.get())
                .pattern("III").pattern("CTC").pattern("III").define('I', Items.IRON_INGOT).define('C', Items.COMPARATOR).define('T', Items.CLOCK)
                .unlockedBy("has_comparator", has(Items.COMPARATOR)).save(output);
        DyeColor[] signDyes = {DyeColor.RED, DyeColor.ORANGE, DyeColor.WHITE, DyeColor.GREEN};
        int i = 0;
        for (var e : ModRegistry.POLE_SIGNS.entrySet()) {
            shaped(RecipeCategory.DECORATIONS, e.getValue().get(), 2)
                    .pattern("D").pattern("I").pattern("N").define('I', Items.IRON_INGOT).define('N', Items.IRON_NUGGET).define('D', Items.DYE.pick(signDyes[i++]))
                    .unlockedBy("has_iron", has(Items.IRON_INGOT)).save(output);
        }
        shaped(RecipeCategory.DECORATIONS, ModRegistry.ROAD_SIGN.get(), 4)
                .pattern("II").pattern("RW").define('I', Items.IRON_INGOT).define('R', Items.DYE.pick(DyeColor.RED)).define('W', Items.DYE.pick(DyeColor.WHITE))
                .unlockedBy("has_iron", has(Items.IRON_INGOT)).save(output);
        // Paint roller: wool drum on a stick, iron bracket
        shaped(RecipeCategory.TOOLS, ModRegistry.PAINT_ROLLER.get())
                .pattern("WW").pattern("I ").pattern("S ")
                .define('W', ItemTags.WOOL).define('I', Items.IRON_INGOT).define('S', Items.STICK)
                .unlockedBy("has_wool", has(ItemTags.WOOL)).save(output);
    }

    /** Two of the base and one accent make four; every pair is used once. */
    private void part(RoadPart part, ItemLike base, ItemLike accent) {
        shapeless(RecipeCategory.DECORATIONS, ModRegistry.PARTS.get(part).get(), 4).requires(base, 2).requires(accent)
                .unlockedBy("has_base", has(base)).save(output);
    }

    private void ring(Surface result, ItemLike base, ItemLike modifier) {
        shaped(RecipeCategory.BUILDING_BLOCKS, item(result), 8)
                .pattern("XXX").pattern("XMX").pattern("XXX")
                .define('X', base).define('M', modifier)
                .unlockedBy("has_base", has(base)).save(output);
    }

    private void pair(Surface result, ItemLike material) {
        pair(item(result), material);
    }

    private void pair(ItemLike result, ItemLike material) {
        shaped(RecipeCategory.BUILDING_BLOCKS, result, 2)
                .pattern("XX")
                .define('X', material)
                .unlockedBy("has_material", has(material)).save(output);
    }

    private static Item item(Surface s) {
        return ModRegistry.SURFACE_ITEMS.get(s).get();
    }
}

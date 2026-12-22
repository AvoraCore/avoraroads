// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads;

import com.mojang.serialization.Codec;
import net.minecraft.ChatFormatting;
import net.neoforged.neoforge.event.RegisterTooltipAppendersEvent;
import io.github.avoracore.avoraroads.block.LayeredBlock;
import io.github.avoracore.avoraroads.block.MastLampBlock;
import io.github.avoracore.avoraroads.block.RoadPart;
import io.github.avoracore.avoraroads.block.RoadSurfaceBlock;
import net.minecraft.world.item.BlockItem;
import io.github.avoracore.avoraroads.block.CurbBlock;
import io.github.avoracore.avoraroads.traffic.PoleBlock;
import io.github.avoracore.avoraroads.traffic.PoleSignBlock;
import io.github.avoracore.avoraroads.traffic.PoleSignBlockEntity;
import io.github.avoracore.avoraroads.traffic.RoadSign;
import io.github.avoracore.avoraroads.traffic.RoadSignBlock;
import io.github.avoracore.avoraroads.traffic.RoadSignItem;
import io.github.avoracore.avoraroads.traffic.RoadSignMenu;
import io.github.avoracore.avoraroads.traffic.SignalControllerBlock;
import io.github.avoracore.avoraroads.traffic.SignalControllerBlockEntity;
import io.github.avoracore.avoraroads.traffic.SignalControllerMenu;
import io.github.avoracore.avoraroads.traffic.TrafficSignalBlock;
import io.github.avoracore.avoraroads.machine.MachineBlock;
import io.github.avoracore.avoraroads.machine.MachineBlockEntity;
import io.github.avoracore.avoraroads.machine.MachineKind;
import io.github.avoracore.avoraroads.machine.MachineMenu;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import io.github.avoracore.avoraroads.block.DecoBlock;
import java.util.List;
import java.util.function.UnaryOperator;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import io.github.avoracore.avoraroads.block.DiagonalRoadBlock;
import io.github.avoracore.avoraroads.block.DiagonalRoadBlockEntity;
import io.github.avoracore.avoraroads.block.SidewalkBlock;
import io.github.avoracore.avoraroads.block.Surface;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import io.github.avoracore.avoraroads.marking.Marking;
import io.github.avoracore.avoraroads.marking.MarkingBlockEntity;
import io.github.avoracore.avoraroads.marking.PaintRollerItem;
import io.github.avoracore.avoraroads.marking.PaintRollerMenu;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRegistry {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(AvoraRoads.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(AvoraRoads.MODID);
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, AvoraRoads.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, AvoraRoads.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, AvoraRoads.MODID);

    /** Height in pixels a surface item places (1..16). Missing = 16. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> HEIGHT = COMPONENTS.registerComponentType("height",
            b -> b.persistent(Codec.intRange(1, LayeredBlock.MAX_HEIGHT)).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** Pattern and colour a paint roller paints. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Marking.RollerSettings>> ROLLER_SETTINGS = COMPONENTS.registerComponentType(
            "roller_settings", b -> b.persistent(Marking.RollerSettings.CODEC).networkSynchronized(Marking.RollerSettings.STREAM_CODEC));

    public static final Map<Surface, DeferredBlock<RoadSurfaceBlock>> SURFACES = new EnumMap<>(Surface.class);
    public static final Map<Surface, DeferredItem<BlockItem>> SURFACE_ITEMS = new EnumMap<>(Surface.class);

    static {
        for (Surface s : Surface.values()) {
            DeferredBlock<RoadSurfaceBlock> block = BLOCKS.registerBlock(s.id, RoadSurfaceBlock::new, p -> {
                p.mapColor(s.mapColor).sound(s.sound());
                return s.hard ? p.strength(1.5F, 6.0F).requiresCorrectToolForDrops() : p.strength(0.6F);
            });
            SURFACES.put(s, block);
            SURFACE_ITEMS.put(s, ITEMS.registerSimpleBlockItem(block));
        }
    }

    public static final Map<SidewalkBlock.Type, DeferredBlock<SidewalkBlock>> SIDEWALKS = new EnumMap<>(SidewalkBlock.Type.class);
    public static final Map<CurbBlock.Type, DeferredBlock<CurbBlock>> CURBS = new EnumMap<>(CurbBlock.Type.class);

    static {
        for (SidewalkBlock.Type t : SidewalkBlock.Type.values()) {
            DeferredBlock<SidewalkBlock> b = BLOCKS.registerBlock(t.id, SidewalkBlock::new,
                    p -> p.mapColor(MapColor.STONE).sound(SoundType.STONE).strength(1.5F, 6.0F).requiresCorrectToolForDrops());
            SIDEWALKS.put(t, b);
            ITEMS.registerSimpleBlockItem(b);
        }
        for (CurbBlock.Type t : CurbBlock.Type.values()) {
            DeferredBlock<CurbBlock> b = BLOCKS.registerBlock(t.id, CurbBlock::new,
                    p -> p.mapColor(MapColor.STONE).sound(SoundType.STONE).strength(1.5F, 6.0F).requiresCorrectToolForDrops());
            CURBS.put(t, b);
            ITEMS.registerSimpleBlockItem(b);
        }
    }

    public static final DeferredBlock<DiagonalRoadBlock> DIAGONAL_ROAD = BLOCKS.registerBlock("diagonal_road", DiagonalRoadBlock::new,
            p -> p.mapColor(MapColor.COLOR_BLACK).sound(SoundType.STONE).strength(1.5F, 6.0F).requiresCorrectToolForDrops());
    public static final DeferredItem<BlockItem> DIAGONAL_ROAD_ITEM = ITEMS.registerSimpleBlockItem(DIAGONAL_ROAD);

    // Decoration
    private static UnaryOperator<BlockBehaviour.Properties> metal() {
        return p -> p.mapColor(MapColor.METAL).sound(SoundType.METAL).strength(2.0F, 6.0F).requiresCorrectToolForDrops().noOcclusion();
    }

    public static final DeferredBlock<DecoBlock> BOLLARD = BLOCKS.registerBlock("bollard",
            p -> new DecoBlock(p, Block.box(5, 0, 5, 11, 14, 11)), p -> metal().apply(p).dynamicShape());
    public static final DeferredBlock<DecoBlock.Directional> DELINEATOR = BLOCKS.registerBlock("delineator_post",
            p -> new DecoBlock.Directional(p, Block.box(6, 0, 6, 10, 16, 10)), p -> metal().apply(p).dynamicShape());
    public static final DeferredBlock<FenceBlock> GUARD_RAIL = BLOCKS.registerBlock("guard_rail", FenceBlock::new, metal());
    public static final DeferredBlock<FenceBlock> ROAD_FENCE = BLOCKS.registerBlock("road_fence", FenceBlock::new, metal());
    public static final DeferredBlock<DecoBlock> LAMP_POST = BLOCKS.registerBlock("lamp_post",
            p -> new DecoBlock(p, Block.box(7, 0, 7, 9, 16, 9)), metal());
    public static final DeferredBlock<DecoBlock> STREET_LAMP = BLOCKS.registerBlock("street_lamp",
            p -> new DecoBlock(p, Block.box(4, 0, 4, 12, 14, 12)), p -> metal().apply(p).lightLevel(s -> 15));
    public static final DeferredBlock<DecoBlock> MAST_BASE = BLOCKS.registerBlock("mast_base",
            p -> new DecoBlock(p, Block.box(5, 0, 5, 11, 16, 11)), metal());
    public static final DeferredBlock<MastLampBlock> MAST_LAMP = BLOCKS.registerBlock("mast_lamp",
            p -> new MastLampBlock(p, false), p -> metal().apply(p).lightLevel(s -> 12).randomTicks());
    public static final DeferredBlock<MastLampBlock> DOUBLE_MAST_LAMP = BLOCKS.registerBlock("double_mast_lamp",
            p -> new MastLampBlock(p, true), p -> metal().apply(p).lightLevel(s -> 12).randomTicks());
    public static final DeferredBlock<MastLampBlock.Pool> LIGHT_POOL = BLOCKS.registerBlock("light_pool", MastLampBlock.Pool::new,
            p -> p.replaceable().noCollision().noOcclusion().noLootTable().instabreak().lightLevel(s -> 15).randomTicks().pushReaction(PushReaction.DESTROY));

    public static final Map<RoadPart, DeferredBlock<? extends Block>> PARTS = new EnumMap<>(RoadPart.class);

    static {
        for (RoadPart part : RoadPart.values()) {
            UnaryOperator<BlockBehaviour.Properties> props = p -> metal().apply(p).lightLevel(s -> part == RoadPart.ISLAND_BEACON ? 7 : 0);
            UnaryOperator<BlockBehaviour.Properties> grounded = p -> props.apply(p).dynamicShape();
            PARTS.put(part, switch (part.kind) {
                case FIXED -> BLOCKS.registerBlock(part.id, p -> new DecoBlock(p, part.shape), grounded);
                case FACING -> BLOCKS.registerBlock(part.id, p -> new DecoBlock.Directional(p, part.shape), grounded);
                case FENCE -> BLOCKS.registerBlock(part.id, FenceBlock::new, props);
            });
        }
    }

    public static final List<DeferredBlock<? extends Block>> DECO = java.util.stream.Stream.<DeferredBlock<? extends Block>>concat(
            java.util.stream.Stream.of(BOLLARD, DELINEATOR, GUARD_RAIL, ROAD_FENCE, LAMP_POST, STREET_LAMP, MAST_BASE, MAST_LAMP, DOUBLE_MAST_LAMP),
            PARTS.values().stream()).toList();
    /** What the decor workbench makes; the street lamp keeps its glowstone recipe. */
    public static final List<DeferredBlock<? extends Block>> WORKBENCH_DECO = List.of(BOLLARD, DELINEATOR, GUARD_RAIL, ROAD_FENCE, LAMP_POST);

    static {
        DECO.forEach(ITEMS::registerSimpleBlockItem);
    }

    // Tar fluid
    public static final DeferredRegister<FluidType> FLUID_TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, AvoraRoads.MODID);
    public static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, AvoraRoads.MODID);
    public static final DeferredHolder<FluidType, FluidType> TAR_TYPE = FLUID_TYPES.register("tar", () -> new FluidType(FluidType.Properties.create()
            .descriptionId("block.avoraroads.tar").density(3000).viscosity(6000).canSwim(false)
            .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL).sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)));
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Source> TAR = FLUIDS.register("tar", () -> new BaseFlowingFluid.Source(tarProperties()));
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> FLOWING_TAR = FLUIDS.register("flowing_tar", () -> new BaseFlowingFluid.Flowing(tarProperties()));
    public static final DeferredBlock<LiquidBlock> TAR_BLOCK = BLOCKS.registerBlock("tar", p -> new LiquidBlock(TAR.get(), p),
            p -> p.mapColor(MapColor.COLOR_BLACK).replaceable().noCollision().strength(100.0F).pushReaction(PushReaction.DESTROY).noLootTable().liquid().sound(SoundType.EMPTY));
    public static final DeferredItem<BucketItem> TAR_BUCKET = ITEMS.registerItem("tar_bucket", p -> new BucketItem(TAR.get(), p),
            p -> p.craftRemainder(Items.BUCKET).stacksTo(1));

    private static BaseFlowingFluid.Properties tarProperties() {
        return new BaseFlowingFluid.Properties(TAR_TYPE, TAR, FLOWING_TAR).bucket(TAR_BUCKET).block(TAR_BLOCK)
                .slopeFindDistance(2).levelDecreasePerBlock(2).tickRate(30);
    }

    // Machines
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Surface>> SURFACE = COMPONENTS.registerComponentType("surface",
            b -> b.persistent(StringRepresentable.fromValues(Surface::values)).networkSynchronized(NeoForgeStreamCodecs.enumCodec(Surface.class)));
    public static final DeferredItem<Item> ROAD_FRAGMENT = ITEMS.registerSimpleItem("road_fragment");
    public static final Map<MachineKind, DeferredBlock<MachineBlock>> MACHINES = new EnumMap<>(MachineKind.class);
    public static final DeferredRegister<MenuType<?>> MENU_TYPES = DeferredRegister.create(Registries.MENU, AvoraRoads.MODID);
    public static final Map<MachineKind, DeferredHolder<MenuType<?>, MenuType<MachineMenu>>> MENUS = new EnumMap<>(MachineKind.class);

    static {
        for (MachineKind k : MachineKind.values()) {
            DeferredBlock<MachineBlock> b = BLOCKS.registerBlock(k.id, p -> new MachineBlock(p, k),
                    p -> p.mapColor(MapColor.METAL).sound(SoundType.METAL).strength(3.5F, 6.0F).requiresCorrectToolForDrops().noOcclusion());
            MACHINES.put(k, b);
            ITEMS.registerSimpleBlockItem(b);
            MENUS.put(k, MENU_TYPES.register(k.id, () -> IMenuTypeExtension.create((id, inv, buf) -> new MachineMenu(id, inv, k))));
        }
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MachineBlockEntity>> MACHINE_BE = BLOCK_ENTITIES.register("machine",
            () -> new BlockEntityType<>(MachineBlockEntity::new, MACHINES.values().stream().map(b -> (Block) b.get()).collect(Collectors.toSet())));

    // Traffic
    private static UnaryOperator<BlockBehaviour.Properties> traffic() {
        return p -> p.mapColor(MapColor.METAL).sound(SoundType.METAL).strength(2.0F, 6.0F).requiresCorrectToolForDrops().noOcclusion();
    }

    public static final DeferredBlock<PoleBlock> POLE = BLOCKS.registerBlock("pole", PoleBlock::new, traffic());
    public static final DeferredBlock<TrafficSignalBlock> TRAFFIC_SIGNAL = BLOCKS.registerBlock("traffic_signal",
            p -> new TrafficSignalBlock(p, false), p -> traffic().apply(p).lightLevel(TrafficSignalBlock::lightLevel));
    public static final DeferredBlock<TrafficSignalBlock> CROSSING_SIGNAL = BLOCKS.registerBlock("crossing_signal",
            p -> new TrafficSignalBlock(p, true), p -> traffic().apply(p).lightLevel(TrafficSignalBlock::lightLevel));
    public static final DeferredBlock<SignalControllerBlock> SIGNAL_CONTROLLER = BLOCKS.registerBlock("signal_controller",
            SignalControllerBlock::new, traffic());
    public static final Map<PoleSignBlock.Kind, DeferredBlock<PoleSignBlock>> POLE_SIGNS = new EnumMap<>(PoleSignBlock.Kind.class);

    static {
        for (PoleSignBlock.Kind k : PoleSignBlock.Kind.values()) {
            POLE_SIGNS.put(k, BLOCKS.registerBlock(k.id, p -> new PoleSignBlock(p, k), traffic()));
        }
    }

    public static final List<DeferredBlock<? extends Block>> TRAFFIC = java.util.stream.Stream.concat(
            java.util.stream.Stream.of(POLE, TRAFFIC_SIGNAL, CROSSING_SIGNAL, SIGNAL_CONTROLLER), POLE_SIGNS.values().stream()).toList();

    static {
        TRAFFIC.forEach(ITEMS::registerSimpleBlockItem);
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SignalControllerBlockEntity>> SIGNAL_CONTROLLER_BE = BLOCK_ENTITIES.register(
            "signal_controller", () -> new BlockEntityType<>(SignalControllerBlockEntity::new, SIGNAL_CONTROLLER.get()));
    public static final DeferredHolder<MenuType<?>, MenuType<SignalControllerMenu>> SIGNAL_CONTROLLER_MENU = MENU_TYPES.register("signal_controller",
            () -> IMenuTypeExtension.create((id, inv, buf) -> new SignalControllerMenu(id)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PoleSignBlockEntity>> POLE_SIGN_BE = BLOCK_ENTITIES.register("pole_sign",
            () -> new BlockEntityType<>(PoleSignBlockEntity::new, POLE_SIGNS.get(PoleSignBlock.Kind.SPEED_LIMIT).get(), POLE_SIGNS.get(PoleSignBlock.Kind.ROUTE).get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DiagonalRoadBlockEntity>> DIAGONAL_BE = BLOCK_ENTITIES.register("diagonal_road",
            () -> new BlockEntityType<>(DiagonalRoadBlockEntity::new, DIAGONAL_ROAD.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MarkingBlockEntity>> MARKING_BE = BLOCK_ENTITIES.register("marking",
            () -> new BlockEntityType<>(MarkingBlockEntity::new, SURFACES.values().stream().map(b -> (Block) b.get()).collect(Collectors.toSet())));

    public static final DeferredBlock<RoadSignBlock> ROAD_SIGN = BLOCKS.registerBlock("road_sign", RoadSignBlock::new, traffic());
    public static final DeferredItem<RoadSignItem> ROAD_SIGN_ITEM = ITEMS.registerItem("road_sign", p -> new RoadSignItem(ROAD_SIGN.get(), p),
            p -> p.useBlockDescriptionPrefix());
    public static final DeferredHolder<MenuType<?>, MenuType<RoadSignMenu>> ROAD_SIGN_MENU = MENU_TYPES.register("road_sign",
            () -> new MenuType<>((id, inv) -> new RoadSignMenu(id), FeatureFlags.VANILLA_SET));
    public static final DeferredHolder<MenuType<?>, MenuType<PaintRollerMenu>> PAINT_ROLLER_MENU = MENU_TYPES.register("paint_roller",
            () -> new MenuType<>((id, inv) -> new PaintRollerMenu(id), FeatureFlags.VANILLA_SET));
    public static final DeferredItem<PaintRollerItem> PAINT_ROLLER = ITEMS.registerItem("paint_roller", PaintRollerItem::new,
            p -> p.durability(512).component(ROLLER_SETTINGS.get(), Marking.RollerSettings.DEFAULT));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> SURFACES_TAB = TABS.register("surfaces", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.avoraroads.surfaces"))
            .icon(() -> SURFACE_ITEMS.get(Surface.ASPHALT).get().getDefaultInstance())
            .displayItems((params, out) -> {
                SURFACE_ITEMS.values().forEach(i -> out.accept(i.get()));
                for (DeferredItem<BlockItem> i : SURFACE_ITEMS.values()) {
                    ItemStack layer = new ItemStack(i.get());
                    layer.set(HEIGHT.get(), 1);
                    out.accept(layer);
                }
                SIDEWALKS.values().forEach(b -> {
                    out.accept(b.get());
                    ItemStack low = new ItemStack(b.get());
                    low.set(HEIGHT.get(), 2);
                    out.accept(low);
                });
                CURBS.values().forEach(b -> out.accept(b.get()));
                out.accept(DIAGONAL_ROAD.get());
            })
            .build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MARKINGS_TAB = TABS.register("markings", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.avoraroads.markings"))
            .icon(() -> PAINT_ROLLER.get().getDefaultInstance())
            .withTabsBefore(ResourceKey.create(Registries.CREATIVE_MODE_TAB, SURFACES_TAB.getId()))
            .displayItems((params, out) -> {
                for (Marking.Color c : Marking.Color.values()) {
                    ItemStack roller = new ItemStack(PAINT_ROLLER.get());
                    roller.set(ROLLER_SETTINGS.get(), new Marking.RollerSettings(Marking.Pattern.CENTER_LINE, c));
                    out.accept(roller);
                }
            })
            .build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> DECO_TAB = TABS.register("deco", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.avoraroads.deco"))
            .icon(() -> new ItemStack(STREET_LAMP.get()))
            .withTabsBefore(ResourceKey.create(Registries.CREATIVE_MODE_TAB, MARKINGS_TAB.getId()))
            .displayItems((params, out) -> DECO.forEach(b -> out.accept(b.get())))
            .build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MACHINES_TAB = TABS.register("machines", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.avoraroads.machines"))
            .icon(() -> new ItemStack(MACHINES.get(MachineKind.TAR_STILL).get()))
            .withTabsBefore(ResourceKey.create(Registries.CREATIVE_MODE_TAB, DECO_TAB.getId()))
            .displayItems((params, out) -> {
                MACHINES.values().forEach(b -> out.accept(b.get()));
                out.accept(TAR_BUCKET.get());
                for (Surface s : Surface.values()) {
                    out.accept(MachineBlockEntity.fragments(s, 1));
                }
            })
            .build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TRAFFIC_TAB = TABS.register("traffic", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.avoraroads.traffic"))
            .icon(() -> new ItemStack(TRAFFIC_SIGNAL.get()))
            .withTabsBefore(ResourceKey.create(Registries.CREATIVE_MODE_TAB, MACHINES_TAB.getId()))
            .displayItems((params, out) -> TRAFFIC.forEach(b -> out.accept(b.get())))
            .build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> SIGNS_TAB = TABS.register("signs", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.avoraroads.signs"))
            .icon(() -> new ItemStack(ROAD_SIGN.get()))
            .withTabsBefore(ResourceKey.create(Registries.CREATIVE_MODE_TAB, TRAFFIC_TAB.getId()))
            .displayItems((params, out) -> {
                for (RoadSign s : RoadSign.values()) {
                    out.accept(RoadSignBlock.stack(s));
                }
            })
            .build());

    private ModRegistry() {}

    static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        COMPONENTS.register(bus);
        BLOCK_ENTITIES.register(bus);
        TABS.register(bus);
        FLUID_TYPES.register(bus);
        FLUIDS.register(bus);
        MENU_TYPES.register(bus);
        bus.addListener((RegisterTooltipAppendersEvent e) -> e.registerComponentAppenderAfterAll(SURFACE, (stack, ctx, display, player, flag, out) -> {
            Surface s = stack.get(SURFACE.get());
            if (s != null) {
                out.accept(Component.translatable("block.avoraroads." + s.id).withStyle(ChatFormatting.GRAY));
            }
        }));
        bus.addListener((RegisterTooltipAppendersEvent e) -> e.registerComponentAppenderAfterAll(HEIGHT, (stack, ctx, display, player, flag, out) -> {
            Integer h = stack.get(HEIGHT.get());
            if (h != null) {
                out.accept(Component.translatable("tooltip.avoraroads.height", h).withStyle(ChatFormatting.GRAY));
            }
        }));
        bus.addListener((RegisterTooltipAppendersEvent e) -> e.registerComponentAppenderAfterAll(ROLLER_SETTINGS, (stack, ctx, display, player, flag, out) -> {
            Marking.RollerSettings s = stack.get(ROLLER_SETTINGS.get());
            if (s != null) {
                out.accept(PaintRollerItem.describe(s).withStyle(ChatFormatting.GRAY));
                out.accept(Component.translatable("tooltip.avoraroads.roller_help").withStyle(ChatFormatting.DARK_GRAY));
            }
        }));
    }
}

// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.gametest;

import io.github.avoracore.avoraroads.AvoraRoads;
import io.github.avoracore.avoraroads.ModRegistry;
import io.github.avoracore.avoraroads.block.DecoBlock;
import io.github.avoracore.avoraroads.block.RoadPart;
import io.github.avoracore.avoraroads.block.LayeredBlock;
import io.github.avoracore.avoraroads.block.RoadSurfaceBlock;
import io.github.avoracore.avoraroads.block.Surface;
import io.github.avoracore.avoraroads.block.CurbBlock;
import io.github.avoracore.avoraroads.block.DiagonalRoadBlock;
import io.github.avoracore.avoraroads.block.DiagonalRoadBlockEntity;
import io.github.avoracore.avoraroads.block.SidewalkBlock;
import io.github.avoracore.avoraroads.machine.MachineBlockEntity;
import io.github.avoracore.avoraroads.traffic.PoleBlock;
import io.github.avoracore.avoraroads.traffic.PoleMountedBlock;
import io.github.avoracore.avoraroads.traffic.PoleSignBlock;
import io.github.avoracore.avoraroads.traffic.RoadSign;
import io.github.avoracore.avoraroads.traffic.RoadSignBlock;
import io.github.avoracore.avoraroads.traffic.RoadSignMenu;
import io.github.avoracore.avoraroads.traffic.SignalControllerBlockEntity;
import io.github.avoracore.avoraroads.traffic.TrafficSignalBlock;
import io.github.avoracore.avoraroads.machine.MachineKind;
import io.github.avoracore.avoraroads.marking.Marking;
import net.minecraft.world.level.block.state.BlockState;
import io.github.avoracore.avoraroads.marking.MarkingBlockEntity;
import io.github.avoracore.avoraroads.marking.PaintRollerItem;
import io.github.avoracore.avoraroads.marking.PaintRollerMenu;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class SurfaceGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS = DeferredRegister.create(Registries.TEST_FUNCTION, AvoraRoads.MODID);

    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STACKING =
            FUNCTIONS.register("surface_stacking", () -> SurfaceGameTests::stacking);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PAINTING =
            FUNCTIONS.register("marking_paint_rotate_erase", () -> SurfaceGameTests::painting);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIDEWALK =
            FUNCTIONS.register("sidewalk_connects_and_stacks", () -> SurfaceGameTests::sidewalk);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CURB =
            FUNCTIONS.register("curb_corner_shapes", () -> SurfaceGameTests::curb);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DIAGONAL =
            FUNCTIONS.register("diagonal_adopts_neighbours", () -> SurfaceGameTests::diagonal);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TRAFFIC =
            FUNCTIONS.register("traffic_poles_signals_signs", () -> SurfaceGameTests::traffic);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TAR_STILL =
            FUNCTIONS.register("tar_still_fills_bucket", () -> SurfaceGameTests::tarStill);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FACTORY_COMPACTOR =
            FUNCTIONS.register("factory_and_compactor", () -> SurfaceGameTests::factoryCompactor);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKBENCH =
            FUNCTIONS.register("decor_workbench_crafts", () -> SurfaceGameTests::workbench);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DECO =
            FUNCTIONS.register("deco_rail_connects_lamp_lights", () -> SurfaceGameTests::deco);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MARKED_STACKING =
            FUNCTIONS.register("marking_survives_stacking", () -> SurfaceGameTests::markedStacking);

    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ROAD_SIGNS =
            FUNCTIONS.register("road_sign_menu_place_drop", () -> SurfaceGameTests::roadSigns);

    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONNECTING =
            FUNCTIONS.register("connecting_line_shapes", () -> SurfaceGameTests::connecting);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MAST_LAMP =
            FUNCTIONS.register("mast_lamp_lights_ground", () -> SurfaceGameTests::mastLamp);

    private SurfaceGameTests() {}

    public static void register(IEventBus bus) {
        FUNCTIONS.register(bus);
        bus.addListener(SurfaceGameTests::registerTests);
    }

    private static void registerTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition> env = event.registerEnvironment(id("default"));
        for (var fn : List.of(STACKING, PAINTING, MARKED_STACKING, SIDEWALK, CURB, DIAGONAL, DECO, TAR_STILL, FACTORY_COMPACTOR, WORKBENCH, TRAFFIC, ROAD_SIGNS, CONNECTING, MAST_LAMP)) {
            // Machines run on ticks: the tar still needs 4 x 100 ticks.
            int maxTicks = fn == TAR_STILL || fn == FACTORY_COMPACTOR ? 600 : 40;
            event.registerTest(fn.getId(), new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, fn.getId()),
                    new TestData<>(env, ResourceLocation.withDefaultNamespace("empty"), maxTicks, 0, true)));
        }
    }

    /** Poles join pole parts and solid blocks; a controller drives signals by axis and unlinks them when removed; sign numbers wrap. */
    private static void connecting(GameTestHelper helper) {
        // north 1, east 2, south 4, west 8; rotation in clockwise quarter turns
        helper.assertValueEqual(Marking.Joint.of(0, 1), new Marking.Joint(Marking.Piece.STRAIGHT, 1), Component.literal("alone: as painted"));
        helper.assertValueEqual(Marking.Joint.of(4, 1), new Marking.Joint(Marking.Piece.STRAIGHT, 0), Component.literal("one neighbour: straight"));
        helper.assertValueEqual(Marking.Joint.of(10, 0), new Marking.Joint(Marking.Piece.STRAIGHT, 1), Component.literal("east-west"));
        helper.assertValueEqual(Marking.Joint.of(6, 0), new Marking.Joint(Marking.Piece.CORNER, 1), Component.literal("east-south corner"));
        helper.assertValueEqual(Marking.Joint.of(9, 0), new Marking.Joint(Marking.Piece.CORNER, 3), Component.literal("west-north corner"));
        helper.assertValueEqual(Marking.Joint.of(13, 0), new Marking.Joint(Marking.Piece.TEE, 1), Component.literal("all but east"));
        helper.assertValueEqual(Marking.Joint.of(15, 0).piece(), Marking.Piece.CROSS, Component.literal("crossing"));
        for (int i = 0; i < 16; i++) {
            Marking.Joint.of(i, 0); // every combination has a piece
        }
        helper.succeed();
    }

    private static void mastLamp(GameTestHelper helper) {
        BlockPos lamp = new BlockPos(1, 5, 1);
        BlockPos under = lamp.east();
        Block pool = ModRegistry.LIGHT_POOL.get();
        helper.setBlock(under.below(4), Blocks.STONE);
        helper.setBlock(lamp, ModRegistry.MAST_LAMP.get().defaultBlockState().setValue(DecoBlock.Directional.FACING, Direction.EAST));
        helper.assertBlockPresent(pool, under.below(3));

        helper.setBlock(under.below(3), Blocks.STONE); // the ground rises: the light moves up
        helper.getBlockState(lamp).randomTick(helper.getLevel(), helper.absolutePos(lamp), helper.getLevel().getRandom());
        helper.assertBlockPresent(pool, under.below(2));

        helper.setBlock(lamp, Blocks.AIR);
        helper.assertBlockPresent(Blocks.AIR, under.below(2));

        helper.setBlock(under.below(2), pool); // left behind without a lamp
        helper.getBlockState(under.below(2)).randomTick(helper.getLevel(), helper.absolutePos(under.below(2)), helper.getLevel().getRandom());
        helper.assertBlockPresent(Blocks.AIR, under.below(2));
        helper.succeed();
    }

    private static void traffic(GameTestHelper helper) {
        BlockPos pole = new BlockPos(2, 2, 2);
        helper.setBlock(pole, ModRegistry.POLE.get());
        helper.setBlock(pole.below(), net.minecraft.world.level.block.Blocks.STONE); // neighbour update links it
        helper.assertBlockProperty(pole, PoleBlock.LINKS.get(Direction.DOWN), PoleBlock.Link.SOLID);
        helper.setBlock(pole, net.minecraft.world.level.block.Blocks.AIR);
        BlockState signal = ModRegistry.TRAFFIC_SIGNAL.get().defaultBlockState();
        helper.setBlock(pole.south(), signal.setValue(PoleMountedBlock.FACING, Direction.SOUTH));
        helper.setBlock(pole.east(), signal.setValue(PoleMountedBlock.FACING, Direction.EAST));
        helper.setBlock(pole, ModRegistry.POLE.get()); // unchanged neighbours of a new pole move up to it
        helper.assertBlockProperty(pole, PoleBlock.LINKS.get(Direction.SOUTH), PoleBlock.Link.NONE);
        helper.assertBlockProperty(pole.south(), PoleMountedBlock.ON_POLE, true);
        helper.assertBlockProperty(pole.south(), TrafficSignalBlock.LIGHT, TrafficSignalBlock.Light.UNLINKED);

        BlockPos controller = new BlockPos(0, 1, 0);
        helper.setBlock(controller, ModRegistry.SIGNAL_CONTROLLER.get());
        SignalControllerBlockEntity be = helper.getBlockEntity(controller, SignalControllerBlockEntity.class);
        be.serverTick(); // links both signals, phase 0: main axis (north-south) green
        helper.assertValueEqual(be.linked().size(), 2, Component.literal("linked signals"));
        helper.assertBlockProperty(pole.south(), TrafficSignalBlock.LIGHT, TrafficSignalBlock.Light.GO);
        helper.assertBlockProperty(pole.east(), TrafficSignalBlock.LIGHT, TrafficSignalBlock.Light.STOP);

        be.onButton(0); // main axis east-west: cycle restarts with east-west green
        be.serverTick();
        helper.assertBlockProperty(pole.east(), TrafficSignalBlock.LIGHT, TrafficSignalBlock.Light.GO);
        helper.assertBlockProperty(pole.south(), TrafficSignalBlock.LIGHT, TrafficSignalBlock.Light.STOP);

        be.onButton(1); // on demand: main stays green while nobody waits at the north-south signal
        for (int i = 0; i < 20 * 15; i++) {
            be.serverTick();
        }
        helper.assertValueEqual(be.phase(), 0, Component.literal("main axis held without cross traffic"));
        be.onButton(1); // timed again
        for (int i = 0; i < 20 * 11; i++) {
            be.serverTick();
        }
        helper.assertValueEqual(be.phase(), 1, Component.literal("timed mode moves to caution after 10 s green"));

        helper.setBlock(controller, net.minecraft.world.level.block.Blocks.AIR);
        helper.assertBlockProperty(pole.south(), TrafficSignalBlock.LIGHT, TrafficSignalBlock.Light.UNLINKED);

        PoleSignBlock.Kind speed = PoleSignBlock.Kind.SPEED_LIMIT;
        helper.assertValueEqual(speed.next(130, false), 10, Component.literal("speed wraps up"));
        helper.assertValueEqual(speed.next(10, true), 130, Component.literal("speed wraps down"));
        helper.assertValueEqual(PoleSignBlock.Kind.ROUTE.next(1, true), 999, Component.literal("route wraps down"));
        helper.succeed();
    }

    private static MachineBlockEntity machine(GameTestHelper helper, MachineKind kind, BlockPos pos) {
        helper.setBlock(pos, ModRegistry.MACHINES.get(kind).get());
        return helper.getBlockEntity(pos, MachineBlockEntity.class);
    }

    /** Four coal make 1000 mB tar, which fills the empty bucket. */
    private static void tarStill(GameTestHelper helper) {
        MachineBlockEntity still = machine(helper, MachineKind.TAR_STILL, new BlockPos(1, 1, 1));
        still.setItem(0, new ItemStack(net.minecraft.world.item.Items.COAL, 4));
        still.setItem(1, new ItemStack(net.minecraft.world.item.Items.BUCKET));
        helper.succeedWhen(() -> {
            helper.assertTrue(still.getItem(2).is(ModRegistry.TAR_BUCKET.get()), Component.literal("no tar bucket yet"));
            helper.assertValueEqual(still.tank(), 0, Component.literal("tank after filling"));
        });
    }

    /** A 7 px asphalt layer becomes 7 fragments; the compactor set to 5 px presses 5 of them into a 5 px layer. */
    private static void factoryCompactor(GameTestHelper helper) {
        MachineBlockEntity factory = machine(helper, MachineKind.ROAD_FACTORY, new BlockPos(1, 1, 1));
        MachineBlockEntity compactor = machine(helper, MachineKind.COMPACTOR, new BlockPos(3, 1, 1));
        factory.setItem(1, MachineBlockEntity.surfaceItem(Surface.ASPHALT, 7));
        helper.assertTrue(!compactor.canPlaceItem(0, new ItemStack(net.minecraft.world.item.Items.DIRT)), Component.literal("compactor takes only fragments"));
        for (int i = 0; i < 20; i++) {
            compactor.onButton(0);
        }
        helper.assertValueEqual(compactor.value(), 1, Component.literal("target clamps at 1"));
        for (int i = 0; i < 4; i++) {
            compactor.onButton(1);
        }
        helper.assertValueEqual(compactor.value(), 5, Component.literal("target height"));
        helper.succeedWhen(() -> {
            // Hand the factory's 7 fragments over once they exist.
            if (factory.getItem(2).getCount() == 7 && compactor.getItem(0).isEmpty() && compactor.getItem(1).isEmpty()) {
                compactor.setItem(0, factory.removeItemNoUpdate(2));
            }
            ItemStack out = compactor.getItem(1);
            helper.assertTrue(out.is(ModRegistry.SURFACE_ITEMS.get(Surface.ASPHALT).get()), Component.literal("no compacted layer yet"));
            helper.assertValueEqual(out.get(ModRegistry.HEIGHT.get()), 5, Component.literal("layer height"));
            helper.assertValueEqual(compactor.getItem(0).getCount(), 2, Component.literal("fragments left"));
        });
    }

    /** Selecting the second decoration and pressing craft turns one iron ingot into two delineator posts. */
    private static void workbench(GameTestHelper helper) {
        MachineBlockEntity bench = machine(helper, MachineKind.DECOR_WORKBENCH, new BlockPos(1, 1, 1));
        bench.setItem(0, new ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 2));
        bench.onButton(1);
        bench.onButton(2);
        helper.assertTrue(bench.getItem(1).is(ModRegistry.DELINEATOR.get().asItem()), Component.literal("crafted item"));
        helper.assertValueEqual(bench.getItem(1).getCount(), MachineBlockEntity.WORKBENCH_YIELD, Component.literal("crafted count"));
        bench.onButton(0);
        bench.onButton(0);
        helper.assertValueEqual(bench.value(), 4, Component.literal("selection wraps to the last entry"));
        helper.assertValueEqual(bench.getItem(0).getCount(), 1, Component.literal("iron left"));
        helper.succeed();
    }

    /** Neighbouring sidewalks connect; the open sides stay unconnected; stacking works like surfaces. */
    private static void sidewalk(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        // Away from the mock player, who stands at the test origin and would block placement.
        BlockPos a = new BlockPos(3, 1, 3);
        BlockPos b = a.east();
        ItemStack walk = new ItemStack(ModRegistry.SIDEWALKS.get(SidewalkBlock.Type.CONCRETE).get());
        walk.set(ModRegistry.HEIGHT.get(), 3);
        helper.setBlock(a.below(), net.minecraft.world.level.block.Blocks.STONE);
        helper.setBlock(b.below(), net.minecraft.world.level.block.Blocks.STONE);
        placeOnTop(helper, player, walk.copy(), a.below());
        placeOnTop(helper, player, walk.copy(), b.below());
        helper.assertBlockProperty(a, LayeredBlock.HEIGHT, 3);
        helper.assertBlockProperty(a, SidewalkBlock.SIDES.get(Direction.EAST), true);
        helper.assertBlockProperty(a, SidewalkBlock.SIDES.get(Direction.NORTH), false);
        helper.assertBlockProperty(b, SidewalkBlock.SIDES.get(Direction.WEST), true);
        placeOnTop(helper, player, walk.copy(), a);
        helper.assertBlockProperty(a, LayeredBlock.HEIGHT, 6);
        helper.succeed();
    }

    /** A curb facing north with a west-facing curb behind it becomes an outer-left corner. */
    private static void curb(GameTestHelper helper) {
        BlockState curb = ModRegistry.CURBS.get(CurbBlock.Type.CONCRETE).get().defaultBlockState();
        BlockPos p = new BlockPos(1, 1, 1);
        helper.setBlock(p, curb.setValue(CurbBlock.FACING, Direction.NORTH));
        helper.assertBlockProperty(p, CurbBlock.SHAPE, CurbBlock.Shape.STRAIGHT);
        helper.setBlock(p.south(), curb.setValue(CurbBlock.FACING, Direction.WEST));
        helper.assertBlockProperty(p, CurbBlock.SHAPE, CurbBlock.Shape.OUTER_LEFT);
        helper.setBlock(p.south(), net.minecraft.world.level.block.Blocks.AIR);
        helper.setBlock(p.north(), curb.setValue(CurbBlock.FACING, Direction.EAST));
        helper.assertBlockProperty(p, CurbBlock.SHAPE, CurbBlock.Shape.INNER_RIGHT);
        helper.succeed();
    }

    /** Placed facing north, the diagonal road copies its west and east neighbours. */
    private static void diagonal(GameTestHelper helper) {
        BlockPos p = new BlockPos(1, 1, 1);
        helper.setBlock(p.west(), ModRegistry.SURFACES.get(Surface.CONCRETE_SLAB).get().defaultBlockState().setValue(LayeredBlock.HEIGHT, 5));
        helper.setBlock(p.east(), ModRegistry.SURFACES.get(Surface.ASPHALT).get().defaultBlockState().setValue(LayeredBlock.HEIGHT, 9));
        helper.setBlock(p, ModRegistry.DIAGONAL_ROAD.get().defaultBlockState().setValue(DiagonalRoadBlock.FACING, Direction.NORTH));
        DiagonalRoadBlock.adopt(helper.getLevel(), helper.absolutePos(p));
        DiagonalRoadBlockEntity be = helper.getBlockEntity(p, DiagonalRoadBlockEntity.class);
        helper.assertValueEqual(be.left(), DiagonalRoadBlockEntity.Half.of(Surface.CONCRETE_SLAB, 5), Component.literal("left half"));
        helper.assertValueEqual(be.right(), DiagonalRoadBlockEntity.Half.of(Surface.ASPHALT, 9), Component.literal("right half"));
        helper.assertBlockProperty(p, LayeredBlock.HEIGHT, 9);

        // Vanilla ground counts too; glass and torches do not, that side copies the other one.
        helper.setBlock(p.west(), Blocks.GRASS_BLOCK);
        helper.setBlock(p.east(), Blocks.SMOOTH_STONE_SLAB);
        DiagonalRoadBlock.adopt(helper.getLevel(), helper.absolutePos(p));
        helper.assertValueEqual(be.left(), new DiagonalRoadBlockEntity.Half(Blocks.GRASS_BLOCK.defaultBlockState(), 16), Component.literal("grass half"));
        helper.assertValueEqual(be.right(), new DiagonalRoadBlockEntity.Half(Blocks.SMOOTH_STONE_SLAB.defaultBlockState(), 8), Component.literal("slab half"));
        helper.setBlock(p.east(), Blocks.GLASS);
        DiagonalRoadBlock.adopt(helper.getLevel(), helper.absolutePos(p));
        helper.assertValueEqual(be.right(), be.left(), Component.literal("glass copies the other side"));
        helper.succeed();
    }

    /** Guard rails join each other (fence tag) and the street lamp emits full light. */
    private static void deco(GameTestHelper helper) {
        BlockPos drain = new BlockPos(5, 3, 5);
        helper.setBlock(drain, ModRegistry.PARTS.get(RoadPart.STORM_DRAIN).get());
        for (int height : new int[] {16, 6}) { // sits on a full road, sinks onto a thin one
            helper.setBlock(drain.below(), ModRegistry.SURFACES.get(Surface.ASPHALT).get().defaultBlockState().setValue(LayeredBlock.HEIGHT, height));
            helper.assertValueEqual(helper.getBlockState(drain).getShape(helper.getLevel(), helper.absolutePos(drain)).min(Direction.Axis.Y),
                    height / 16.0 - 1, Component.literal("drain on a road of height " + height));
        }
        BlockPos a = new BlockPos(1, 1, 1);
        helper.setBlock(a, ModRegistry.GUARD_RAIL.get());
        helper.setBlock(a.east(), ModRegistry.GUARD_RAIL.get());
        helper.assertBlockProperty(a, net.minecraft.world.level.block.FenceBlock.EAST, true);
        helper.assertBlockProperty(a.east(), net.minecraft.world.level.block.FenceBlock.WEST, true);
        BlockPos lamp = new BlockPos(3, 1, 3);
        helper.setBlock(lamp, ModRegistry.STREET_LAMP.get());
        helper.assertValueEqual(helper.getBlockState(lamp).getLightEmission(), 15, Component.literal("lamp light"));
        helper.succeed();
    }

    private static void roadSigns(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        ItemStack stack = new ItemStack(ModRegistry.ROAD_SIGN.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        RoadSignMenu menu = new RoadSignMenu(0, player, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(menu.sign(), RoadSign.Z206, Component.literal("default sign"));
        helper.assertTrue(menu.clickMenuButton(player, RoadSign.Z274_30.ordinal()), Component.literal("sign must be selectable"));
        helper.assertFalse(menu.clickMenuButton(player, RoadSign.values().length) || menu.clickMenuButton(player, -1), Component.literal("unknown button must be refused"));
        helper.assertValueEqual(menu.sign(), RoadSign.Z274_30, Component.literal("picked sign"));

        BlockPos p = new BlockPos(0, 1, 0);
        helper.setBlock(p, Blocks.STONE);
        placeOnTop(helper, player, stack, p);
        helper.assertBlockProperty(p.above(), RoadSignBlock.SIGN, RoadSign.Z274_30);
        BlockPos placed = helper.absolutePos(p.above());
        ItemStack clone = helper.getBlockState(p.above()).getCloneItemStack(helper.getLevel(), placed, false);
        helper.assertValueEqual(RoadSignBlock.selected(clone), RoadSign.Z274_30, Component.literal("picked block"));
        for (ItemStack drop : Block.getDrops(helper.getBlockState(p.above()), helper.getLevel(), placed, null)) {
            helper.assertValueEqual(RoadSignBlock.selected(drop), RoadSign.Z274_30, Component.literal("dropped sign"));
        }
        // A broken line would drop the whole function when the data pack loads.
        for (String stand : List.of("teststand", "teststand_parts")) {
            helper.assertTrue(helper.getLevel().getServer().getFunctions().get(ResourceLocation.fromNamespaceAndPath(AvoraRoads.MODID, stand)).isPresent(),
                    Component.literal(stand + " function must load"));
        }
        helper.succeed();
    }

    private static void painting(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        BlockPos p = new BlockPos(0, 1, 0);
        helper.setBlock(p, ModRegistry.SURFACES.get(Surface.ASPHALT).get().defaultBlockState().setValue(LayeredBlock.HEIGHT, 8));
        ItemStack roller = new ItemStack(ModRegistry.PAINT_ROLLER.get());
        roller.set(ModRegistry.ROLLER_SETTINGS.get(), new Marking.RollerSettings(Marking.Pattern.ARROW_LEFT, Marking.Color.YELLOW));

        placeOnTop(helper, player, roller, p);
        helper.assertBlockProperty(p, RoadSurfaceBlock.MARKED, true);
        Marking first = helper.getBlockEntity(p, MarkingBlockEntity.class).getMarking();
        helper.assertValueEqual(first.pattern(), Marking.Pattern.ARROW_LEFT, Component.literal("pattern"));
        helper.assertValueEqual(first.color(), Marking.Color.YELLOW, Component.literal("color"));

        // The menu changes the held roller and refuses ids outside its buttons.
        player.setItemInHand(InteractionHand.MAIN_HAND, roller);
        PaintRollerMenu menu = new PaintRollerMenu(0, player, InteractionHand.MAIN_HAND);
        menu.clickMenuButton(player, PaintRollerMenu.button(Marking.Pattern.TEXT_100));
        menu.clickMenuButton(player, PaintRollerMenu.button(Marking.Color.RED));
        helper.assertValueEqual(PaintRollerItem.settings(roller), new Marking.RollerSettings(Marking.Pattern.TEXT_100, Marking.Color.RED), Component.literal("picked settings"));
        int buttons = Marking.Pattern.values().length + Marking.Color.values().length;
        helper.assertFalse(menu.clickMenuButton(player, buttons) || menu.clickMenuButton(player, -1), Component.literal("unknown button must be refused"));
        roller.set(ModRegistry.ROLLER_SETTINGS.get(), new Marking.RollerSettings(Marking.Pattern.ARROW_LEFT, Marking.Color.YELLOW));

        // Same pattern again: a quarter turn.
        placeOnTop(helper, player, roller, p);
        helper.assertValueEqual(helper.getBlockEntity(p, MarkingBlockEntity.class).getMarking().rotation(), (first.rotation() + 1) & 3, Component.literal("rotation"));

        // Sneak: erase, block entity gone.
        player.setShiftKeyDown(true);
        placeOnTop(helper, player, roller, p);
        helper.assertBlockProperty(p, RoadSurfaceBlock.MARKED, false);
        helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(p)) == null, Component.literal("block entity must be removed"));
        helper.succeed();
    }

    private static void markedStacking(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        BlockPos p = new BlockPos(0, 1, 0);
        helper.setBlock(p, ModRegistry.SURFACES.get(Surface.ASPHALT).get().defaultBlockState().setValue(LayeredBlock.HEIGHT, 8));
        RoadSurfaceBlock.paint(helper.getLevel(), helper.absolutePos(p), Marking.Pattern.ZEBRA, Marking.Color.WHITE, 0);
        placeOnTop(helper, player, surfaceStack(Surface.ASPHALT, 4), p);
        helper.assertBlockProperty(p, LayeredBlock.HEIGHT, 12);
        helper.assertBlockProperty(p, RoadSurfaceBlock.MARKED, true);
        helper.assertValueEqual(helper.getBlockEntity(p, MarkingBlockEntity.class).getMarking().pattern(), Marking.Pattern.ZEBRA, Component.literal("pattern"));
        helper.succeed();
    }

    private static void stacking(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        Block asphalt = ModRegistry.SURFACES.get(Surface.ASPHALT).get();
        BlockPos p = new BlockPos(0, 1, 0);
        BlockPos q = new BlockPos(2, 1, 0);

        // 4 + 5 = 9: same surface merges into one block.
        helper.setBlock(p, asphalt.defaultBlockState().setValue(LayeredBlock.HEIGHT, 4));
        placeOnTop(helper, player, surfaceStack(Surface.ASPHALT, 5), p);
        helper.assertBlockProperty(p, LayeredBlock.HEIGHT, 9);

        // 9 + 10 > 16: no merge, the layer goes into the block above.
        placeOnTop(helper, player, surfaceStack(Surface.ASPHALT, 10), p);
        helper.assertBlockProperty(p, LayeredBlock.HEIGHT, 9);
        helper.assertBlockProperty(p.above(), LayeredBlock.HEIGHT, 10);

        // A different surface never merges.
        helper.setBlock(q, asphalt.defaultBlockState().setValue(LayeredBlock.HEIGHT, 4));
        placeOnTop(helper, player, surfaceStack(Surface.CONCRETE_SLAB, 2), q);
        helper.assertBlockProperty(q, LayeredBlock.HEIGHT, 4);
        helper.assertBlockPresent(ModRegistry.SURFACES.get(Surface.CONCRETE_SLAB).get(), q.above());
        helper.succeed();
    }

    private static ItemStack surfaceStack(Surface surface, int height) {
        ItemStack stack = new ItemStack(ModRegistry.SURFACE_ITEMS.get(surface).get());
        stack.set(ModRegistry.HEIGHT.get(), height);
        return stack;
    }

    /** Right-clicks the top face of {@code pos} with {@code stack}. */
    private static void placeOnTop(GameTestHelper helper, Player player, ItemStack stack, BlockPos pos) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        helper.placeAt(player, stack, pos.below(), Direction.UP);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(AvoraRoads.MODID, path);
    }
}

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
import io.github.avoracore.avoraroads.marking.Cover;
import io.github.avoracore.avoraroads.marking.Marking;
import net.minecraft.world.level.block.state.BlockState;
import io.github.avoracore.avoraroads.marking.MarkingBlockEntity;
import io.github.avoracore.avoraroads.marking.Patch;
import io.github.avoracore.avoraroads.marking.PaintRollerItem;
import io.github.avoracore.avoraroads.marking.PaintRollerMenu;
import com.mojang.serialization.JsonOps;
import io.github.avoracore.avoraroads.planner.RoadBuilder;
import io.github.avoracore.avoraroads.planner.RoadHeights;
import io.github.avoracore.avoraroads.planner.RoadLength;
import io.github.avoracore.avoraroads.planner.RoadPaint;
import io.github.avoracore.avoraroads.planner.RoadPiece;
import io.github.avoracore.avoraroads.planner.RoadPlan;
import io.github.avoracore.avoraroads.planner.RoadPreset;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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

    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ROAD_PLAN =
            FUNCTIONS.register("road_plan_geometry", () -> SurfaceGameTests::roadPlan);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ROAD_BUILD =
            FUNCTIONS.register("road_planner_build_undo", () -> SurfaceGameTests::roadBuild);

    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ROAD_UNLOADED =
            FUNCTIONS.register("road_through_unloaded_chunks", () -> SurfaceGameTests::roadUnloaded);

    private SurfaceGameTests() {}

    public static void register(IEventBus bus) {
        FUNCTIONS.register(bus);
        bus.addListener(SurfaceGameTests::registerTests);
    }

    private static void registerTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> env = event.registerEnvironment(id("default"));
        for (var fn : List.of(STACKING, PAINTING, MARKED_STACKING, SIDEWALK, CURB, DIAGONAL, DECO, TAR_STILL, FACTORY_COMPACTOR, WORKBENCH, TRAFFIC, ROAD_SIGNS, CONNECTING, MAST_LAMP, ROAD_PLAN, ROAD_BUILD, ROAD_UNLOADED)) {
            // Machines run on ticks: the tar still needs 4 x 100 ticks.
            int maxTicks = fn == ROAD_UNLOADED ? 6000 : fn == TAR_STILL || fn == FACTORY_COMPACTOR ? 600 : 40;
            event.registerTest(fn.getId(), new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, fn.getId()),
                    new TestData<>(env, Identifier.withDefaultNamespace("empty"), maxTicks, 0, true)));
        }
    }

    /** Poles join pole parts and solid blocks; a controller drives signals by axis and unlinks them when removed; sign numbers wrap. */
    private static void connecting(GameTestHelper helper) {
        // north 1, east 2, south 4, west 8; rotation in clockwise quarter turns
        helper.assertValueEqual(Marking.Joint.of(0, 1), new Marking.Joint(Marking.Piece.STRAIGHT, 1), "alone: as painted");
        helper.assertValueEqual(Marking.Joint.of(4, 1), new Marking.Joint(Marking.Piece.STRAIGHT, 0), "one neighbour: straight");
        helper.assertValueEqual(Marking.Joint.of(10, 0), new Marking.Joint(Marking.Piece.STRAIGHT, 1), "east-west");
        helper.assertValueEqual(Marking.Joint.of(6, 0), new Marking.Joint(Marking.Piece.CORNER, 1), "east-south corner");
        helper.assertValueEqual(Marking.Joint.of(9, 0), new Marking.Joint(Marking.Piece.CORNER, 3), "west-north corner");
        helper.assertValueEqual(Marking.Joint.of(13, 0), new Marking.Joint(Marking.Piece.TEE, 1), "all but east");
        helper.assertValueEqual(Marking.Joint.of(15, 0).piece(), Marking.Piece.CROSS, "crossing");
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
        helper.assertValueEqual(be.linked().size(), 2, "linked signals");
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
        helper.assertValueEqual(be.phase(), 0, "main axis held without cross traffic");
        be.onButton(1); // timed again
        for (int i = 0; i < 20 * 11; i++) {
            be.serverTick();
        }
        helper.assertValueEqual(be.phase(), 1, "timed mode moves to caution after 10 s green");

        helper.setBlock(controller, net.minecraft.world.level.block.Blocks.AIR);
        helper.assertBlockProperty(pole.south(), TrafficSignalBlock.LIGHT, TrafficSignalBlock.Light.UNLINKED);

        PoleSignBlock.Kind speed = PoleSignBlock.Kind.SPEED_LIMIT;
        helper.assertValueEqual(speed.next(130, false), 10, "speed wraps up");
        helper.assertValueEqual(speed.next(10, true), 130, "speed wraps down");
        helper.assertValueEqual(PoleSignBlock.Kind.ROUTE.next(1, true), 999, "route wraps down");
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
            helper.assertTrue(still.getItem(2).is(ModRegistry.TAR_BUCKET.get()), "no tar bucket yet");
            helper.assertValueEqual(still.tank(), 0, "tank after filling");
        });
    }

    /** A 7 px asphalt layer becomes 7 fragments; the compactor set to 5 px presses 5 of them into a 5 px layer. */
    private static void factoryCompactor(GameTestHelper helper) {
        MachineBlockEntity factory = machine(helper, MachineKind.ROAD_FACTORY, new BlockPos(1, 1, 1));
        MachineBlockEntity compactor = machine(helper, MachineKind.COMPACTOR, new BlockPos(3, 1, 1));
        factory.setItem(1, MachineBlockEntity.surfaceItem(Surface.ASPHALT, 7));
        helper.assertTrue(!compactor.canPlaceItem(0, new ItemStack(net.minecraft.world.item.Items.DIRT)), "compactor takes only fragments");
        for (int i = 0; i < 20; i++) {
            compactor.onButton(0);
        }
        helper.assertValueEqual(compactor.value(), 1, "target clamps at 1");
        for (int i = 0; i < 4; i++) {
            compactor.onButton(1);
        }
        helper.assertValueEqual(compactor.value(), 5, "target height");
        helper.succeedWhen(() -> {
            // Hand the factory's 7 fragments over once they exist.
            if (factory.getItem(2).getCount() == 7 && compactor.getItem(0).isEmpty() && compactor.getItem(1).isEmpty()) {
                compactor.setItem(0, factory.removeItemNoUpdate(2));
            }
            ItemStack out = compactor.getItem(1);
            helper.assertTrue(out.is(ModRegistry.SURFACE_ITEMS.get(Surface.ASPHALT).get()), "no compacted layer yet");
            helper.assertValueEqual(out.get(ModRegistry.HEIGHT.get()), 5, "layer height");
            helper.assertValueEqual(compactor.getItem(0).getCount(), 2, "fragments left");
        });
    }

    /** Selecting the second decoration and pressing craft turns one iron ingot into two delineator posts. */
    private static void workbench(GameTestHelper helper) {
        MachineBlockEntity bench = machine(helper, MachineKind.DECOR_WORKBENCH, new BlockPos(1, 1, 1));
        bench.setItem(0, new ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 2));
        bench.onButton(1);
        bench.onButton(2);
        helper.assertTrue(bench.getItem(1).is(ModRegistry.DELINEATOR.get().asItem()), "crafted item");
        helper.assertValueEqual(bench.getItem(1).getCount(), MachineBlockEntity.WORKBENCH_YIELD, "crafted count");
        bench.onButton(0);
        bench.onButton(0);
        helper.assertValueEqual(bench.value(), 4, "selection wraps to the last entry");
        helper.assertValueEqual(bench.getItem(0).getCount(), 1, "iron left");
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
        helper.assertValueEqual(be.left(), DiagonalRoadBlockEntity.Half.of(Surface.CONCRETE_SLAB, 5), "left half");
        helper.assertValueEqual(be.right(), DiagonalRoadBlockEntity.Half.of(Surface.ASPHALT, 9), "right half");
        helper.assertBlockProperty(p, LayeredBlock.HEIGHT, 9);

        // Vanilla ground counts too; glass and torches do not, that side copies the other one.
        helper.setBlock(p.west(), Blocks.GRASS_BLOCK);
        helper.setBlock(p.east(), Blocks.SMOOTH_STONE_SLAB);
        DiagonalRoadBlock.adopt(helper.getLevel(), helper.absolutePos(p));
        helper.assertValueEqual(be.left(), new DiagonalRoadBlockEntity.Half(Blocks.GRASS_BLOCK.defaultBlockState(), 16), "grass half");
        helper.assertValueEqual(be.right(), new DiagonalRoadBlockEntity.Half(Blocks.SMOOTH_STONE_SLAB.defaultBlockState(), 8), "slab half");
        helper.setBlock(p.east(), Blocks.GLASS);
        DiagonalRoadBlock.adopt(helper.getLevel(), helper.absolutePos(p));
        helper.assertValueEqual(be.right(), be.left(), "glass copies the other side");
        helper.succeed();
    }

    /** Guard rails join each other (fence tag) and the street lamp emits full light. */
    private static void deco(GameTestHelper helper) {
        BlockPos drain = new BlockPos(5, 3, 5);
        helper.setBlock(drain, ModRegistry.PARTS.get(RoadPart.STORM_DRAIN).get());
        for (int height : new int[] {16, 6}) { // sits on a full road, sinks onto a thin one
            helper.setBlock(drain.below(), ModRegistry.SURFACES.get(Surface.ASPHALT).get().defaultBlockState().setValue(LayeredBlock.HEIGHT, height));
            helper.assertValueEqual(helper.getBlockState(drain).getShape(helper.getLevel(), helper.absolutePos(drain)).min(Direction.Axis.Y),
                    height / 16.0 - 1, "drain on a road of height " + height);
        }
        BlockPos a = new BlockPos(1, 1, 1);
        helper.setBlock(a, ModRegistry.GUARD_RAIL.get());
        helper.setBlock(a.east(), ModRegistry.GUARD_RAIL.get());
        helper.assertBlockProperty(a, net.minecraft.world.level.block.FenceBlock.EAST, true);
        helper.assertBlockProperty(a.east(), net.minecraft.world.level.block.FenceBlock.WEST, true);
        BlockPos lamp = new BlockPos(3, 1, 3);
        helper.setBlock(lamp, ModRegistry.STREET_LAMP.get());
        helper.assertValueEqual(helper.getBlockState(lamp).getLightEmission(), 15, "lamp light");
        helper.succeed();
    }

    private static void roadSigns(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        ItemStack stack = new ItemStack(ModRegistry.ROAD_SIGN.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        RoadSignMenu menu = new RoadSignMenu(0, player, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(menu.sign(), RoadSign.Z206, "default sign");
        helper.assertTrue(menu.clickMenuButton(player, RoadSign.Z274_30.ordinal()), "sign must be selectable");
        helper.assertFalse(menu.clickMenuButton(player, RoadSign.values().length) || menu.clickMenuButton(player, -1), "unknown button must be refused");
        helper.assertValueEqual(menu.sign(), RoadSign.Z274_30, "picked sign");

        BlockPos p = new BlockPos(0, 1, 0);
        helper.setBlock(p, Blocks.STONE);
        placeOnTop(helper, player, stack, p);
        helper.assertBlockProperty(p.above(), RoadSignBlock.SIGN, RoadSign.Z274_30);
        BlockPos placed = helper.absolutePos(p.above());
        ItemStack clone = helper.getBlockState(p.above()).getCloneItemStack(helper.getLevel(), placed, false);
        helper.assertValueEqual(RoadSignBlock.selected(clone), RoadSign.Z274_30, "picked block");
        for (ItemStack drop : Block.getDrops(helper.getBlockState(p.above()), helper.getLevel(), placed, null)) {
            helper.assertValueEqual(RoadSignBlock.selected(drop), RoadSign.Z274_30, "dropped sign");
        }
        // A broken line would drop the whole function when the data pack loads.
        for (String stand : List.of("teststand", "teststand_parts")) {
            helper.assertTrue(helper.getLevel().getServer().getFunctions().get(Identifier.fromNamespaceAndPath(AvoraRoads.MODID, stand)).isPresent(),
                    stand + " function must load");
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
        helper.assertValueEqual(first.pattern(), Marking.Pattern.ARROW_LEFT, "pattern");
        helper.assertValueEqual(first.color(), Marking.Color.YELLOW, "color");

        // The menu changes the held roller and refuses ids outside its buttons.
        player.setItemInHand(InteractionHand.MAIN_HAND, roller);
        PaintRollerMenu menu = new PaintRollerMenu(0, player, InteractionHand.MAIN_HAND);
        menu.clickMenuButton(player, PaintRollerMenu.button(Marking.Pattern.TEXT_100));
        menu.clickMenuButton(player, PaintRollerMenu.button(Marking.Color.RED));
        helper.assertValueEqual(PaintRollerItem.settings(roller), new Marking.RollerSettings(Marking.Pattern.TEXT_100, Marking.Color.RED), "picked settings");
        int buttons = Marking.Pattern.values().length + Marking.Color.values().length;
        helper.assertFalse(menu.clickMenuButton(player, buttons) || menu.clickMenuButton(player, -1), "unknown button must be refused");
        roller.set(ModRegistry.ROLLER_SETTINGS.get(), new Marking.RollerSettings(Marking.Pattern.ARROW_LEFT, Marking.Color.YELLOW));

        // Same pattern again: a quarter turn.
        placeOnTop(helper, player, roller, p);
        helper.assertValueEqual(helper.getBlockEntity(p, MarkingBlockEntity.class).getMarking().rotation(), (first.rotation() + 1) & 3, "rotation");

        // Sneak: erase, block entity gone.
        player.setShiftKeyDown(true);
        placeOnTop(helper, player, roller, p);
        helper.assertBlockProperty(p, RoadSurfaceBlock.MARKED, false);
        helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(p)) == null, "block entity must be removed");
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
        helper.assertValueEqual(helper.getBlockEntity(p, MarkingBlockEntity.class).getMarking().pattern(), Marking.Pattern.ZEBRA, "pattern");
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

    /** Cross-section, slopes and lines of planned roads; presets survive saving and refuse foreign blocks. */
    private static void roadPlan(GameTestHelper helper) {
        RoadPreset city = plainCity();
        for (RoadPreset p : RoadPreset.catalog().values()) {
            helper.assertValueEqual(RoadPreset.CODEC.encodeStart(JsonOps.INSTANCE, p.copy()).getOrThrow(),
                    RoadPreset.CODEC.encodeStart(JsonOps.INSTANCE, p).getOrThrow(), "saved preset");
        }
        RoadPreset foreign = city.copy();
        foreign.deco = Optional.of(Blocks.COMMAND_BLOCK);
        helper.assertTrue(RoadPreset.CODEC.encodeStart(JsonOps.INSTANCE, foreign).isError(), "only our own decoration");
        helper.assertFalse(RoadPlan.valid(List.of(new Vec3(0, 0, 0), new Vec3(Double.NaN, 0, 9))), "NaN point");
        helper.assertFalse(RoadPlan.valid(List.of(new Vec3(0, 0, 0), new Vec3(0, 0, 5000))), "too long");
        helper.assertFalse(RoadPlan.valid(List.of(new Vec3(0, 0, 0), new Vec3(0, 9, 0))), "same column");

        // Straight north: 9 road + 2 curbs + 6 sidewalk = 17 wide, both end blocks included.
        RoadPlan straight = new RoadPlan(List.of(new Vec3(0.5, 64, 0.5), new Vec3(0.5, 64, -19.5)), city, List.of());
        helper.assertValueEqual(straight.columns().size(), 17 * 21, "columns");
        for (RoadPlan.Column c : straight.columns()) {
            int side = Math.abs(c.x);
            helper.assertValueEqual(c.part, side <= 4 ? RoadPlan.Part.ROAD : side == 5 ? RoadPlan.Part.CURB : RoadPlan.Part.SIDEWALK, "part at " + c.x);
            helper.assertValueEqual(c.top, 64 * 16, "height at " + c.x);
            helper.assertValueEqual(!c.patches.isEmpty(), side == 0, "line at " + c.x);
            if (side == 5) {
                helper.assertValueEqual(c.toRoad, c.x < 0 ? Direction.EAST : Direction.WEST, "curb faces the road");
            }
        }

        // Even width: still exactly as many blocks as set.
        RoadPreset evenWidth = RoadPreset.catalog().get("preset.avoraroads.track");
        evenWidth.laneWidth = 4;
        helper.assertValueEqual(new RoadPlan(List.of(new Vec3(0.5, 64, 0.5), new Vec3(10.5, 64, 0.5)), evenWidth, List.of()).columns().size(), 4 * 11, "even width");

        // Curve uphill: heights stay between the points, no step beyond half a block.
        RoadPlan curve = new RoadPlan(List.of(new Vec3(0.5, 64, 0.5), new Vec3(30.5, 64, 10.5), new Vec3(40.5, 70, 45.5)), city, List.of());
        Map<Long, RoadPlan.Column> at = new HashMap<>();
        curve.columns().forEach(c -> at.put(ChunkPos.pack(c.x, c.z), c));
        for (RoadPlan.Column c : curve.columns()) {
            helper.assertTrue(c.top >= 64 * 16 && c.top <= 70 * 16, "height " + c.top);
            for (Direction d : Direction.Plane.HORIZONTAL) {
                RoadPlan.Column n = at.get(ChunkPos.pack(c.x + d.getStepX(), c.z + d.getStepZ()));
                helper.assertTrue(n == null || n.part != RoadPlan.Part.ROAD || c.part != RoadPlan.Part.ROAD || Math.abs(n.top - c.top) <= 8, "step at " + c.x + " " + c.z);
            }
        }

        // Full blocks: gentle bumps become level at a whole block, a hill keeps one even slope between two level stretches.
        double[] gentle = new double[30];
        double[] hill2 = new double[60];
        for (int i = 0; i < 60; i++) {
            hill2[i] = 64 + Mth.clamp((i - 20) * 0.4, 0, 8) + (i % 4 == 0 && i > 0 && i < 59 ? 0.5 : 0);
            gentle[i / 2] = 64 + (i % 6 == 0 && i > 0 ? 1 : 0);
        }
        helper.assertTrue(even(gentle, 5, true).stream().allMatch(y -> y == 64), "level " + even(gentle, 5, true));
        List<Float> full = even(hill2, 5, true);
        helper.assertTrue(full.stream().filter(y -> y == Math.round(y)).count() >= 25 && full.getFirst() == 64 && full.getLast() == 72, "whole blocks " + full);
        regular(helper, full, 2);

        // A climb that fits no single slope: one change, not several short steep pieces.
        double[] climb = new double[24];
        for (int i = 0; i < climb.length; i++) {
            climb[i] = 67 + i * 6.75 / 23;
        }
        regular(helper, even(climb, 5, true), 1);

        // The main road: lines in the middle and on both edges, a sidewalk of 2 blocks right beside the road, no cycle path and no curb.
        RoadPlan main = new RoadPlan(List.of(new Vec3(0.5, 64, 0.5), new Vec3(0.5, 64, -19.5)), RoadPreset.catalog().get("preset.avoraroads.city"), List.of());
        for (RoadPlan.Column c : main.columns()) {
            helper.assertValueEqual(c.part, Math.abs(c.x) <= 4 ? RoadPlan.Part.ROAD : RoadPlan.Part.SIDEWALK, "main road at " + c.x);
        }
        helper.assertValueEqual(main.columns().size(), (9 + 2 * 2) * 21, "width of the main road");
        helper.assertValueEqual(main.columns().stream().filter(c -> !c.patches.isEmpty()).collect(java.util.stream.Collectors.groupingBy(c -> c.x, java.util.stream.Collectors.counting())),
                Map.of(-4, 21L, 0, 9L, 4, 21L), "lines of the main road");

        // No line has gaps, however the road bends: painted area = length x width of the painted band, for the middle and both edges.
        RoadPreset federal = RoadPreset.catalog().get("preset.avoraroads.federal");
        federal.dash = 0;
        for (int smooth : new int[] {1, 5, 10}) {
            federal.curveSmooth = smooth;
            for (Vec3 end : List.of(new Vec3(120.5, 64, 90.5), new Vec3(20.5, 64, 100.5), new Vec3(140.5, 64, 0.5))) {
                RoadPlan bent = new RoadPlan(List.of(new Vec3(0.5, 64, 0.5), new Vec3(70.5, 64, 10.5), end), federal, List.of());
                double painted = bent.columns().stream().mapToDouble(SurfaceGameTests::paintedArea).sum() / (5 / 32.0);
                helper.assertTrue(Math.abs(painted / (3 * (bent.length() + 1)) - 1) < 0.02, "lines " + painted + " m for a road of " + bent.length() + " m");
            }
        }

        // Ready-made parts: the same from all four sides, wide enough for cars, joined to roads without a step to the side.
        for (String key : List.of("city", "federal", "motorway4", "track")) {
            RoadPreset p = RoadPreset.catalog().get("preset.avoraroads." + key);
            for (RoadPiece.Kind kind : RoadPiece.Kind.values()) {
                RoadPiece piece = new RoadPiece(kind, new Vec3(0.5, 64, 0.5), Direction.NORTH, kind.usual);
                helper.assertTrue(piece.valid(), "valid " + kind);
                helper.assertFalse(new RoadPiece(kind, piece.at(), Direction.UP, kind.usual).valid() || new RoadPiece(kind, piece.at(), Direction.NORTH, 121).valid(), "invalid " + kind);
                RoadPlan plan = kind.isJunction() ? piece.plan(p) : new RoadPlan(piece.points(p), p, List.of());
                Map<Long, RoadPlan.Part> parts = new HashMap<>();
                plan.columns().forEach(c -> parts.put(ChunkPos.pack(c.x, c.z), c.part));
                helper.assertValueEqual(plan.ends().size(), switch (kind) {
                    case ROUNDABOUT, CROSSING -> 4;
                    case ROUNDABOUT_TEE, TEE -> 3;
                    case TURNING_CIRCLE -> 1;
                    default -> 2;
                }, "ends of " + kind);
                for (RoadPlan.End e : plan.ends()) {
                    if (Math.abs(e.away().x * e.away().z) > 1e-6) {
                        continue; // 45 degrees
                    }
                    RoadPlan next = new RoadPlan(List.of(e.at(), e.at().add(e.away().scale(12))), p, List.of());
                    for (RoadPlan.Column c : next.columns()) {
                        if (Math.abs((c.x + 0.5 - e.at().x) * e.away().x + (c.z + 0.5 - e.at().z) * e.away().z) < 0.01 && c.part != RoadPlan.Part.SHOULDER) {
                            helper.assertValueEqual(parts.get(ChunkPos.pack(c.x, c.z)), c.part, key + " " + kind + " joins at " + c.x + " " + c.z);
                        }
                    }
                }
            }
        }
        RoadPlan ring = new RoadPiece(RoadPiece.Kind.ROUNDABOUT, new Vec3(0.5, 64, 0.5), Direction.EAST, 18).plan(city);
        Map<Long, RoadPlan.Part> ringParts = new HashMap<>();
        ring.columns().forEach(c -> ringParts.put(ChunkPos.pack(c.x, c.z), c.part));
        ringParts.forEach((pos, part) -> {
            int x = ChunkPos.getX(pos);
            int z = ChunkPos.getZ(pos);
            helper.assertValueEqual(ringParts.get(ChunkPos.pack(-z, x)), part, "turned by 90 degrees at " + x + " " + z);
            if (part == RoadPlan.Part.ROAD && x == 0 && z > 20) { // two lanes of 4 beside the islands between them
                helper.assertTrue(z >= 24 && z <= 27 || z > 33, "no island at " + z);
            }
            for (Direction d : Direction.Plane.HORIZONTAL) { // the curb of the island is closed
                helper.assertFalse(part == RoadPlan.Part.MEDIAN && ringParts.get(ChunkPos.pack(x + d.getStepX(), z + d.getStepZ())) == RoadPlan.Part.ROAD, "gap at " + x + " " + z);
            }
        });
        for (int degrees = 0; degrees < 360; degrees += 3) { // a car 3 wide in the middle of the ring
            for (double r : new double[] {13.5, 15, 16.5}) {
                helper.assertValueEqual(ringParts.get(ChunkPos.pack(Mth.floor(0.5 + r * Math.cos(Math.toRadians(degrees))), Mth.floor(0.5 + r * Math.sin(Math.toRadians(degrees))))),
                        RoadPlan.Part.ROAD, "ring at " + degrees);
            }
        }

        List<Vec3> bend = List.of(new Vec3(0.5, 64, 0.5), new Vec3(60.5, 64, 10.5), new Vec3(90.5, 64, 70.5));
        // Where an edge cuts a block, the pieces fill its top completely and without overlap.
        for (RoadPreset.Rounding rounding : RoadPreset.Rounding.values()) {
            RoadPreset edged = plainCity();
            edged.rounding = rounding;
            RoadPreset wide = RoadPreset.catalog().get("preset.avoraroads.motorway4");
            wide.rounding = rounding;
            int cut = 0;
            for (RoadPlan plan : List.of(new RoadPiece(RoadPiece.Kind.ROUNDABOUT, new Vec3(0.5, 64, 0.5), Direction.EAST, 18).plan(edged), new RoadPlan(bend, edged, List.of()), new RoadPlan(bend, wide, List.of()))) {
                for (RoadPlan.Column c : plan.columns()) {
                    List<Cover> covers = plan.covers(c, Blocks.SAND.defaultBlockState());
                    if (!covers.isEmpty()) {
                        cut += covers.size() > 1 ? 1 : 0;
                        double area = covers.stream().mapToDouble(SurfaceGameTests::coverArea).sum();
                        helper.assertTrue(Math.abs(area - 1) < 0.01, "top of " + c.x + " " + c.z + " is " + area + " " + covers);
                        helper.assertTrue(Cover.CODEC.listOf().parse(JsonOps.INSTANCE, Cover.CODEC.listOf().encodeStart(JsonOps.INSTANCE, covers).getOrThrow()).getOrThrow().equals(covers), "saved covers");
                    }
                }
            }
            helper.assertTrue(rounding == RoadPreset.Rounding.OFF ? cut == 0 : cut > 200, "cut blocks: " + cut + " " + rounding);
        }
        helper.assertTrue(straight.columns().stream().allMatch(c -> plainBlock(straight, c)), "straight roads need no cut blocks");

        // The bands of the line patterns cover all their paint.
        for (Marking.Pattern p : Marking.Pattern.values()) {
            String file = "/assets/avoraroads/textures/block/marking/" + p.id + (p.connects() ? Marking.Piece.STRAIGHT.suffix : "") + "_white.png";
            try (java.io.InputStream in = SurfaceGameTests.class.getResourceAsStream(file)) {
                java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(in);
                int[] band = RoadPaint.band(p);
                for (int x = 0; x < image.getWidth(); x++) {
                    int column = x * 32 / image.getWidth();
                    for (int y = 0; y < image.getHeight(); y++) {
                        helper.assertTrue(image.getRGB(x, y) >>> 24 == 0 || column >= band[0] && column < band[1], "band of " + p.id);
                    }
                }
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }

        // Cars are 3 blocks wide: every road for cars has lanes of 4, only the cycle path is narrower.
        RoadPreset.catalog().forEach((key, p) -> helper.assertTrue(p.laneWidth >= 4 || key.endsWith("cycle"), "lane width of " + key));

        // Motorway: 2 x 13 m paved and 4 m median, the same from both sides, a dash of 6 m and a gap of 12 m.
        RoadPreset motorway = RoadPreset.catalog().get("preset.avoraroads.motorway4");
        List<RoadPreset.Strip> section = motorway.section();
        helper.assertValueEqual(section.size(), 30, "motorway width");
        for (int i = 0; i < 30; i++) {
            helper.assertValueEqual(section.get(i).part(), section.get(29 - i).part(), "symmetric at " + i);
            helper.assertValueEqual(section.get(i).line(), section.get(29 - i).line(), "symmetric line at " + i);
        }
        int lane = -15 + 4 + 4; // hard shoulder, first lane, then the line
        for (RoadPlan.Column c : new RoadPlan(List.of(new Vec3(0.5, 64, 0.5), new Vec3(0.5, 64, -35.5)), motorway, List.of()).columns()) {
            if (c.x == lane) {
                helper.assertValueEqual(!c.patches.isEmpty(), -c.z % 18 < 6, "dash at " + -c.z);
            }
        }

        // Heights along the road win over the points.
        RoadPlan hill = new RoadPlan(List.of(new Vec3(0.5, 64, 0.5), new Vec3(0.5, 64, -15.5)), city, List.of(64F, 68F, 64F));
        helper.assertTrue(hill.columns().stream().anyMatch(c -> c.z == -8 && c.part == RoadPlan.Part.CURB && c.top == 68 * 16), "top of the hill");

        // Exact lengths, for one section and for the whole road, longer and shorter.
        for (int smooth : new int[] {0, 1, 5, 10}) {
            double error = smooth > 1 ? 0.5 : 0.1;
            List<Double> longer = RoadPlan.distances(RoadLength.section(bend, smooth, 1, 100), smooth);
            helper.assertTrue(Math.abs(longer.get(1) - 100) < error, "section " + longer + " at " + smooth);
            for (int target : new int[] {20, 90, 250}) {
                double total = RoadPlan.distances(RoadLength.total(bend, smooth, target), smooth).getLast();
                helper.assertTrue(Math.abs(total - target) < error, "total " + total + " instead of " + target + " at " + smooth);
            }
        }

        // The smoother the curve, the gentler its sharpest bend. Both ends stay.
        double sharpest = 9;
        for (int smooth : new int[] {0, 1, 5, 10}) {
            city.curveSmooth = smooth;
            List<Vec3> line = new RoadPlan(bend, city, List.of()).line(0);
            helper.assertTrue(line.getFirst().distanceTo(bend.getFirst()) + line.getLast().distanceTo(bend.getLast()) < 0.01, "ends at " + smooth);
            double turn = 0;
            for (int i = 5; i + 5 < line.size(); i++) {
                Vec3 in = line.get(i).subtract(line.get(i - 5)).normalize();
                turn = Math.max(turn, in.distanceTo(line.get(i + 5).subtract(line.get(i)).normalize()));
            }
            helper.assertTrue(turn < sharpest, "bend " + turn + " at " + smooth);
            sharpest = turn;
        }

        // Bumpy ground with a cliff: the slope never exceeds the limit and changes little from one piece to the next.
        double[] ground = new double[40];
        for (int i = 0; i < ground.length; i++) {
            ground[i] = 64 + (i > 20 ? 8 : 0) + (i % 5 == 0 ? 1 : 0) + (i % 7 < 2 ? 1 : 0);
        }
        List<Float> even = even(ground, 5, false);
        helper.assertTrue(Math.abs(even.getFirst() - ground[0]) + Math.abs(even.getLast() - ground[39]) < 0.01, "ends " + even);
        regular(helper, even, 6);

        // All steps of a hilly road with a bend are one pixel high, also on the inner side.
        List<Vec3> hilly = List.of(new Vec3(0.5, 64, 0.5), new Vec3(150.5, 72, 20.5), new Vec3(200.5, 66, 120.5));
        List<Vec3> line = RoadPlan.profilePoints(hilly, 3);
        double[] up = new double[line.size()];
        for (int i = 0; i < up.length; i++) {
            up[i] = 64 + 5 * Math.sin(i / 4.0) + i % 3;
        }
        RoadPreset hillRoad = city.copy();
        hillRoad.curveSmooth = 3;
        List<Float> hills = RoadHeights.even(up, RoadHeights.steepest(line, 6, 8.5), 5, true);
        Map<Long, RoadPlan.Column> road = new HashMap<>();
        new RoadPlan(hilly, hillRoad, hills).columns().forEach(c -> road.put(ChunkPos.pack(c.x, c.z), c));
        helper.assertTrue(road.values().stream().mapToInt(c -> c.top).distinct().count() > 30, "there is a hill " + hills);
        for (RoadPlan.Column c : road.values()) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                RoadPlan.Column n = road.get(ChunkPos.pack(c.x + d.getStepX(), c.z + d.getStepZ()));
                helper.assertTrue(n == null || Math.abs(n.top - c.top) <= 1, "step of " + (n == null ? 0 : n.top - c.top) + " at " + c.x + " " + c.z + " " + hills);
            }
        }
        helper.succeed();
    }

    private static List<Float> even(double[] raw, int smooth, boolean fullBlocks) {
        double[] steepest = new double[raw.length - 1];
        Arrays.fill(steepest, 8);
        return RoadHeights.even(raw, steepest, smooth, fullBlocks);
    }

    /** Every ramp has steps of one pixel every 1, 2, 4 or 8 blocks, and there are few ramps. */
    private static void regular(GameTestHelper helper, List<Float> heights, int changes) {
        int seen = 0;
        for (int i = 1; i < heights.size(); i++) {
            float pixels = Math.abs(heights.get(i) - heights.get(i - 1)) * 16;
            helper.assertTrue(List.of(0F, 1F, 2F, 4F, 8F).contains(pixels), "slope of " + pixels + " in " + heights);
            seen += i > 1 && heights.get(i) - heights.get(i - 1) != heights.get(i - 1) - heights.get(i - 2) ? 1 : 0;
        }
        helper.assertTrue(seen <= changes, seen + " changes of slope in " + heights);
    }

    private static boolean plainBlock(RoadPlan plan, RoadPlan.Column c) {
        return plan.covers(c, null).isEmpty();
    }

    private static double coverArea(Cover c) {
        double sum = 0;
        for (int i = 1; i + 1 < c.corners().size(); i++) {
            sum += Math.abs((c.x(i) - c.x(0)) * (c.z(i + 1) - c.z(0)) - (c.x(i + 1) - c.x(0)) * (c.z(i) - c.z(0))) / 2;
        }
        return sum;
    }

    private static double paintedArea(RoadPlan.Column c) {
        double sum = 0;
        for (Patch p : c.patches) {
            for (int i = 1; i + 1 < p.size(); i++) {
                sum += Math.abs((p.get(i, 0) - p.get(0, 0)) * (p.get(i + 1, 1) - p.get(0, 1)) - (p.get(i + 1, 0) - p.get(0, 0)) * (p.get(i, 1) - p.get(0, 1))) / 2;
            }
        }
        return sum;
    }

    /** Two lanes of 4, unbroken line, curbs and sidewalks of 3. */
    private static RoadPreset plainCity() {
        RoadPreset p = RoadPreset.catalog().get("preset.avoraroads.city");
        p.curb = Optional.of(CurbBlock.Type.CONCRETE);
        p.sidewalkWidth = 3;
        p.edgeLine = Optional.empty();
        p.centerLine = Optional.of(new Marking.RollerSettings(Marking.Pattern.CONNECTING_THIN, Marking.Color.WHITE));
        p.dash = 0;
        p.mastHeight = 4;
        return p;
    }

    /** A road through a full chest; undo brings the chest back with its contents and keeps later changes of others. */
    private static void roadBuild(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // High above the other tests: a road is wider than the room of one test.
        BlockPos start = helper.absolutePos(BlockPos.ZERO).above(60);
        BlockPos chest = start.north(3);
        BlockPos top = start.north(2);
        level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        ((ChestBlockEntity) level.getBlockEntity(chest)).setItem(0, new ItemStack(Items.DIAMOND, 7));
        BlockPos lawn = start.north(5).below();
        level.setBlockAndUpdate(lawn, Blocks.GRASS_BLOCK.defaultBlockState());
        RoadPreset preset = plainCity();
        preset.fill = 1;
        List<Vec3> points = List.of(Vec3.atBottomCenterOf(start.above()), Vec3.atBottomCenterOf(start.north(8).above()));

        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(RoadBuilder.mayBuild(player), "creative players may build");
        helper.assertFalse(RoadBuilder.mayBuild(helper.makeMockPlayer(GameType.SURVIVAL)), "survival players may not");
        RoadBuilder.build(player, points, List.of(), preset, Optional.empty());
        helper.runAfterDelay(5, () -> {
            BlockState road = level.getBlockState(chest);
            helper.assertTrue(road.is(ModRegistry.SURFACES.get(Surface.ASPHALT).get()), "road instead of the chest");
            helper.assertValueEqual(road.getValue(LayeredBlock.HEIGHT), 16, "road height");
            helper.assertValueEqual(((MarkingBlockEntity) level.getBlockEntity(chest)).getPatches().getFirst().pattern(), Marking.Pattern.CONNECTING_THIN, "center line");
            helper.assertTrue(level.getBlockState(chest.below()).is(Blocks.DIRT), "filled below");
            helper.assertTrue(level.getBlockState(start.west(5)) == ModRegistry.SURFACES.get(Surface.CURB_STONE).get().defaultBlockState().setValue(LayeredBlock.HEIGHT, 16), "curb level with the road");
            helper.assertTrue(level.getBlockState(start.west(7)).getValue(SidewalkBlock.SIDES.get(Direction.EAST)), "sidewalk joined");
            helper.assertTrue(level.getBlockState(start.west(8).above(4)).is(ModRegistry.LAMP_POST.get()), "mast");
            helper.assertTrue(level.getBlockState(start.west(8).above(5)).is(ModRegistry.MAST_LAMP.get()), "lamp on the mast");
            level.setBlockAndUpdate(chest.below(), Blocks.GRASS_BLOCK.defaultBlockState()); // grass spreads over the filling
            level.setBlockAndUpdate(top, Blocks.GOLD_BLOCK.defaultBlockState());
            RoadBuilder.undo(player);
        });
        helper.runAfterDelay(10, () -> {
            helper.assertValueEqual(((ChestBlockEntity) level.getBlockEntity(chest)).getItem(0).getCount(), 7, "chest contents");
            helper.assertTrue(level.getBlockState(top).is(Blocks.GOLD_BLOCK), "later change kept");
            helper.assertTrue(level.getBlockState(lawn).is(Blocks.GRASS_BLOCK), "grass is back");
            level.setBlockAndUpdate(lawn, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(top, Blocks.AIR.defaultBlockState());
            level.removeBlockEntity(chest);
            level.setBlockAndUpdate(chest, Blocks.AIR.defaultBlockState());
            for (BlockPos p : BlockPos.betweenClosed(start.offset(-10, -2, -10), start.offset(10, 8, 2))) {
                helper.assertTrue(level.getBlockState(p).isAir(), "left behind: " + level.getBlockState(p));
            }
            player.connection.disconnect(Component.empty());
            helper.succeed();
        });
    }

    /** A road far away from everybody: the server loads the chunks, finds the ground for guessed points and lets go of the chunks again. */
    private static void roadUnloaded(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos from = helper.absolutePos(BlockPos.ZERO).offset(3000, 0, 0).atY(200);
        BlockPos to = from.east(400);
        List<Vec3> points = List.of(Vec3.atBottomCenterOf(from), Vec3.atBottomCenterOf(to));
        RoadPreset preset = plainCity();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos[] ground = new BlockPos[1];
        BlockState[] before = new BlockState[1];
        helper.assertTrue(level.getChunkSource().getChunkNow(to.getX() >> 4, to.getZ() >> 4) == null, "not loaded yet");
        RoadBuilder.build(player, points, List.of(0, 1), preset, Optional.empty());
        helper.startSequence().thenWaitUntil(() -> {
            LockSupport.parkNanos(5_000_000); // the test server rushes through its ticks, but chunks take real time
            LevelChunk chunk = level.getChunkSource().getChunkNow(to.getX() >> 4, to.getZ() >> 4);
            helper.assertTrue(chunk != null, "chunk loaded");
            ground[0] = to.atY(chunk.getHeight(Heightmap.Types.WORLD_SURFACE, to.getX() & 15, to.getZ() & 15)); // the topmost block
            if (before[0] == null) {
                before[0] = level.getBlockState(ground[0]);
            }
            helper.assertTrue(level.getBlockState(ground[0]).is(ModRegistry.SURFACES.get(Surface.ASPHALT).get()), "road on the ground at the far end");
        }).thenWaitUntil(() -> helper.assertTrue(level.getChunkSource().getChunkNow(to.getX() >> 4, to.getZ() >> 4) == null, "chunk released")).thenExecute(() -> {
            BlockPos beside = ground[0].north(40);
            helper.assertValueEqual(ground[0].getY(), level.getChunk(beside).getHeight(Heightmap.Types.WORLD_SURFACE, beside.getX() & 15, beside.getZ() & 15), "level with the ground, not at the guessed height");
            RoadBuilder.undo(player);
        }).thenWaitUntil(() -> {
            LockSupport.parkNanos(5_000_000);
            LevelChunk chunk = level.getChunkSource().getChunkNow(to.getX() >> 4, to.getZ() >> 4);
            helper.assertTrue(chunk != null && chunk.getBlockState(ground[0]) == before[0], "undone");
        }).thenExecute(() -> player.connection.disconnect(Component.empty())).thenSucceed();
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

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(AvoraRoads.MODID, path);
    }
}
